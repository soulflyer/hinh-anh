(ns anh.core
  (:require
    [anh.snapshot :as snap]
    [anh.snapshot-plan :as snapshot-plan]
    [cljs.nodejs :as nodejs]
    [clojure.string :as str]))


(def path (nodejs/require "path"))
(def fs (nodejs/require "fs"))
(def http (nodejs/require "http"))
(def net (nodejs/require "net"))
(def child-process (nodejs/require "child_process"))
(def Os (nodejs/require "os"))
(def Electron (nodejs/require "electron"))
(def BrowserWindow (.-BrowserWindow Electron))
(def crash-reporter (.-crashReporter Electron))
(def dialog (.-dialog Electron))
(def app (.-app Electron))


(def api-port 31001)
(def api-host "localhost")
(def api-health-path "/health")
(def api-start-timeout-ms 30000)
(def api-poll-interval-ms 200)

(def win (atom nil))
(def api-process (atom nil))
(def api-owned? (atom false))
;; :stopped :starting :ready :failed :stopping
(def api-state (atom :stopped))
(def quitting? (atom false))
(def shutting-down? (atom false))
(def snapshot-active? (atom false))
(def snapshot-baseline (atom nil))


;;; ---------------------------------------------------------------------------
;;; Configuration
;;; ---------------------------------------------------------------------------

(defn getenv [k]
  (aget (.-env nodejs/process) k))

(defn photo-api-jar-path
  "Where to find the photo-api launcher uberjar.

  Override with PHOTO_API_JAR. A packaged app expects the jar beside its
  resources (electron-builder --extra-resource). Development uses the launcher
  build output in this repository."
  []
  (or (getenv "PHOTO_API_JAR")
      (if (.-isPackaged app)
        (.join path (.-resourcesPath nodejs/process) "photo-api.jar")
        (.resolve path (js* "__dirname") ".." ".." ".."
                  "launcher" "target" "uberjar" "photo-api.jar"))))

(defn java-bin []
  (or (getenv "JAVA_BIN")
      (when (.-isPackaged app)
        (let [bundled (path.join (.-resourcesPath nodejs/process)
                                 "runtime" "bin" "java")]
          (when (.existsSync fs bundled)
            bundled)))
      "java"))

(defn auto-start-disabled?
  "ANH_NO_API=1 keeps the old workflow of starting photo-api yourself, for
  example from a REPL on the development port."
  []
  (contains? #{"1" "true" "yes"}
             (some-> (getenv "ANH_NO_API") (.toLowerCase))))

(defn api-log-path []
  (if (.-isPackaged app)
    (.join path (.getPath app "userData") "photo-api.log")
    (.resolve path (js* "__dirname") "../../../log/photo-api.log")))

(defn preload-path
  "The preload script that exposes local file existence to the renderer.

  `__dirname` is the compiled main file's directory (app/dev/js or
  app/prod/js), so the script sits one level up in both dev and packaged
  builds."
  []
  (.resolve path (js* "__dirname") ".." "preload.js"))

(defn window-icon-path
  "The icon Linux uses for the application window and task manager.

  Packaged builds ship it beside the other resources. Development uses the
  icon from the repository."
  []
  (if (.-isPackaged app)
    (.join path (.-resourcesPath nodejs/process) "icon.png")
    (.resolve path (js* "__dirname") ".." ".." ".." "resources" "icons"
              "512x512.png")))


;;; ---------------------------------------------------------------------------
;;; Probes
;;; ---------------------------------------------------------------------------

(defn- once
  "Wrap `f` so it can only be called once. Node HTTP/net events can fire more
  than one terminal event for a single request."
  [f]
  (let [called? (atom false)]
    (fn [& args]
      (when-not @called?
        (reset! called? true)
        (apply f args)))))

(defn probe-health
  "Call `callback` with true when the API health endpoint answers 200."
  [callback]
  (let [callback (once callback)]
    (try
      (let [req (.get http
                      (clj->js {:host api-host
                                :port api-port
                                :path api-health-path
                                :timeout 1000})
                      (fn [res]
                        (.resume res)
                        (callback (= 200 (.-statusCode res)))))]
        (.on req "error" (fn [_] (callback false)))
        (.on req "timeout" (fn []
                             (.destroy req)
                             (callback false))))
      (catch :default _ (callback false)))))

(defn port-in-use?
  "Call `callback` with true when something is listening on the API port."
  [callback]
  (let [callback (once callback)]
    (try
      (let [socket (.connect net (clj->js {:host api-host :port api-port}))]
        (.once socket "connect" (fn []
                                  (.destroy socket)
                                  (callback true)))
        (.once socket "error" (fn [_]
                                (.destroy socket)
                                (callback false)))
        (.setTimeout socket 1000 (fn []
                                   (.destroy socket)
                                   (callback false))))
      (catch :default _ (callback false)))))

