(ns anh.snapshot
  "Filesystem and photo-api CLI operations for the shared snapshot.

  The pure startup/shutdown decisions live in `anh.snapshot-plan`; this
  namespace only reads/writes local state and invokes the bundled photo-api
  snapshot commands."
  (:require [anh.snapshot-plan :as plan]
            [cljs.nodejs :as nodejs]
            [clojure.string :as str]))

(def path (nodejs/require "path"))
(def fs (nodejs/require "fs"))
(def os (nodejs/require "os"))
(def child-process (nodejs/require "child_process"))

(def default-snapshot-relative-path "Documents/org-mode/photos-latest.db")
(def default-db-relative-path "Pictures/photos.db")
(def ^:private command-timeout-ms 120000)

(defn getenv [k]
  (aget (.-env nodejs/process) k))

(defn enabled? []
  (not (contains? #{"1" "true" "yes"}
                  (some-> (getenv "ANH_NO_SNAPSHOT") (.toLowerCase)))))

(defn expand-home [p]
  (if (and (string? p) (str/starts-with? p "~/"))
    (.join path (.homedir os) (subs p 2))
    p))

(defn snapshot-path []
  (expand-home (or (getenv "ANH_SNAPSHOT_PATH")
                   (str "~/" default-snapshot-relative-path))))

(defn local-db-path []
  (expand-home (or (getenv "ANH_DATABASE_PATH")
                   (str "~/" default-db-relative-path))))

(defn local-db-exists? []
  (.existsSync fs (local-db-path)))

(defn state-file-path [user-data-dir]
  (.join path user-data-dir "snapshot-state.json"))

(defn hostname []
  (try
    (.hostname os)
    (catch :default _ "unknown")))

(defn- mkdirs! [dir]
  (when (and dir (not (.existsSync fs dir)))
    (.mkdirSync fs dir (clj->js {:recursive true}))))

(defn read-json-file [file]
  (try
    (when (.existsSync fs file)
      (js->clj (js/JSON.parse (.readFileSync fs file "utf8"))
               :keywordize-keys true))
    (catch :default _ nil)))

(defn write-json-atomic! [file data]
  (try
    (let [dir (.dirname path file)
          tmp (str file ".tmp-" (.-pid nodejs/process) "-"
                   (.getTime (js/Date.)))]
      (mkdirs! dir)
      (.writeFileSync fs tmp (js/JSON.stringify (clj->js data) nil 2) "utf8")
      (.renameSync fs tmp file)
      true)
    (catch :default e
      (println (str "Could not write " file ": " (.-message e)))
      false)))

