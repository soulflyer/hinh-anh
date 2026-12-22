(ns anh.snapshot-plan
  "Pure startup and shutdown decisions for the shared snapshot transport.

  The Electron main process gathers filesystem and snapshot metadata, then
  asks this namespace what to do. Keeping the decisions here makes the
  conflict rules testable without Electron or Java."
  (:require [clojure.string :as str]))

(defn same-snapshot?
  "True when two snapshot info maps describe the same snapshot."
  [a b]
  (and (some? a)
       (some? b)
       (= (:identity a) (:identity b))))

(defn written-at
  [snapshot]
  (or (:written-at snapshot) ""))

(defn snapshot-newer?
  "True only when `a` is known to have been written after `b`."
  [a b]
  (and (some? a)
       (some? b)
       (seq (written-at a))
       (seq (written-at b))
       (pos? (compare (written-at a) (written-at b)))))

(defn newest
  [snapshots]
  (first (sort (fn [a b]
                 (compare (written-at b) (written-at a)))
               (remove nil? snapshots))))

(defn plan-start
  "Decide what to do before starting photo-api.

  Input:
    :local-db?  whether ~/Pictures/photos.db exists
    :shared     snapshot info for the shared snapshot, or nil
    :conflicts  unacknowledged conflict-copy snapshot infos
    :state      last local snapshot state, or nil

  Returns one of:
    {:action :load :candidate snapshot :reason ...}
    {:action :keep-local :reason ...}
    {:action :start-fresh :reason ...}
    {:action :ask :reason ... :shared shared :conflicts conflicts}"
  [{:keys [local-db? shared conflicts state]}]
  (let [conflicts (vec (remove nil? conflicts))]
    (cond
      (not local-db?)
      (if-let [candidate (newest (concat (when shared [shared]) conflicts))]
        {:action :load
         :candidate candidate
         :reason :no-local-db}
        {:action :start-fresh
         :reason :no-local-db})

      (seq conflicts)
      {:action :ask
       :reason :conflict-copies
       :shared shared
       :conflicts conflicts}

      (nil? shared)
      {:action :keep-local
       :reason :no-shared-snapshot}

      (nil? state)
      {:action :ask
       :reason :unknown-local-state
       :shared shared
       :conflicts conflicts}

      (= (:identity shared) (:last-identity state))
      {:action :keep-local
       :reason :already-current}

      (:keep-local? state)
      (if (= (:identity shared) (:baseline-identity state))
        {:action :keep-local
         :reason :local-chosen}
        {:action :ask
         :reason :shared-changed-since-choice
         :shared shared
         :conflicts conflicts})

      (and (:clean? state)
           (snapshot-newer? shared
                            {:written-at (:last-written-at state)}))
      {:action :load
       :candidate shared
       :reason :newer-shared-snapshot}

      (:clean? state)
      {:action :ask
       :reason :shared-older
       :shared shared
       :conflicts conflicts}

      :else
      {:action :ask
       :reason :unclean-local
       :shared shared
       :conflicts conflicts})))

(defn plan-finish
  "Decide where to save a snapshot when shutting down.

  :baseline is the shared snapshot identity this session was based on (or
  explicitly agreed to replace). :shared is the current shared snapshot info.

  Returns {:action :write-shared ...} or {:action :write-conflict ...}."
  [{:keys [baseline shared]}]
  (cond
    (nil? baseline)
    (if (nil? shared)
      {:action :write-shared :reason :no-shared-at-start}
      {:action :write-conflict :reason :shared-appeared})

    (nil? shared)
    {:action :write-conflict :reason :shared-disappeared}

    (same-snapshot? baseline shared)
    {:action :write-shared :reason :unchanged}

    :else
    {:action :write-conflict :reason :shared-changed}))

(defn sanitize-host
  [host]
  (let [cleaned (-> (or host "machine")
                    (str/replace #"[^A-Za-z0-9.-]+" "-")
                    (str/replace #"^-+|-+$" ""))]
    (if (str/blank? cleaned) "machine" cleaned)))
