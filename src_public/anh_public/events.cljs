(ns anh-public.events
  "Static request events, boot sequence and the read-only overrides needed by
  the public gallery. Shared response handlers are reused unchanged."
  (:require [ajax.core                                      :as ajax]
            [anh-front.events.api-events.keyword-pics-responses]
            [day8.re-frame.http-fx                         :as http-fx]
            [anh-front.events.api-events.keyword-responses]
            [anh-front.events.api-events.project-pics-responses]
            [anh-front.events.api-events.project-responses]
            [anh-front.events.image-events]
            [anh-front.events.keyword-events]
            [anh-front.events.panel-events]
            [anh-front.events.picture-events]
            [anh-front.events.picture-select-events]
            [anh-front.events.project-events]
            [anh-front.helpers                             :as helpers]
            [anh-front.tree.tree                           :as tree]
            [anh-front.tree.tree-events]
            [anh-public.config                             :as config]
            [anh-public.db                                 :as public-db]
            [anh-public.routes                             :as routes]
            [clojure.string                                :as str]
            [re-frame.core                                 :as rf]))

;; ---------------------------------------------------------------------------
;; Small helpers

(defn- encoded
  [value]
  (js/encodeURIComponent (str value)))

(defn- version-query
  [db]
  (str "?v=" (encoded (or (:manifest-version db) ""))))

(defn- data-uri
  [db segments]
  (str config/data-root "/"
       (str/join "/" (map encoded segments))
       (version-query db)))