(defn- poll-healthy [attempts on-success on-failure]
  (probe-health
    (fn [healthy?]
      (cond
        healthy?     (on-success)
        (pos? attempts) (js/setTimeout
                          (fn []
                            (poll-healthy (dec attempts) on-success on-failure))
                          api-poll-interval-ms)
        :else        (on-failure)))))


;;; ---------------------------------------------------------------------------
;;; photo-api child process
;;; ---------------------------------------------------------------------------

(defn- api-log-stream []
  (let [log-path (api-log-path)
        dir (.dirname path log-path)]
    (try
      (.mkdirSync fs dir (clj->js {:recursive true}))
      (catch :default _ nil))
    (.createWriteStream fs log-path (clj->js {:flags "a"}))))

(defn- child-env
  "Copy the environment and tell photo-api which process owns it, so the JVM
  exits if this app disappears without running its quit handlers."
  []
  (let [env (js/Object.assign #js {} (.-env nodejs/process))]
    (aset env "PHOTO_API_PARENT_PID" (str (.-pid nodejs/process)))
    env))

(defn- spawn-api [jar]
  (let [log (api-log-stream)
        child (.spawn child-process
                      (java-bin)
                      (clj->js ["-jar" jar
                                "-p" (str api-port)
                                "--database-path" (snap/local-db-path)])
                      (clj->js {:stdio ["ignore" "pipe" "pipe"]
                                :env   (child-env)}))]
    (.pipe (.-stdout child) log)
    (.pipe (.-stderr child) log)
    (reset! api-process child)
    (reset! api-owned? true)
    child))

(defn stop-api!
  "Stop a photo-api that we started. Does nothing to a server we found already
  running. Calls `callback` once the child has exited (or immediately when
  there is nothing to stop)."
  [callback]
  (if (and @api-owned? @api-process)
    (let [child @api-process
          finished? (atom false)
          finish (fn []
                   (when-not @finished?
                     (reset! finished? true)
                     (reset! api-process nil)
                     (reset! api-owned? false)
                     (reset! api-state :stopped)
                     (callback)))]
      (reset! api-state :stopping)
      (.once child "exit" (fn [_ _] (finish)))
      (println (str "Stopping photo-api (pid " (.-pid child) ")"))
      (.kill child "SIGTERM")
      (js/setTimeout
        (fn []
          (when-not @finished?
            (println "photo-api did not stop in time, sending SIGKILL")
            (.kill child "SIGKILL")
            (finish)))
        3000))
    (callback)))


;;; ---------------------------------------------------------------------------
;;; Window
;;; ---------------------------------------------------------------------------

(defn- loading-page
  ([] (loading-page "Starting photo-api…"))
  ([message]
   (str "<!DOCTYPE html><html><head><meta charset=\"utf-8\">"
        "<title>Hình Ảnh</title><style>"
        "html,body{height:100%;margin:0}"
        "body{background:#262626;color:#9e9e9e;font-family:sans-serif;"
        "display:flex;align-items:center;justify-content:center}"
        "</style></head><body><p>" message "</p></body></html>")))

(defn- load-loading-page
  ([] (load-loading-page "Starting photo-api…"))
  ([message]
   (when @win
     (.loadURL @win
               (str "data:text/html;charset=utf-8,"
                    (js/encodeURIComponent (loading-page message)))))))

(defn- ui-url []
  (str "file://" (.resolve path (js* "__dirname") "../index.html")))

(defn- load-ui
  ([] (load-ui nil))
  ([error-message]
   (when @win
     (if error-message
       (.loadURL @win
                 (str (ui-url)
                      "?api-error=" (js/encodeURIComponent error-message)
                      "&api-log=" (js/encodeURIComponent (api-log-path))))
       (.loadURL @win (ui-url))))))


;;; ---------------------------------------------------------------------------
;;; Shared snapshot sync
;;; ---------------------------------------------------------------------------

(defn- user-data-dir []
  (.getPath app "userData"))

(defn- app-version []
  (try
    (.getVersion app)
    (catch :default _ "unknown")))

(defn- snapshot-enabled? []
  (and (snap/enabled?)
       (not (auto-start-disabled?))))

(defn- show-message! [type message detail buttons]
  (let [options (clj->js {:type type
                          :message message
                          :detail detail
                          :buttons buttons
                          :defaultId 0
                          :noLink true})]
    (try
      (if @win
        (.showMessageBoxSync dialog @win options)
        (.showMessageBoxSync dialog options))
      (catch :default _ 0))))

(defn- candidate-description [snapshot]
  (str (or (:hostname snapshot) "unknown host")
       " at " (or (:written-at snapshot) "unknown time")
       "\n  " (or (:path snapshot) "unknown path")))

(defn- show-snapshot-choice! [shared conflicts]
  (let [shown-conflicts (vec (take 3 conflicts))
        entries (vec (concat
                       (when shared
                         [{:candidate shared
                           :label "Load synced snapshot"}])
                       (map-indexed
                         (fn [i candidate]
                           {:candidate candidate
                            :label (str "Load conflict copy " (inc i))})
                         shown-conflicts)))
        all-candidates (vec (concat (when shared [shared]) conflicts))
        buttons (conj (mapv :label entries)
                      "Keep this computer's database")
        detail (str "Synced snapshot:\n"
                    (if shared
                      (candidate-description shared)
                      "none")
                    "\n\nConflict copies:\n"
                    (if (seq conflicts)
                      (str/join "\n" (map candidate-description conflicts))
                      "none")
                    (when (> (count conflicts) (count shown-conflicts))
                      (str "\n\n(" (- (count conflicts) (count shown-conflicts))
                           " more conflict copies are in the folder.)")))
        options (clj->js {:type "question"
                          :message "Which database should Hình Ảnh use?"
                          :detail detail
                          :buttons (clj->js buttons)
                          :defaultId 0
                          :cancelId (count entries)
                          :noLink true})
        choice (try
                 (if @win
                   (.showMessageBoxSync dialog @win options)
                   (.showMessageBoxSync dialog options))
                 (catch :default _ (count entries)))]
    (if (< choice (count entries))
      {:action :load
       :candidate (:candidate (nth entries choice))
       :acknowledged (mapv :identity all-candidates)}
      {:action :keep-local
       :acknowledged (mapv :identity all-candidates)})))

(defn- with-acknowledged [state identities]
  (update (or state {})
          :acknowledged
          (fn [current]
            (vec (distinct (concat (or current []) (remove nil? identities)))))))

(defn- load-candidate! [user-dir state shared candidate acknowledged]
  (let [jar (photo-api-jar-path)
        java (java-bin)]
    (try
      (snap/restore! java jar (:path candidate))
      (let [baseline (:identity shared)
            new-state (-> (with-acknowledged state acknowledged)
                          (assoc :last-identity (:identity candidate)
                                 :last-written-at (:written-at candidate)
                                 :clean? false
                                 :keep-local? false
                                 :baseline-identity baseline))]
        (reset! snapshot-baseline baseline)
        (snap/save-state! user-dir new-state)
        (println (str "Loaded snapshot " (:path candidate)
                      " from " (or (:hostname candidate) "unknown host"))))
      (catch :default e
        (println (str "Snapshot restore failed: " (.-message e)))
        (show-message! "error"
                       "Could not load snapshot"
                       (str (.-message e)
                            "\n\nThe existing local database was left unchanged.")
                       ["OK"])
        (reset! snapshot-baseline nil)
        (snap/save-state! user-dir
                          (-> (with-acknowledged state acknowledged)
                              (assoc :clean? false
                                     :baseline-identity nil)))))))

(defn- keep-local! [user-dir state shared acknowledged]
  (reset! snapshot-baseline (:identity shared))
  (snap/save-state! user-dir
                    (-> (with-acknowledged state acknowledged)
                        (assoc :clean? false
                               :keep-local? (some? shared)
                               :baseline-identity (:identity shared))))
  (println "Keeping this machine's database; the shared snapshot was not loaded."))

(defn- start-fresh! [user-dir state acknowledged]
  (reset! snapshot-baseline nil)
  (snap/save-state! user-dir
                    (-> (with-acknowledged state acknowledged)
                        (assoc :last-identity nil
                               :last-written-at nil
                               :clean? false
                               :keep-local? false
                               :baseline-identity nil)))
  (println "Starting with a new local database."))

(defn- prepare-snapshot!
  "Restore or keep the local database according to the shared snapshot.

  Runs before photo-api starts and while no API is listening on the port, so
  the live database is safe to replace."
  []
  (try
    (let [user-dir (user-data-dir)
          jar (photo-api-jar-path)
          java (java-bin)
          shared-path (snap/snapshot-path)
          state (snap/load-state user-dir)
          {:keys [shared conflicts]} (snap/scan-snapshots java jar shared-path state)
          decision (snapshot-plan/plan-start
                     {:local-db? (snap/local-db-exists?)
                      :shared shared
                      :conflicts conflicts
                      :state state})]
      (case (:action decision)
        :load
        (let [candidate (:candidate decision)]
          (load-candidate! user-dir state shared candidate
                           [(:identity candidate)]))

        :keep-local
        (keep-local! user-dir state shared [])

        :start-fresh
        (start-fresh! user-dir state [])

        :ask
        (let [choice (show-snapshot-choice! shared conflicts)]
          (if (= :load (:action choice))
            (load-candidate! user-dir state shared
                             (:candidate choice)
                             (:acknowledged choice))
            (keep-local! user-dir state shared (:acknowledged choice)))))
      (reset! snapshot-active? true))
    (catch :default e
      (println (str "Snapshot preparation failed: " (.-message e)))
      (reset! snapshot-active? false)
      (show-message! "error"
                     "Snapshot sync disabled"
                     (str (.-message e)
                          "\n\nHình Ảnh will continue with the local database, "
                          "but snapshots will not be loaded or saved this run.")
                     ["OK"]))))

(defn- save-snapshot!
  "Save the current local database to the shared snapshot or a conflict copy.

  Called after photo-api has stopped. Always calls `callback`."
  [callback]
  (if-not (and @snapshot-active? (snap/enabled?))
    (callback)
    (let [user-dir (user-data-dir)
          jar (photo-api-jar-path)
          java (java-bin)
          state (or (snap/load-state user-dir) {})
          shared-path (snap/snapshot-path)
          shared (snap/read-shared java jar shared-path)
          baseline (when-let [id @snapshot-baseline] {:identity id})
          decision (snapshot-plan/plan-finish {:baseline baseline
                                               :shared shared})
          write-shared? (= :write-shared (:action decision))
          out (if write-shared?
                shared-path
                (snap/conflict-path shared-path (snap/hostname)))]
      (try
        (let [result (snap/create! java jar out
                                   {:parent-id @snapshot-baseline
                                    :hostname (snap/hostname)
                                    :app-version (app-version)})
              new-state (-> state
                            (assoc :last-identity (:identity result)
                                   :last-written-at (:written-at result)
                                   :clean? write-shared?
                                   :keep-local? false
                                   :baseline-identity (:identity result))
                            (update :acknowledged
                                    #(vec (distinct (concat (or % [])
                                                            [(:identity result)])))))]
          (snap/save-state! user-dir new-state)
          (println (str "Saved snapshot to " out))
          (when-not write-shared?
            (println (str "Shared snapshot changed during this session; left "
                          shared-path " untouched."))
            (show-message! "warning"
                           "Snapshot conflict"
                           (str "The synced snapshot changed while Hình Ảnh was open, "
                                "so it was left untouched.\n\nThis machine's database was "
                                "saved as:\n" out
                                "\n\nResolve the two versions with Unison or by choosing "
                                "one on the next start.")
                           ["OK"]))
          (callback))
        (catch :default e
          (println (str "Could not save snapshot: " (.-message e)))
          (snap/save-state! user-dir (assoc state :clean? false))
          (show-message! "error"
                         "Could not save snapshot"
                         (str (.-message e)
                              "\n\nThe local database is unchanged and will be used "
                              "again next time.")
                         ["OK"])
          (callback))))))

