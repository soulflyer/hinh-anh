(ns anh-front.events.image-events
  "Local photo detection and image load failures.

  Detection is only performed in `:auto` mode. The default `:local` mode adds
  no filesystem work beyond the image loads the app already performed."
  (:require [anh-front.images :as images]
            [clojure.string   :as string]
            [re-frame.core    :as rf]))

(def ^:private local-directory-keys
  [:medium-directory :large-directory :fullsize-directory])

(defn- parent-directory
  [path]
  (subs path 0 (string/last-index-of path "/")))

(defn- local-paths
  [preferences image-path]
  (keep (fn [key]
          (when-let [directory (get preferences key)]
            (images/local-path directory image-path)))
        local-directory-keys))

(defn- check-availability
  "Map of absolute local path -> boolean for the current picture list.

  Directory existence is checked once per directory, so a machine with no
  published copies costs one failed stat per project and size."
  [preferences image-paths]
  (let [exists? (memoize images/file-exists?)]
    (into {}
          (for [image-path image-paths
                :when      (seq image-path)
                local-path (local-paths preferences image-path)]
            [local-path (and (exists? (parent-directory local-path))
                             (exists? local-path))]))))

(rf/reg-event-db
  :detect-local-images
  (fn [db [_ image-paths]]
    (let [preferences (:preferences db)
          source      (or (:image-source preferences) :local)
          auto?       (and (= :auto source)
                           (images/bridge-available?))]
      (assoc db
             :local-images  (if auto?
                              (check-availability preferences (remove nil? image-paths))
                              {})
             :failed-images #{}))))

(rf/reg-event-db
  :local-image-unavailable
  (fn [db [_ local-path]]
    (assoc-in db [:local-images local-path] false)))

(rf/reg-event-db
  :image-load-failed
  (fn [db [_ url]]
    (update db :failed-images (fnil conj #{}) url)))
