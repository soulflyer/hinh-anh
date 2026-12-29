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

(defn normalize-string
  "Canonical Unicode form for file names. Database values imported from macOS
  can be decomposed (NFD) while published Linux file names are composed (NFC)."
  [s]
  (if (string? s)
    (try
      (.normalize s "NFC")
      (catch :default _ s))
    s))

(defn normalize-path
  "Normalize each segment of a slash-separated path to NFC."
  [path]
  (->> (string/split (or path "") #"/")
       (map normalize-string)
       (string/join "/")))

(defn- encode-path
  "Normalize and encode each segment of a slash-separated path for a URL."
  [path]
  (->> (string/split (normalize-path path) #"/")
       (map js/encodeURIComponent)
       (string/join "/")))

(defn local-path
  "Raw NFC filesystem path for a local image, used for existence checks and as
  the stable local-image key."
  [directory image-path]
  (normalize-path (str (expand-home directory) "/" image-path ".jpg")))

(defn local-url
  "Browser-safe URL for a local image."
  [directory image-path]
  (encode-path (local-path directory image-path)))

(defn remote-url
  [root size image-path]
  (str (string/replace root #"/+$" "")
       "/" (name size) "/"
       (encode-path image-path)
       ".jpg"))

(defn- local-directory
  [preferences context]
  (let [masters? (:view-fullsize preferences)]
    (case context
      :grid   (if masters?
                (:fullsize-directory preferences)
                (:medium-directory preferences))
      :single (if masters?
                (:fullsize-directory preferences)
                (:large-directory preferences)))))

(defn local-candidate-path
  "Raw local filesystem path for this view, before URL escaping."
  [preferences context image-path]
  (local-path (local-directory preferences context) image-path))

(defn local-candidate
  "The file the app uses today for this view, escaped for use as an image URL."
  [preferences context image-path]
  (local-url (local-directory preferences context) image-path))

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

  `local-exists?` is only consulted in `:auto` mode. Local choices also carry
  `:local-path`, the raw filesystem path used for availability tracking."
  [preferences local-exists? context image-path]
  (let [source     (or (:image-source preferences) :local)
        local-path (local-candidate-path preferences context image-path)
        local-url  (local-url (local-directory preferences context) image-path)]
    (case source
      :remote {:src    (remote-candidate preferences context image-path)
               :origin :remote
               :source :remote}
      :local  {:src        local-url
               :origin     :local
               :source     :local
               :local-path local-path}
      ;; :auto
      (if local-exists?
        {:src        local-url
         :origin     :local
         :source     :auto
         :local-path local-path}
        {:src    (remote-candidate preferences context image-path)
         :origin :remote
         :source :auto}))))

(defn error-event
  "The event an <img> on-error should dispatch for a chosen image."
  [choice]
  (if (and (= :local (:origin choice))
           (= :auto (:source choice)))
    [:local-image-unavailable (or (:local-path choice) (:src choice))]
    [:image-load-failed (:src choice)]))