(defn- begin-shutdown! []
  (when-not @shutting-down?
    (reset! shutting-down? true)
    (let [owned? @api-owned?]
      (stop-api!
        (fn []
          (let [finish! (fn []
                          (reset! quitting? true)
                          (.quit app))]
            (if owned?
              (save-snapshot! finish!)
              (finish!))))))))


;;; ---------------------------------------------------------------------------
;;; Startup
;;; ---------------------------------------------------------------------------

(defn- fail! [on-error message]
  (reset! api-state :failed)
  (println (str "photo-api startup failed: " message))
  (on-error message))

(defn- spawn-api-and-wait! [jar on-ready on-error]
  (let [child (spawn-api jar)]
    (.on child "error"
         (fn [err]
           (when (= :starting @api-state)
             (fail! on-error
                    (str "Could not start photo-api: "
                         (.-message err))))))
    (.on child "exit"
         (fn [code signal]
           (reset! api-process nil)
           (reset! api-owned? false)
           (case @api-state
             :starting
             (fail! on-error
                    (str "photo-api exited during startup (code "
                         code ", signal " signal "). See "
                         (api-log-path)))

             :ready
             (do
               (reset! api-state :failed)
               (println (str "photo-api stopped unexpectedly (code "
                             code ", signal " signal ")"))
               (load-ui (str "photo-api stopped unexpectedly (code "
                             code ", signal " signal "). See "
                             (api-log-path))))

             nil)))
    (poll-healthy
      (quot api-start-timeout-ms api-poll-interval-ms)
      (fn []
        (when (= :starting @api-state)
          (reset! api-state :ready)
          (on-ready)))
      (fn []
        (when (= :starting @api-state)
          (fail! on-error
                 (str "photo-api did not respond within "
                      (quot api-start-timeout-ms 1000)
                      " seconds. See " (api-log-path))))))))

