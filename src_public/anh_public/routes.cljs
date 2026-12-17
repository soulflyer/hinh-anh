(ns anh-public.routes
  "Hash routing for the static public gallery.

  Routes:
    #/
    #/project/<year>/<month>/<project>
    #/keyword/<url-encoded keyword>
    #/photo/<year>/<month>/<project>/<version>
  "
  (:require [clojure.string :as str]
            [re-frame.core :as rf]))

(defn- encode-segment [s]
  (js/encodeURIComponent (str s)))

(defn- decode-segment [s]
  (try
    (js/decodeURIComponent (str s))
    (catch :default _ (str s))))

(defn- find-node
  [tree path]
  (reduce (fn [node segment]
            (some #(when (= (:name %) segment) %) (:children node)))
          tree
          path))

(defn project-exists?
  [db path]
  (and (vector? path)
       (= 3 (count path))
       (some? (find-node (:project-tree db) path))))

(defn keyword-exists?
  [db keyword]
  (and (string? keyword)
       (contains? (:keyword-index db) keyword)))

(defn keyword-path
  "The tree path for a keyword, relative to the Root node, or nil."
  [db keyword]
  (letfn [(walk [node path]
            (some (fn [child]
                    (let [child-path (conj path (:name child))]
                      (if (= (:name child) keyword)
                        child-path
                        (walk child child-path))))
                  (:children node)))]
    (walk (:keyword-tree db) [])))

(defn project-hash
  [path]
  (str "#/project/" (str/join "/" (map encode-segment path))))

(defn keyword-hash
  [keyword]
  (str "#/keyword/" (encode-segment keyword)))

(defn photo-hash
  [path]
  (str "#/photo/" (str/join "/" (map encode-segment path))))

(defn parse-hash
  [hash]
  (let [h (or hash "")
        h (if (str/starts-with? h "#") (subs h 1) h)]
    (cond
      (or (= h "") (= h "/"))
      {:type :home}

      (str/starts-with? h "/project/")
      (let [parts (mapv decode-segment
                        (str/split (subs h (count "/project/")) #"/"))]
        (if (= 3 (count parts))
          {:type :project :path parts}
          {:type :not-found}))

      (str/starts-with? h "/keyword/")
      (let [rest-path (subs h (count "/keyword/"))]
        (if (str/blank? rest-path)
          {:type :not-found}
          {:type :keyword :kw (decode-segment rest-path)}))

      (str/starts-with? h "/photo/")
      (let [parts (mapv decode-segment
                        (str/split (subs h (count "/photo/")) #"/"))]
        (if (= 4 (count parts))
          {:type :photo :path parts}
          {:type :not-found}))

      :else
      {:type :not-found})))

(def ^:private last-written-hash (atom nil))
(def ^:private listener-installed? (atom false))

(defn set-hash!
  "Write a hash route without letting our own hashchange re-apply it."
  [hash]
  (when (and (string? hash) (not (str/blank? hash)))
    (let [location (.-location js/window)
          current  (.-hash location)]
      (when (not= current hash)
        (reset! last-written-hash hash)
        (set! (.-hash location) hash)
        ;; Browsers may normalise the hash. Remember the actual value.
        (reset! last-written-hash (.-hash location))))))

(defn install-hash-listener!
  []
  (when-not @listener-installed?
    (reset! listener-installed? true)
    (.addEventListener
      js/window "hashchange"
      (fn [_]
        (let [hash (.-hash (.-location js/window))]
          (if (= hash @last-written-hash)
            (reset! last-written-hash nil)
            (do
              (reset! last-written-hash nil)
              (rf/dispatch [:public-route-changed hash]))))))))

(defn route-hash-for-db
  [db]
  (let [index (or (:picture-display-index db) 0)
        focus (get-in db [:picture-list :focus])]
    (cond
      (and (= 1 index) (string? focus) (seq focus)
           (= 4 (count (str/split focus #"/"))))
      (photo-hash (str/split focus #"/"))

      (= :keywords (:displaying db))
      (let [kw (last (get-in db [:keyword-tree :focus]))]
        (when (string? kw)
          (keyword-hash kw)))

      :else
      (let [path (or (:displayed-project db)
                     (get-in db [:project-tree :focus]))]
        (when (and (vector? path) (= 3 (count path)))
          (project-hash path))))))

(defn- last-project-path
  [tree]
  (letfn [(walk [node path]
            (let [children (:children node)]
              (if (seq children)
                (some #(walk % (conj path (:name %))) (reverse children))
                path)))]
    (walk tree [])))

(defn- route-failure
  [db message]
  (-> db
      (assoc :loading? false
             :keyword-loading? false
             :error message
             :pending-photo nil
             :picture-display-index 0)
      (assoc :picture-list {:pictures [] :focus "" :selected []})
      (assoc :displayed-project [])))

(rf/reg-event-fx
  :public-root-ready
  (fn [{:keys [db]} _]
    (if (:public-route-ready? db)
      {}
      {:db       (assoc db :public-route-ready? true)
       :dispatch [:public-apply-route
                  (parse-hash (.-hash (.-location js/window)))]})))

(rf/reg-event-fx
  :public-route-changed
  (fn [{:keys [db]} [_ hash]]
    (if (:public-route-ready? db)
      {:dispatch [:public-apply-route (parse-hash hash)]}
      {})))

(rf/reg-event-fx
  :public-apply-route
  (fn [{:keys [db]} [_ route]]
    (case (:type route)
      :home
      (let [path (last-project-path (:project-tree db))]
        (if (and (vector? path) (= 3 (count path)))
          {:db       (assoc db :pending-photo nil :error "")
           :dispatch [:go-to-project path]}
          {:db (route-failure db "No projects found.")}))

      :project
      (let [path (:path route)]
        (if (project-exists? db path)
          {:db       (assoc db :pending-photo nil :error "")
           :dispatch [:go-to-project path]}
          {:db (route-failure db "Project not found.")}))

      :photo
      (let [path         (:path route)
            project-path (subvec path 0 3)]
        (if (project-exists? db project-path)
          {:db       (-> db
                         (assoc :pending-photo {:path path
                                                :version (peek path)})
                         (assoc :error ""))
           :dispatch [:go-to-project project-path]}
          {:db (route-failure db "Project not found.")}))

      :keyword
      (let [kw (:kw route)]
        (if (keyword-exists? db kw)
          {:db       (assoc db :pending-photo nil :error "")
           :dispatch [:open-keyword kw]}
          {:db (route-failure db "Keyword not found.")}))

      {:db (route-failure db "Page not found.")})))

(rf/reg-event-fx
  :public-sync-hash
  (fn [{:keys [db]} _]
    (when-not (:pending-photo db)
      (when-let [hash (route-hash-for-db db)]
        (set-hash! hash)))
    {}))