(defn- sorted-visible-pictures
  "The same order and rating filter as the :sorted-pictures subscription."
  [db]
  (let [pictures     (get-in db [:picture-list :pictures] [])
        sort-field   (or (get-in db [:preferences :picture-sort-field]) "_id")
        filter-stars (or (:picture-filter-stars db) 0)]
    (->> pictures
         (helpers/sort-map-vector sort-field)
         (filter #(>= (or (get % "Rating") 0) filter-stars)))))

(defn- first-visible-path
  [db]
  (helpers/image-path (first (sorted-visible-pictures db))))

(defn- picture-paths
  [db]
  (mapv helpers/image-path (sorted-visible-pictures db)))

(defn- picture-index
  [paths focus]
  (or (first (keep-indexed #(when (= focus %2) %) paths)) 0))

(defn- null-response?
  [response]
  (let [text (str/trim (str response))]
    (or (= "" text) (= "null" text))))

;; ---------------------------------------------------------------------------
;; Effects and events normally provided by the private events namespace

(rf/reg-fx
  :set-html-focus
  (fn [element]
    (let [dom-element (.getElementById js/document element)]
      (when dom-element
        (.focus dom-element)))))

(rf/reg-event-fx
  :set-html-focus
  (fn [_ [_ element]]
    {:set-html-focus element}))

(rf/reg-event-db
  :store-preferences
  (fn [db _]
    db))

(rf/reg-event-db
  :public-initialize-db
  (fn [_ _]
    public-db/default-db))

(rf/reg-event-db
  :load-fail
  (fn [db [_ what]]
    (-> db
        (assoc :loading? false
               :keyword-loading? false
               :pending-photo nil
               :error (str "Could not load " (or what "gallery data") ".")))))

;; ---------------------------------------------------------------------------
;; Manifest and the initial static requests

(rf/reg-event-fx
  :public-load-manifest
  (fn [{:keys [db]} _]
    {:http-xhrio {:method          :get
                  :uri             (str config/data-root "/manifest.json?t="
                                        (.now js/Date))
                  :response-format (ajax/text-response-format)
                  :on-success      [:public-manifest-response]
                  :on-failure       [:load-fail "manifest"]}
     :db         (-> db
                     (assoc :loading? true)
                     (assoc :error "Loading gallery..."))}))

(rf/reg-event-fx
  :public-manifest-response
  (fn [{:keys [db]} [_ response]]
    (let [manifest (try
                     (js->clj (js/JSON.parse response))
                     (catch :default _ nil))]
      (if-not (map? manifest)
        {:dispatch [:load-fail "manifest"]}
        (let [image-base (get manifest "image-base")
              version    (get manifest "version")]
          {:db         (cond-> (-> db
                                   (assoc :manifest manifest)
                                   (assoc :manifest-version version)
                                   (assoc :public-loaded #{})
                                   (assoc :public-route-ready? false)
                                   (assoc :loading? true)
                                   (assoc :error "Loading projects and keywords..."))
                         (seq image-base)
                         (assoc-in [:preferences :remote-photos-root] image-base))
           :dispatch-n [[:request-projects]
                        [:load-keyword-tree]
                        [:load-keyword-index]]})))))

(rf/reg-event-db
  :public-mark-loaded
  (fn [db [_ source]]
    (update db :public-loaded (fnil conj #{}) source)))

(rf/reg-event-fx
  :public-maybe-ready
  (fn [{:keys [db]} _]
    (let [loaded (:public-loaded db)]
      (if (and (not (:public-route-ready? db))
               (every? #(contains? loaded %)
                       [:projects :keywords :keyword-index]))
        {:db       (-> db
                       (assoc :loading? false)
                       (assoc :keyword-loading? false)
                       (assoc :error ""))
         :dispatch [:public-root-ready]}
        {}))))

(rf/reg-event-fx
  :request-projects
  (fn [{:keys [db]} _]
    {:http-xhrio {:method          :get
                  :uri             (data-uri db ["projects.json"])
                  :response-format (ajax/text-response-format)
                  :on-success      [:public-projects-response]
                  :on-failure       [:load-fail "projects"]}
     :db         (assoc db :loading? true)}))

(rf/reg-event-fx
  :public-projects-response
  (fn [_ [_ response]]
    {:dispatch-n [[:projects-response response]
                  [:public-mark-loaded :projects]
                  [:public-maybe-ready]]}))

(rf/reg-event-fx
  :load-keyword-tree
  (fn [{:keys [db]} _]
    {:http-xhrio {:method          :get
                  :uri             (data-uri db ["keywords.json"])
                  :response-format (ajax/text-response-format)
                  :on-success      [:public-keywords-response]
                  :on-failure       [:load-fail "keywords"]}
     :db         (-> db
                     (assoc :keyword-loading? true)
                     (assoc :error "Loading keywords..."))}))

(rf/reg-event-fx
  :public-keywords-response
  (fn [_ [_ response]]
    {:dispatch-n [[:keywords-response response]
                  [:public-mark-loaded :keywords]
                  [:public-maybe-ready]]}))

(rf/reg-event-fx
  :load-keyword-index
  (fn [{:keys [db]} _]
    {:http-xhrio {:method          :get
                  :uri             (data-uri db ["keyword-index.json"])
                  :response-format (ajax/text-response-format)
                  :on-success      [:keyword-index-response]
                  :on-failure       [:load-fail "keyword index"]}
     :db         (assoc db :loading? true)}))

(rf/reg-event-fx
  :keyword-index-response
  (fn [{:keys [db]} [_ response]]
    (let [index (try
                  (js->clj (js/JSON.parse response))
                  (catch :default _ nil))]
      (if-not (map? index)
        {:dispatch [:load-fail "keyword index"]}
        {:db       (assoc db :keyword-index index)
         :dispatch-n [[:public-mark-loaded :keyword-index]
                      [:public-maybe-ready]]}))))

;; ---------------------------------------------------------------------------
;; Project photos

(rf/reg-event-fx
  :load-pictures-for-project
  (fn [{:keys [db]} [_ path]]
    (let [path (vec path)]
      (if-not (routes/project-exists? db path)
        {:db (-> db
                 (assoc :loading? false)
                 (assoc :error "Project not found."))}
        (let [pending       (:pending-photo db)
              pending-for?  (and pending
                                 (= 4 (count (:path pending)))
                                 (= path (subvec (:path pending) 0 3)))]
          {:http-xhrio {:method          :get
                        :uri             (data-uri db ["photos"
                                                      (nth path 0)
                                                      (nth path 1)
                                                      (str (nth path 2) ".json")])
                        :response-format (ajax/text-response-format)
                        :on-success      [:public-pictures-response]
                        :on-failure       [:load-fail
                                           (str "project " (str/join "/" path))]}
           :db         (cond-> (-> db
                                   (assoc :loading? true)
                                   (assoc :error "Loading pictures...")
                                   (assoc :picture-display-index 0)
                                   (assoc-in [:preferences :last-project] path))
                         (not pending-for?)
                         (assoc :pending-photo nil))})))))

(rf/reg-event-fx
  :public-pictures-response
  (fn [_ [_ response]]
    {:dispatch-n [[:pictures-response response]
                  [:public-pictures-loaded]]}))

(rf/reg-event-fx
  :public-pictures-loaded
  (fn [{:keys [db]} _]
    (let [pictures     (get-in db [:picture-list :pictures] [])
          paths        (set (keep helpers/image-path pictures))
          pending      (:pending-photo db)
          pending-path (let [path (:path pending)]
                         (cond
                           (string? path)     path
                           (sequential? path) (str/join "/" path)
                           :else              nil))
          pending?     (and (string? pending-path)
                            (contains? paths pending-path))
          first-path   (first-visible-path db)]
      (cond
        pending
        (if pending?
          {:db         (-> db
                           (assoc-in [:picture-list :focus] pending-path)
                           (assoc-in [:picture-list :selected] [])
                           (assoc :pending-photo nil)
                           (assoc :picture-display-index 1)
                           (assoc :error ""))
           :dispatch-n [[:set-panel-focus :pictures]
                        [:public-sync-hash]]}
          ;; The project exists but this photo did not survive the publication
          ;; policy. Leave the invalid hash untouched.
          {:db (-> db
                   (assoc-in [:picture-list :focus] (or first-path ""))
                   (assoc-in [:picture-list :selected] [])
                   (assoc :pending-photo nil)
                   (assoc :picture-display-index 0)
                   (assoc :error "Photo not found."))})

        :else
        {:db       (-> db
                       (assoc-in [:picture-list :focus] (or first-path ""))
                       (assoc-in [:picture-list :selected] [])
                       (assoc :picture-display-index 0))
         :dispatch [:public-sync-hash]}))))

;; ---------------------------------------------------------------------------
;; Keyword photos

(rf/reg-event-fx
  :load-all-keyword-pics
  (fn [{:keys [db]} [_ kw]]
    (let [id (get (:keyword-index db) kw)]
      (if-not (string? id)
        {:db (-> db
                 (assoc :loading? false)
                 (assoc :error (str "Keyword not found: " kw)))}
        {:http-xhrio {:method          :get
                      :uri             (data-uri db ["keyword-photos"
                                                    (str id ".json")])
                      :response-format (ajax/text-response-format)
                      :on-success      [:public-keyword-pics-response]
                      :on-failure       [:load-fail (str "keyword " kw)]}
         :db         (-> db
                         (assoc :loading? true)
                         (assoc :error (str "Loading all pictures for " kw "..."))
                         (assoc :picture-display-index 0)
                         (assoc :pending-photo nil))}))))

(rf/reg-event-fx
  :load-keyword-pics
  (fn [_ [_ kw]]
    {:dispatch [:load-all-keyword-pics kw]}))

(rf/reg-event-fx
  :load-best-picture
  (fn [{:keys [db]} [_ kw]]
    (let [id (get (:keyword-index db) kw)]
      (if-not (string? id)
        {:db (-> db
                 (assoc :loading? false)
                 (assoc :error (str "Keyword not found: " kw)))}
        {:http-xhrio {:method          :get
                      :uri             (data-uri db ["keywords" id "best.json"])
                      :response-format (ajax/text-response-format)
                      :on-success      [:public-best-picture-response]
                      :on-failure       [:load-fail (str "best picture for " kw)]}
         :db         (-> db
                         (assoc :loading? true)
                         (assoc :error (str "Loading best picture for " kw "..."))
                         (assoc :picture-display-index 0)
                         (assoc :pending-photo nil))}))))

(rf/reg-event-fx
  :public-keyword-pics-response
  (fn [_ [_ response]]
    {:dispatch-n [[:keyword-pics-response response]
                  [:public-keyword-pics-loaded]]}))

(rf/reg-event-fx
  :public-best-picture-response
  (fn [{:keys [db]} [_ response]]
    (if (null-response? response)
      {:db       (-> db
                     (assoc :loading? false)
                     (assoc :displaying :keywords)
                     (assoc :picture-display-index 0)
                     (assoc :pending-photo nil)
                     (assoc :error "No picture for this keyword.")
                     (assoc-in [:picture-list :pictures] [])
                     (assoc-in [:picture-list :focus] "")
                     (assoc-in [:picture-list :selected] []))
       :dispatch [:public-sync-hash]}
      {:dispatch-n [[:keyword-pic-response response]
                    [:public-keyword-pics-loaded]]})))

(rf/reg-event-fx
  :public-keyword-pics-loaded
  (fn [{:keys [db]} _]
    {:db       (-> db
                   (assoc :pending-photo nil)
                   (assoc :picture-display-index 0))
     :dispatch [:public-sync-hash]}))

;; ---------------------------------------------------------------------------
;; Navigation overrides

(rf/reg-event-fx
  :go-to-project
  (fn [{:keys [db]} [_ path]]
    (let [path (vec path)]
      (if-not (routes/project-exists? db path)
        {:db (-> db
                 (assoc :loading? false)
                 (assoc :error "Project not found."))}
        (let [pending      (:pending-photo db)
              keep-pending? (and pending
                                 (= 4 (count (:path pending)))
                                 (= path (subvec (:path pending) 0 3)))]
          {:db         (cond-> (-> db
                                   (assoc-in [:project-tree :focus] path)
                                   (assoc :error ""))
                         (not keep-pending?)
                         (assoc :pending-photo nil))
           :dispatch-n [[:set-left-panel :projects]
                        [:load-pictures-for-project path]
                        [:expand-path [:project-tree path]]]})))))

(rf/reg-event-fx
  :fetch-pictures
  (fn [{:keys [db]} _]
    (let [path (get-in db [:project-tree :focus])]
      (if (and (= 3 (count path))
               (routes/project-exists? db path))
        {:dispatch [:go-to-project path]}
        {:db db}))))

(rf/reg-event-fx
  :next-project-open
  (fn [{:keys [db]} _]
    (let [tr      (:project-tree db)
          path    (:focus tr)
          newpath (tree/next-node tr path)]
      (if (and (= 3 (count newpath))
               (routes/project-exists? db newpath))
        {:dispatch [:go-to-project newpath]}
        {:dispatch [:next-node :project-tree]}))))

(rf/reg-event-fx
  :prev-project-open
  (fn [{:keys [db]} _]
    (let [tr      (:project-tree db)
          path    (:focus tr)
          newpath (tree/prev-node tr path)]
      (if (and (= 3 (count newpath))
               (routes/project-exists? db newpath))
        {:dispatch [:go-to-project newpath]}
        {:dispatch [:prev-node :project-tree]}))))

(rf/reg-event-fx
  :keyword-open
  (fn [{:keys [db]} _]
    (let [focus (get-in db [:keyword-tree :focus])
          kw    (last focus)]
      (if (and (string? kw) (routes/keyword-exists? db kw))
        {:db       (-> db
                       (assoc :keyword-pic-display-all true)
                       (assoc :picture-display-index 0)
                       (assoc :pending-photo nil))
         :dispatch [:load-all-keyword-pics kw]}
        {:db (assoc db :error "Keyword not found.")}))))

(rf/reg-event-fx
  :open-keyword
  (fn [{:keys [db]} [_ kw]]
    (let [path (routes/keyword-path db kw)]
      (if-not (and (routes/keyword-exists? db kw) (seq path))
        {:db (assoc db :error (str "Keyword not found: " kw))}
        {:db         (-> db
                         (assoc-in [:keyword-tree :focus] path)
                         (assoc :keyword-pic-display-all true)
                         (assoc :picture-display-index 0)
                         (assoc :pending-photo nil)
                         (assoc :error ""))
         :dispatch-n [[:set-left-panel :keywords]
                      [:expand-path [:keyword-tree path]]
                      [:load-all-keyword-pics kw]]}))))

(rf/reg-event-fx
  :keyword-pics
  (fn [{:keys [db]} [_ kw]]
    (let [all? (not (false? (:keyword-pic-display-all db)))]
      {:db       (-> db
                     (assoc :picture-display-index 0)
                     (assoc :pending-photo nil))
       :dispatch (if all?
                   [:load-all-keyword-pics kw]
                   [:load-best-picture kw])})))

(rf/reg-event-fx
  :toggle-keyword-pic-display
  (fn [{:keys [db]} _]
    (let [focus (get-in db [:keyword-tree :focus])
          kw    (last focus)
          all?  (not (false? (:keyword-pic-display-all db)))]
      {:db       (-> db
                     (assoc :keyword-pic-display-all (not all?))
                     (assoc :picture-display-index 0)
                     (assoc :pending-photo nil))
       :dispatch [:keyword-pics kw]})))

(defn- keyword-step
  [db next-fn]
  (let [tr      (:keyword-tree db)
        path    (if (< 0 (count (:focus tr)))
                  (:focus tr)
                  ["Root"])
        newpath (next-fn tr path)
        kw      (last newpath)
        all?    (not (false? (:keyword-pic-display-all db)))]
    (cond-> {:db       (-> db
                          (assoc :keyword-tree (assoc tr :focus newpath))
                          (assoc :picture-display-index 0)
                          (assoc :pending-photo nil))
             :scroll   (str/join "-" newpath)}
      (and (string? kw) (routes/keyword-exists? db kw))
      (assoc :dispatch (if all?
                         [:load-all-keyword-pics kw]
                         [:load-best-picture kw])))))

(rf/reg-event-fx
  :next-keyword-open
  (fn [{:keys [db]} _]
    (keyword-step db tree/next-node)))

(rf/reg-event-fx
  :prev-keyword-open
  (fn [{:keys [db]} _]
    (keyword-step db tree/prev-node)))

;; ---------------------------------------------------------------------------
;; Read-only display and selection overrides

(rf/reg-event-fx
  :set-display
  (fn [{:keys [db]} [_ display-type]]
    (let [index    (if (= display-type 1) 1 0)
          pictures (get-in db [:picture-list :pictures] [])
          paths    (set (keep helpers/image-path pictures))
          focus    (get-in db [:picture-list :focus])]
      (if (and (= index 1) (not (contains? paths focus)))
        (if-let [path (first-visible-path db)]
          {:db         (-> db
                           (assoc :picture-display-index 1)
                           (assoc-in [:picture-list :focus] path)
                           (assoc-in [:picture-list :selected] []))
           :dispatch-n [[:set-panel-focus :pictures]
                        [:public-sync-hash]]}
          {:db (-> db
                   (assoc :picture-display-index 0)
                   (assoc :error "No pictures to show."))})
        {:db       (-> db
                       (assoc :picture-display-index index)
                       (cond-> (= index 1)
                         (assoc-in [:picture-list :selected] [])))
         :dispatch-n (cond-> [[:public-sync-hash]]
                       (= index 1)
                       (conj [:set-panel-focus :pictures]))}))))

(rf/reg-event-fx
  :toggle-select-and-focus
  (fn [{:keys [db]} [_ pic]]
    (let [paths (set (keep helpers/image-path
                           (get-in db [:picture-list :pictures] [])))]
      (if (and (string? pic) (contains? paths pic))
        {:db         (-> db
                         (assoc-in [:picture-list :focus] pic)
                         (assoc-in [:picture-list :selected] [])
                         (assoc :picture-display-index 1))
         :dispatch-n [[:set-panel-focus :pictures]
                      [:public-sync-hash]]}
        {:db (assoc db :error "Picture not found.")}))))

(defn- move-picture
  [db index]
  (let [paths (picture-paths db)]
    (if (seq paths)
      (let [index (max 0 (min (dec (count paths)) index))
            path  (nth paths index)]
        {:db               (assoc-in db [:picture-list :focus] path)
         :scroll-into-view path
         :dispatch         [:public-sync-hash]})
      {:dispatch [:public-sync-hash]})))

(defn- move-picture-by
  [db delta]
  (let [paths (picture-paths db)
        focus (get-in db [:picture-list :focus])]
    (if (seq paths)
      (move-picture db (+ (picture-index paths focus) delta))
      {:dispatch [:public-sync-hash]})))

(rf/reg-event-fx
  :next-picture
  (fn [{:keys [db]} _]
    (move-picture-by db 1)))

(rf/reg-event-fx
  :prev-picture
  (fn [{:keys [db]} _]
    (move-picture-by db -1)))

(rf/reg-event-fx
  :down-picture
  (fn [{:keys [db]} _]
    (move-picture-by db (or (get-in db [:preferences :picture-columns]) 5))))

(rf/reg-event-fx
  :up-picture
  (fn [{:keys [db]} _]
    (move-picture-by db (- (or (get-in db [:preferences :picture-columns]) 5)))))

(rf/reg-event-fx
  :set-left-panel
  (fn [{:keys [db]} [_ new-panel]]
    (let [panel (if (#{:projects :keywords} new-panel)
                  new-panel
                  :projects)]
      {:db         (-> db
                       (assoc :left-panel-display panel)
                       (assoc :panel-focus :left))
       :dispatch-n [[:set-keys-for :left]
                    [:set-html-focus "panel-1"]]})))
