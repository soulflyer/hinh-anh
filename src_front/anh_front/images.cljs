(ns anh-front.images
  "Choosing between the locally published photos and the online copies at
  soulflyer.co.uk/photos.

  The renderer has no Node access. A small Electron preload exposes
  `window.anhBridge.fileExists(path)`; when that is missing (for example when
  the front end runs in a browser through figwheel) existence is treated as
  unknown and the image on-error handler falls back to the online copy."
  (:require [clojure.string :as string]))

(def default-remote-root "https://soulflyer.co.uk/photos")

(defn bridge
  []
  (aget js/window "anhBridge"))

(defn bridge-available?
  []
  (some? (bridge)))

(defn file-exists?
  "True when `path` exists locally.

  Without the preload we cannot tell, so report true and let the on-error
  fallback correct it."
  [path]
  (if-let [bridge (bridge)]
    (try
      (.fileExists bridge path)
      (catch :default _ false))
    true))

(defn home-dir
  "The current user's home directory, exposed by the Electron preload."
  []
  (try
    (when-let [bridge (bridge)]
      (let [home (aget bridge "homeDir")]
        (when (and (string? home) (not (string/blank? home)))
          home)))
    (catch :default _ nil)))

(defn expand-home
  "Expand a leading ~ in a directory using the Electron preload's home
  directory when available. Returns the directory unchanged otherwise."
  [directory]
  (if (and (string? directory)
           (or (= directory "~")
               (string/starts-with? directory "~/")))
    (if-let [home (home-dir)]
      (str home (subs directory 1))
      directory)
    directory))

(defn- encode-path
  "Encode each segment of a year/month/project/version path for a URL."
  [image-path]
  (->> (string/split image-path #"/")
       (map js/encodeURIComponent)
       (string/join "/")))

(defn local-url
  [directory image-path]
  (str (expand-home directory) "/" image-path ".jpg"))

(defn remote-url
  [root size image-path]
  (str (string/replace root #"/+$" "")
       "/" (name size) "/"
       (encode-path image-path)
       ".jpg"))

(defn local-candidate
  "The file the app uses today for this view."
  [preferences context image-path]
  (let [masters? (:view-fullsize preferences)]
    (local-url (case context
                 :grid   (if masters?
                           (:fullsize-directory preferences)
                           (:medium-directory preferences))
                 :single (if masters?
                           (:fullsize-directory preferences)
                           (:large-directory preferences)))
               image-path)))

(defn remote-size
  "The online size for this view. There is no online fullsize, so masters map
  to large."
  [preferences context]
  (case context
    :grid   (if (:view-fullsize preferences)
              :large
              (or (:remote-grid-size preferences) :small))
    :single :large))

(defn remote-candidate
  [preferences context image-path]
  (let [root (or (:remote-photos-root preferences) "")]
    (remote-url (if (string/blank? root) default-remote-root root)
                (remote-size preferences context)
                image-path)))

(defn image-choice
  "Return `{:src url :origin :local|:remote :source :auto|:local|:remote}`.

  `local-exists?` is only consulted in `:auto` mode."
  [preferences local-exists? context image-path]
  (let [source (or (:image-source preferences) :local)]
    (case source
      :remote {:src    (remote-candidate preferences context image-path)
               :origin :remote
               :source :remote}
      :local  {:src    (local-candidate preferences context image-path)
               :origin :local
               :source :local}
      ;; :auto
      (if local-exists?
        {:src    (local-candidate preferences context image-path)
         :origin :local
         :source :auto}
        {:src    (remote-candidate preferences context image-path)
         :origin :remote
         :source :auto}))))

(defn error-event
  "The event an <img> on-error should dispatch for a chosen image."
  [choice]
  (if (and (= :local (:origin choice))
           (= :auto (:source choice)))
    [:local-image-unavailable (:src choice)]
    [:image-load-failed (:src choice)]))