(defn start-api!
  "Reuse a healthy photo-api if one is running, otherwise spawn the uberjar and
  wait for it to answer. Calls exactly one of `on-ready` or `on-error`."
  [on-ready on-error]
  (reset! api-state :starting)
  (probe-health
    (fn [healthy?]
      (cond
        healthy?
        (do
          (reset! api-owned? false)
          (reset! api-state :ready)
          (println (str "Using the photo-api already running on port " api-port))
          (when (snapshot-enabled?)
            (println "Snapshot sync is disabled while reusing an existing photo-api."))
          (on-ready))

        :else
        (port-in-use?
          (fn [in-use?]
            (cond
              in-use?
              (fail! on-error
                     (str "Port " api-port " is in use by another process, but it is "
                          "not answering " api-health-path ". Stop that process and "
                          "restart Hình Ảnh."))

              :else
              (let [jar (photo-api-jar-path)]
                (if-not (.existsSync fs jar)
                  (fail! on-error
                         (str "photo-api jar not found at " jar ". Build it with "
                              "`lein uberjar` in the launcher directory, or set "
                              "PHOTO_API_JAR."))
                  (do
                    (when (snapshot-enabled?)
                      (load-loading-page "Loading snapshot…")
                      (prepare-snapshot!))
                    (load-loading-page "Starting photo-api…")
                    (spawn-api-and-wait! jar on-ready on-error)))))))))))