(defn load-state [user-data-dir]
  (let [state (read-json-file (state-file-path user-data-dir))]
    (when (map? state)
      (update state :acknowledged #(vec (or % []))))))

(defn save-state! [user-data-dir state]
  (write-json-atomic! (state-file-path user-data-dir)
                      (update state :acknowledged #(vec (distinct (or % []))))))

(defn- stat-file [file]
  (when (.existsSync fs file)
    (.statSync fs file)))

(defn- stat-info [file]
  (if-let [st (stat-file file)]
    (let [mtime-ms (.-mtimeMs st)
          size (.-size st)
          iso (.toISOString (js/Date. mtime-ms))]
      {:path (.resolve path file)
       :bytes size
       :mtime-ms mtime-ms
       :written-at iso
       :identity (str "stat:" size ":" mtime-ms)})
    nil))

(defn- parse-json-output [s]
  (let [lines (remove str/blank? (str/split-lines (or s "")))
        candidates (filter #(or (str/starts-with? % "{")
                                (str/starts-with? % "["))
                           lines)
        candidate (or (last candidates) (last lines))]
    (when candidate
      (js->clj (js/JSON.parse candidate) :keywordize-keys true))))

(defn run-photo-api! [java-bin jar args]
  (let [result (.spawnSync child-process
                           java-bin
                           (clj->js (into ["-jar" jar] args))
                           (clj->js {:encoding "utf8"
                                     :timeout command-timeout-ms
                                     :maxBuffer (* 20 1024 1024)}))
        error (.-error result)
        status (.-status result)]
    {:status status
     :stdout (or (.-stdout result) "")
     :stderr (or (.-stderr result) "")
     :error (when error (.-message error))}))

(defn- command-failed [result context]
  (str context
       (when-let [status (:status result)] (str " (exit " status ")"))
       (when (:error result) (str ": " (:error result)))
       (when-not (str/blank? (:stderr result))
         (str "\n" (str/trim (:stderr result))))))

(defn snapshot-info!
  "Return snapshot info for `file`, using photo-api's metadata reader when
  available and falling back to filesystem stat."
  [java-bin jar file]
  (when (.existsSync fs file)
    (let [result (when (and java-bin jar (.existsSync fs jar))
                   (run-photo-api! java-bin jar ["snapshot-info" "--db" file]))
          parsed (when (and result (zero? (:status result)))
                   (try
                     (parse-json-output (:stdout result))
                     (catch :default _ nil)))]
      (or parsed (stat-info file)))))

(defn conflict-prefix [snapshot-file]
  (let [base (.basename path snapshot-file ".db")]
    (str base ".conflict-")))

(defn conflict-path
  "Choose a fresh conflict snapshot path beside the shared snapshot."
  [snapshot-file hostname]
  (let [dir (.dirname path snapshot-file)
        prefix (conflict-prefix snapshot-file)
        stamp (-> (.toISOString (js/Date.))
                  (str/replace #"[:.]" "-"))
        base (str prefix (plan/sanitize-host hostname) "-" stamp)]
    (loop [n 1]
      (let [suffix (if (= n 1) "" (str "-" n))
            candidate (.join path dir (str base suffix ".db"))]
        (if (.existsSync fs candidate)
          (recur (inc n))
          candidate)))))

(defn read-shared
  "Read the current shared snapshot info, or nil when it is absent."
  [java-bin jar snapshot-file]
  (snapshot-info! java-bin jar snapshot-file))

(defn scan-snapshots
  "Read the shared snapshot and unacknowledged conflict copies in one call.

  Returns {:shared info-or-nil :conflicts [info ...]}."
  [java-bin jar snapshot-file state]
  (let [dir (.dirname path snapshot-file)
        shared-path (.resolve path snapshot-file)
        prefix (conflict-prefix snapshot-file)
        acknowledged (set (:acknowledged state))
        result (when (and java-bin jar (.existsSync fs jar))
                 (run-photo-api! java-bin jar ["snapshot-info" "--dir" dir]))
        all (when (and result (zero? (:status result)))
              (try
                (let [parsed (parse-json-output (:stdout result))]
                  (when (vector? parsed) parsed))
                (catch :default _ nil)))
        shared (when (vector? all)
                 (first (filter #(= shared-path (:path %)) all)))
        conflicts (if (vector? all)
                    (->> all
                         (filter #(str/starts-with?
                                    (.basename path (or (:path %) ""))
                                    prefix))
                         (remove #(contains? acknowledged (:identity %)))
                         vec)
                    [])]
    (if (vector? all)
      {:shared shared :conflicts conflicts}
      {:shared (snapshot-info! java-bin jar snapshot-file)
       :conflicts []})))

(defn restore!
  "Restore `snapshot-file` into the live database using photo-api."
  [java-bin jar snapshot-file]
  (let [result (run-photo-api! java-bin jar
                               ["restore"
                                "--db" (local-db-path)
                                "--in" snapshot-file])]
    (when-not (zero? (:status result))
      (throw (ex-info (command-failed result "Could not restore snapshot")
                      {:result result})))
    (parse-json-output (:stdout result))))

(defn create!
  "Write a snapshot of the live database to `out-file`."
  [java-bin jar out-file {:keys [parent-id hostname app-version]}]
  (let [args (cond-> ["snapshot"
                      "--db" (local-db-path)
                      "--out" out-file
                      "--hostname" (or hostname "unknown")
                      "--app-version" (or app-version "unknown")]
               (and (string? parent-id) (seq parent-id))
               (into ["--parent-id" parent-id]))
        result (run-photo-api! java-bin jar args)
        parsed (when (zero? (:status result))
                 (try
                   (parse-json-output (:stdout result))
                   (catch :default _ nil)))]
    (cond
      (not (zero? (:status result)))
      (throw (ex-info (command-failed result "Could not write snapshot")
                      {:result result}))

      (nil? parsed)
      (throw (ex-info "photo-api snapshot returned no metadata" {:result result}))

      :else
      parsed)))