;;; ---------------------------------------------------------------------------
;;; App lifecycle
;;; ---------------------------------------------------------------------------

(defn -main
  []
  (if-not (.requestSingleInstanceLock app)
    (do
      (println "Hình Ảnh is already running.")
      (.quit app))

    (do
      (.start crash-reporter (clj->js {:companyName "Soulflyer"
                                       :submitURL   "https://github.com/soulflyer/hinh-anh"}))

      ;; error listener
      (.on nodejs/process "error"
           (fn [err] (.log js/console err)))

      ;; focus the running window instead of starting a second app
      (.on app "second-instance"
           (fn []
             (when @win
               (when (.isMinimized @win)
                 (.restore @win))
               (.focus @win))))

      ;; Quit when the last window closes on every platform, including
      ;; macOS. Snapshot rules are based on a clean last-window shutdown.
      (.on app "window-all-closed"
           (fn []
             (.quit app)))

      ;; Stop the API and save the snapshot before quitting.
      (.on app "before-quit"
           (fn [event]
             (when (and (not @quitting?)
                        (or @shutting-down?
                            (and @api-owned? @api-process)))
               (.preventDefault event)
               (when-not @shutting-down?
                 (begin-shutdown!)))))

      ;; Ctrl-C / kill in development
      (doseq [signal ["SIGINT" "SIGTERM" "SIGHUP"]]
        (.on nodejs/process signal
             (fn []
               (begin-shutdown!))))

      ;; ready listener
      (.on app "ready"
           (fn []
             ;; TODO check if autoHideMenuBar does anything. I think setMenuBarVisibility is what removes the menu
             (reset! win (BrowserWindow.
                           (clj->js {:width 2400 :height 1400 :autoHideMenuBar true
                                     :icon (window-icon-path)
                                     :webPreferences {:preload (preload-path)
                                                      :contextIsolation true
                                                      :nodeIntegration false
                                                      ;; The preload needs Node to check
                                                      ;; local files.
                                                      :sandbox false}})))
             (.setMenuBarVisibility @win "false")
             (.on @win "closed" (fn [] (reset! win nil)))

             ;; show feedback while the JVM starts
             (load-loading-page)

             (if (auto-start-disabled?)
               (do
                 (reset! api-state :ready)
                 (println "ANH_NO_API is set; not starting photo-api.")
                 (load-ui))
               (start-api!
                 (fn [] (load-ui))
                 (fn [message] (load-ui message)))))))))


(nodejs/enable-util-print!)


;; "Linux" or "Darwin" or "Windows_NT"
(.log js/console (str "Start anh on " (.type Os) "."))

(set! *main-cli-fn* -main)
