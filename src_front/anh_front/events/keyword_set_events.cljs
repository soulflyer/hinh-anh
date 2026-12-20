(ns anh-front.events.keyword-set-events
  "Keywording-sets stored in the photo-api database.

  Active keyword slots live in [:preferences :keyword-slots] as a positional
  vector indexed by the characters in :keyword-shortcuts; nil is an empty
  slot. Stored sets are fetched from /api/keywording-sets with positional
  keyword vectors. Loading a stored set copies its slots into the active
  slots and remembers its name in :loaded-keyword-set; subsequent active slot
  edits auto-save back to that set."
  (:require [ajax.core            :as ajax]
            [anh-front.keyword-slots :as keyword-slots]
            [clojure.string        :as str]
            [cognitect.transit     :as transit]
            [re-frame.core         :as rf]))

;;; ---------------------------------------------------------------------------
;;; Helpers

(def ^:private autosave-delay-ms 250)
(def ^:private autosave-timer (atom nil))

(defn- clear-autosave-timer!
  []
  (when-let [timer @autosave-timer]
    (js/clearTimeout timer)
    (reset! autosave-timer nil)))

(rf/reg-fx
  :schedule-keyword-set-autosave
  (fn [_]
    (clear-autosave-timer!)
    (reset! autosave-timer
            (js/setTimeout
              (fn []
                (reset! autosave-timer nil)
                (rf/dispatch [:persist-pending-keyword-set]))
              autosave-delay-ms))))

(defn- normalize-slots
  [keywords]
  (keyword-slots/normalize-slots keywords))

(defn- read-json-response
  [response]
  (cond
    (string? response) (try
                         (transit/read (transit/reader :json) response)
                         (catch :default _ nil))
    :else response))

(defn- normalize-set-entry
  [entry]
  (let [name     (some-> (or (get entry "name") (:name entry)) str str/trim)
        shortcut (some-> (or (get entry "shortcut") (:shortcut entry)) str str/trim not-empty)
        keywords (or (get entry "keywords") (:keywords entry) [])]
    (when (seq name)
      {:name     name
       :shortcut shortcut
       :keywords (normalize-slots keywords)})))

(defn- normalize-sets
  [sets]
  (->> sets
       (keep normalize-set-entry)
       (sort-by :name)
       vec))

(defn- normalize-local-sets
  "Legacy local sets store a plain keyword list. Convert that list using the
  old normalized order into consecutive positional slots."
  [sets]
  (->> sets
       (keep (fn [entry]
               (let [name     (some-> (or (get entry "name") (:name entry)) str str/trim)
                     keywords (or (get entry "keywords") (:keywords entry) [])]
                 (when (seq name)
                   {:name     name
                    :keywords (keyword-slots/legacy-keywords->slots keywords)}))))
       (reduce (fn [by-name {:keys [name] :as entry}]
                 (assoc by-name name entry))
               {})
       vals
       (sort-by :name)
       vec))

(defn- api-root
  [db]
  (get-in db [:preferences :api-root]))

(defn- http-request
  [db method path params on-success on-failure]
  (cond-> {:method          method
           :uri             (str (api-root db) path)
           :cross-origin    true
           :format          (ajax/json-request-format)
           :response-format (ajax/json-response-format {:keywords? true})
           :on-success      on-success
           :on-failure      on-failure}
    (some? params) (assoc :params params)))

(defn- put-set-request
  [db name keywords shortcut on-success on-failure]
  (http-request db :put "/keywording-sets"
                (cond-> {:name name :keywords (normalize-slots keywords)}
                  (not-empty shortcut) (assoc :shortcut shortcut))
                on-success on-failure))

(defn- rename-set-request
  [db from to]
  (http-request db :post "/keywording-sets/rename"
                {:from from :to to}
                [:keywording-set-renamed from to]
                [:keywording-set-rename-failed from to]))

(defn- status-suffix
  [failure]
  (when-let [status (:status failure)]
    (str " (HTTP " status ")")))

(defn- persist-failure-message
  [name failure]
  (str "Could not save keywording-set \"" name "\"" (status-suffix failure) "."))

(defn- next-free-shortcut
  "Only used by legacy local-set import so old users keep their previous keys.
  Normal user actions never auto-pick a slot."
  [db]
  (let [used (set (keep :shortcut (:keywording-sets db)))
        pool (get-in db [:preferences :keyword-set-shortcuts])]
    (some #(when-not (contains? used %) %) (seq (or pool "")))))

(defn- take-pending-save
  [db]
  (let [pending (:keyword-set-save-pending db)]
    (when pending
      (clear-autosave-timer!))
    [(dissoc db :keyword-set-save-pending) pending]))

(defn- pending-put-request
  ([db pending]
   (pending-put-request db pending
                        [:keywording-set-persisted pending]
                        [:keywording-set-persist-failed pending]))
  ([db pending on-success on-failure]
   (put-set-request db
                    (:name pending)
                    (:keywords pending)
                    nil
                    on-success
                    on-failure)))

(defn- replace-set-keywords
  [sets name keywords]
  (mapv (fn [set]
          (if (= name (:name set))
            (assoc set :keywords (normalize-slots keywords))
            set))
        sets))

(defn- apply-pending-persisted
  [db pending]
  (-> db
      (assoc :keywording-sets
             (replace-set-keywords (:keywording-sets db)
                                   (:name pending)
                                   (:keywords pending)))
      (assoc :keywording-sets-error "")))

(defn- replace-or-add-set
  [sets {:keys [name] :as entry}]
  (->> sets
       (remove #(= name (:name %)))
       (cons entry)
       (sort-by :name)
       vec))

(defn- apply-set-in-slot
  "Store `entry` in `sets`, moving it to `shortcut`. Any previous occupant of
  `shortcut` becomes unassigned; all other slots are left untouched."
  [sets name keywords shortcut]
  (let [entry  {:name     name
                :shortcut shortcut
                :keywords (normalize-slots keywords)}
        others (->> sets
                    (remove #(= name (:name %)))
                    (map (fn [set]
                           (if (and shortcut (= shortcut (:shortcut set)))
                             (assoc set :shortcut nil)
                             set))))]
    (vec (sort-by :name (cons entry others)))))

(defn- current-slots
  [db]
  (normalize-slots (get-in db [:preferences :keyword-slots])))

(defn- clear-set-status
  [db]
  (assoc db
         :keywording-sets-error ""
         :keywording-sets-message ""))

(defn- slot-change-effects
  [db updated-slots]
  (let [loaded (:loaded-keyword-set db)
        db     (cond-> (assoc-in db [:preferences :keyword-slots] updated-slots)
                 loaded (assoc :keyword-set-save-pending
                               {:name loaded :keywords updated-slots}))]
    (cond-> {:db          db
             :dispatch-n  [[:store-preferences]
                           [:set-keys-for :left]]}
      loaded (assoc :schedule-keyword-set-autosave true))))

;;; ---------------------------------------------------------------------------
;;; Loading and legacy import

(rf/reg-event-fx
  :load-keywording-sets
  (fn [{:keys [db]} _]
    (if (:read-only? db)
      {}
      {:db         (-> db
                       (assoc :keywording-sets-status :loading)
                       (assoc :keywording-sets-error ""))
       :http-xhrio (http-request db :get "/keywording-sets" nil
                                 [:keywording-sets-response]
                                 [:keywording-sets-load-failed])})))

(rf/reg-event-fx
  :keywording-sets-response
  (fn [{:keys [db]} [_ response]]
    (let [sets       (normalize-sets (read-json-response response))
          db         (-> db
                         (assoc :keywording-sets sets)
                         (assoc :keywording-sets-status :ready)
                         (assoc :keywording-sets-error ""))
          prefs      (get-in db [:preferences])
          local-sets (normalize-local-sets (:keyword-sets prefs))
          import?    (and (seq local-sets)
                          (or (empty? sets)
                              (:keyword-sets-import-pending prefs)))]
      (if import?
        (let [db       (assoc-in db [:preferences :keyword-sets-import-pending] true)
              existing (set (map :name sets))
              missing  (remove #(existing (:name %)) local-sets)]
          (if (empty? missing)
            {:db         (-> db
                             (assoc-in [:preferences :keyword-sets] [])
                             (assoc-in [:preferences :keyword-sets-import-pending] false))
             :dispatch-n [[:store-preferences]
                          [:set-keys-for :left]]}
            {:db         db
             :dispatch-n [[:store-preferences]
                          [:set-keys-for :left]
                          [:import-next-legacy-keyword-set]]}))
        {:db       db
         :dispatch [:set-keys-for :left]}))))

(rf/reg-event-db
  :keywording-sets-load-failed
  (fn [db [_ failure]]
    (-> db
        (assoc :keywording-sets-status :error)
        (assoc :keywording-sets-error
               (str "Could not load keywording-sets" (status-suffix failure) ".")))))

(rf/reg-event-fx
  :import-next-legacy-keyword-set
  (fn [{:keys [db]} _]
    (let [local-sets (normalize-local-sets (get-in db [:preferences :keyword-sets]))
          existing   (set (map :name (:keywording-sets db)))
          missing    (->> local-sets
                          (remove #(existing (:name %)))
                          (sort-by :name)
                          vec)]
      (if (empty? missing)
        {:db         (-> db
                         (assoc-in [:preferences :keyword-sets] [])
                         (assoc-in [:preferences :keyword-sets-import-pending] false))
         :dispatch-n [[:store-preferences]
                      [:set-keys-for :left]]}
        (let [{:keys [name keywords]} (first missing)
              shortcut (next-free-shortcut db)]
          {:http-xhrio (put-set-request
                         db name keywords shortcut
                         [:legacy-keyword-set-imported name keywords shortcut]
                         [:legacy-keyword-set-import-failed name])})))))

(rf/reg-event-fx
  :legacy-keyword-set-imported
  (fn [{:keys [db]} [_ name keywords shortcut _response]]
    (let [sets (replace-or-add-set (:keywording-sets db)
                                   {:name     name
                                    :keywords keywords
                                    :shortcut shortcut})]
      {:db       (-> db
                     (assoc :keywording-sets sets)
                     (assoc :keywording-sets-error ""))
       :dispatch [:import-next-legacy-keyword-set]})))

(rf/reg-event-db
  :legacy-keyword-set-import-failed
  (fn [db [_ name failure]]
    (assoc db :keywording-sets-error
           (str "Could not import keywording-set \"" name "\""
                (status-suffix failure) "."))))

;;; ---------------------------------------------------------------------------
;;; Active keyword slots

(rf/reg-event-fx
  :set-keyword-slot
  (fn [{:keys [db]} [_ index keyword]]
    (let [updated (keyword-slots/assoc-slot (current-slots db) index keyword)]
      (slot-change-effects db updated))))

(rf/reg-event-fx
  :clear-keyword-slot
  (fn [{:keys [db]} [_ index]]
    (let [updated (keyword-slots/clear-slot (current-slots db) index)]
      (slot-change-effects db updated))))

(rf/reg-event-fx
  :fill-keyword-set
  (fn [{:keys [db]} _]
    (let [current-keywords @(rf/subscribe [:current-keywords])
          slots            (keyword-slots/legacy-keywords->slots current-keywords)
          [db pending]     (take-pending-save db)
          flush-request    (when pending (pending-put-request db pending))]
      (cond-> {:db         (-> db
                               (assoc-in [:preferences :keyword-slots] slots)
                               (assoc :loaded-keyword-set nil)
                               (assoc :error "Set keywords"))
               :dispatch-n [[:store-preferences]
                            [:set-keys-for :left]]}
        flush-request (assoc :http-xhrio flush-request)))))

(rf/reg-event-fx
  :set-keyword-set-by-name
  (fn [{:keys [db]} [_ name]]
    (if-let [set-entry (some #(when (= name (:name %)) %) (:keywording-sets db))]
      (let [[db pending]   (take-pending-save db)
            keywords       (if (and pending (= (:name pending) name))
                             (:keywords pending)
                             (:keywords set-entry))
            flush-request  (when pending (pending-put-request db pending))]
        (cond-> {:db         (-> db
                                 (assoc-in [:preferences :keyword-slots]
                                           (normalize-slots keywords))
                                 (assoc :loaded-keyword-set name)
                                 (assoc :error (str "Loaded keywording-set " name)))
                 :dispatch-n [[:store-preferences]
                              [:set-keys-for :left]]}
          flush-request (assoc :http-xhrio flush-request)))
      {:db (assoc db :keywording-sets-error
                  (str "Keywording-set not found: " name))})))

(rf/reg-event-fx
  :clear-keywords
  (fn [{:keys [db]} _]
    (let [[db pending]    (take-pending-save db)
          flush-request   (when pending (pending-put-request db pending))]
      (cond-> {:db         (-> db
                               (assoc-in [:preferences :keyword-slots] [])
                               (assoc :loaded-keyword-set nil)
                               (assoc :error "Cleared keywords"))
               :dispatch-n [[:store-preferences]
                            [:set-keys-for :left]]}
        flush-request (assoc :http-xhrio flush-request)))))

;;; ---------------------------------------------------------------------------
;;; Auto-save of the loaded set

(rf/reg-event-fx
  :persist-pending-keyword-set
  (fn [{:keys [db]} _]
    (let [[db pending] (take-pending-save db)]
      (if pending
        (assoc {:db db}
               :http-xhrio (pending-put-request db pending))
        {:db db}))))

(rf/reg-event-db
  :keywording-set-persisted
  (fn [db [_ pending _response]]
    (apply-pending-persisted db pending)))

(rf/reg-event-db
  :keywording-set-persist-failed
  (fn [db [_ pending failure]]
    (assoc db :keywording-sets-error
           (persist-failure-message (:name pending) failure))))

;;; ---------------------------------------------------------------------------
;;; Saving, overwriting and deleting

(rf/reg-event-fx
  :save-keyword-set
  (fn [{:keys [db]} [_ new-name]]
    (let [name (some-> new-name str str/trim)]
      (cond
        (str/blank? name)
        {:db (assoc db :keywording-sets-error "Set name must not be blank")}

        (some #(= name (:name %)) (:keywording-sets db))
        {:db       (assoc db :keywording-set-confirm
                          {:action :overwrite :name name})
         :dispatch [:close-popovers]}

        :else
        (let [keywords (current-slots db)]
          {:db         (-> db
                           clear-set-status
                           (assoc :keywording-sets-error ""))
           :http-xhrio (put-set-request
                         db name keywords nil
                         [:keywording-set-created name keywords nil]
                         [:keywording-set-save-failed name])
           :dispatch   [:close-popovers]})))))

(rf/reg-event-fx
  :keywording-set-created
  (fn [{:keys [db]} [_ name keywords shortcut _response]]
    (let [sets (replace-or-add-set (:keywording-sets db)
                                   {:name     name
                                    :keywords (normalize-slots keywords)
                                    :shortcut shortcut})]
      {:db       (-> db
                     clear-set-status
                     (assoc :keywording-sets sets)
                     (assoc :keywording-sets-message
                            (str "Saved \"" name "\" as an unassigned keywording-set. "
                                 "Assign it from a keywording-set slot picker.")))
       :dispatch [:set-keys-for :left]})))

(rf/reg-event-db
  :keywording-set-save-failed
  (fn [db [_ name failure]]
    (-> db
        (assoc :keywording-sets-error
               (persist-failure-message name failure))
        (assoc :keywording-sets-message ""))))

(rf/reg-event-db
  :request-delete-keywording-set
  (fn [db [_ name]]
    (assoc db :keywording-set-confirm {:action :delete :name name})))

(rf/reg-event-db
  :cancel-keywording-set-confirm
  (fn [db _]
    (assoc db :keywording-set-confirm nil)))

(rf/reg-event-fx
  :confirm-keywording-set-action
  (fn [{:keys [db]} _]
    (let [confirm (:keywording-set-confirm db)
          db      (assoc db :keywording-set-confirm nil)]
      (case (:action confirm)
        :overwrite
        (let [name     (:name confirm)
              keywords (current-slots db)]
          {:db         (-> db clear-set-status)
           :http-xhrio (put-set-request
                         db name keywords nil
                         [:keywording-set-overwritten name keywords]
                         [:keywording-set-save-failed name])})

        :overwrite-in-slot
        (let [name     (:name confirm)
              shortcut (:shortcut confirm)
              [db pending] (take-pending-save db)
              keywords (current-slots db)
              db       (clear-set-status db)]
          (if pending
            {:db         db
             :http-xhrio (pending-put-request
                           db pending
                           [:create-in-slot-after-flush pending name shortcut keywords]
                           [:create-in-slot-flush-failed pending])}
            {:db         db
             :http-xhrio (put-set-request
                           db name keywords shortcut
                           [:keywording-set-created-in-slot name keywords shortcut]
                           [:keywording-set-create-in-slot-failed name shortcut])}))

        :delete
        (let [name            (:name confirm)
              pending         (:keyword-set-save-pending db)
              cancel-pending? (= name (:name pending))]
          (when cancel-pending?
            (clear-autosave-timer!))
          {:db         (cond-> (clear-set-status db)
                         cancel-pending? (dissoc :keyword-set-save-pending))
           :http-xhrio (http-request db :delete "/keywording-sets"
                                     {:name name}
                                     [:keywording-set-deleted name]
                                     [:keywording-set-delete-failed name])})

        {:db db}))))

(rf/reg-event-fx
  :keywording-set-overwritten
  (fn [{:keys [db]} [_ name keywords _response]]
    (let [clear-pending? (= name (get-in db [:keyword-set-save-pending :name]))
          db             (cond-> (-> db
                                     clear-set-status
                                     (assoc :keywording-sets
                                            (replace-set-keywords (:keywording-sets db)
                                                                  name
                                                                  keywords))
                                     (assoc :keywording-sets-message
                                            (str "Overwrote keywording-set \"" name "\".")))
                           clear-pending? (dissoc :keyword-set-save-pending))]
      (when clear-pending?
        (clear-autosave-timer!))
      {:db       db
       :dispatch [:set-keys-for :left]})))

(rf/reg-event-db
  :keywording-set-delete-failed
  (fn [db [_ name failure]]
    (-> db
        (assoc :keywording-sets-error
               (str "Could not delete keywording-set \"" name "\""
                    (status-suffix failure) "."))
        (assoc :keywording-sets-message ""))))

(rf/reg-event-fx
  :keywording-set-deleted
  (fn [{:keys [db]} [_ name _response]]
    (let [pending? (:name (:keyword-set-save-pending db))
          loaded?  (= name (:loaded-keyword-set db))
          db       (-> db
                       clear-set-status
                       (assoc :keywording-sets
                              (vec (remove #(= name (:name %))
                                           (:keywording-sets db))))
                       (assoc :keywording-sets-message
                              (str "Deleted keywording-set \"" name "\"."))
                       (cond-> loaded? (assoc :loaded-keyword-set nil)))]
      (when (= name pending?)
        (clear-autosave-timer!))
      {:db       (cond-> db
                   (= name pending?) (dissoc :keyword-set-save-pending))
       :dispatch [:set-keys-for :left]})))

;;; ---------------------------------------------------------------------------
;;; Create current keywords as a new set directly in a slot

(rf/reg-event-fx
  :create-keywording-set-in-slot
  (fn [{:keys [db]} [_ raw-name target-shortcut]]
    (let [name (some-> raw-name str str/trim)]
      (cond
        (str/blank? name)
        {:db (-> db
                 (assoc :keywording-sets-error "Set name must not be blank.")
                 (assoc :keywording-sets-message ""))}

        (some #(= name (:name %)) (:keywording-sets db))
        {:db (-> db
                 (assoc :keywording-sets-message "")
                 (assoc :keywording-set-confirm
                        {:action   :overwrite-in-slot
                         :name     name
                         :shortcut target-shortcut}))}

        :else
        (let [[db pending] (take-pending-save db)
              keywords     (current-slots db)
              db           (clear-set-status db)]
          (if pending
            {:db         db
             :http-xhrio (pending-put-request
                           db pending
                           [:create-in-slot-after-flush pending name target-shortcut keywords]
                           [:create-in-slot-flush-failed pending])}
            {:db         db
             :http-xhrio (put-set-request
                           db name keywords target-shortcut
                           [:keywording-set-created-in-slot name keywords target-shortcut]
                           [:keywording-set-create-in-slot-failed name target-shortcut])}))))))

(rf/reg-event-fx
  :create-in-slot-after-flush
  (fn [{:keys [db]} [_ pending name target-shortcut keywords _response]]
    (let [db (apply-pending-persisted db pending)]
      {:db         db
       :http-xhrio (put-set-request
                     db name keywords target-shortcut
                     [:keywording-set-created-in-slot name keywords target-shortcut]
                     [:keywording-set-create-in-slot-failed name target-shortcut])})))

(rf/reg-event-db
  :create-in-slot-flush-failed
  (fn [db [_ pending failure]]
    (-> db
        (assoc :keywording-sets-error
               (str (persist-failure-message (:name pending) failure)
                    " Creation was aborted."))
        (assoc :keywording-sets-message ""))))

(rf/reg-event-fx
  :keywording-set-created-in-slot
  (fn [{:keys [db]} [_ name keywords shortcut _response]]
    (let [sets (apply-set-in-slot (:keywording-sets db) name keywords shortcut)]
      {:db       (-> db
                     clear-set-status
                     (assoc :keywording-sets sets)
                     (assoc :keywording-sets-message
                            (str "Saved \"" name "\" in slot \"" shortcut
                                 "\" and loaded it."))
                     (assoc :loaded-keyword-set name)
                     (assoc :keywording-set-picker nil)
                     (assoc :keywording-set-confirm nil))
       :dispatch [:set-keys-for :left]})))

(rf/reg-event-db
  :keywording-set-create-in-slot-failed
  (fn [db [_ name _shortcut failure]]
    (-> db
        (assoc :keywording-sets-error
               (persist-failure-message name failure))
        (assoc :keywording-sets-message ""))))

;;; ---------------------------------------------------------------------------
;;; Rename

(rf/reg-event-db
  :start-keywording-set-rename
  (fn [db [_ name]]
    (assoc db :keywording-set-renaming {:from name :error ""})))

(rf/reg-event-db
  :cancel-keywording-set-rename
  (fn [db _]
    (assoc db :keywording-set-renaming nil)))

(rf/reg-event-fx
  :rename-keyword-set
  (fn [{:keys [db]} [_ from to]]
    (let [from (some-> from str str/trim)
          to   (some-> to str str/trim)]
      (cond
        (str/blank? to)
        {:db (assoc-in db [:keywording-set-renaming :error]
                       "Set name must not be blank")}

        (= from to)
        {:db (assoc db :keywording-set-renaming nil)}

        (some #(= to (:name %)) (:keywording-sets db))
        {:db (assoc-in db [:keywording-set-renaming :error]
                       (str "A keywording-set named \"" to "\" already exists."))}

        (not (some #(= from (:name %)) (:keywording-sets db)))
        {:db (-> db
                 (assoc :keywording-set-renaming nil)
                 (assoc :keywording-sets-error
                        (str "Keywording-set not found: " from)))}

        :else
        (let [[db pending] (take-pending-save db)
              db           (clear-set-status
                             (assoc-in db [:keywording-set-renaming :error] ""))]
          (if pending
            {:db         db
             :http-xhrio (pending-put-request
                           db pending
                           [:rename-keyword-set-after-flush pending from to]
                           [:rename-keyword-set-flush-failed pending from to])}
            {:db         db
             :http-xhrio (rename-set-request db from to)}))))))

(rf/reg-event-fx
  :rename-keyword-set-after-flush
  (fn [{:keys [db]} [_ pending from to _response]]
    (let [db (apply-pending-persisted db pending)]
      {:db         db
       :http-xhrio (rename-set-request db from to)})))

(rf/reg-event-db
  :rename-keyword-set-flush-failed
  (fn [db [_ pending _from _to failure]]
    (-> db
        (assoc :keywording-sets-error
               (persist-failure-message (:name pending) failure))
        (assoc-in [:keywording-set-renaming :error]
                  "Could not save the current changes before renaming."))))

(rf/reg-event-fx
  :keywording-set-renamed
  (fn [{:keys [db]} [_ from to _response]]
    (let [sets   (->> (:keywording-sets db)
                      (map (fn [set]
                             (if (= from (:name set))
                               (assoc set :name to)
                               set)))
                      (sort-by :name)
                      vec)
          loaded (:loaded-keyword-set db)]
      {:db       (cond-> (-> db
                             clear-set-status
                             (assoc :keywording-sets sets)
                             (assoc :keywording-set-renaming nil)
                             (assoc :keywording-sets-message
                                    (str "Renamed \"" from "\" to \"" to "\".")))
                   (= loaded from) (assoc :loaded-keyword-set to))
       :dispatch [:set-keys-for :left]})))

(rf/reg-event-db
  :keywording-set-rename-failed
  (fn [db [_ from to failure]]
    (let [message (if (= 409 (:status failure))
                    (str "A keywording-set named \"" to "\" already exists.")
                    (str "Could not rename keywording-set \"" from "\""
                         (status-suffix failure) "."))
          renaming (:keywording-set-renaming db)]
      (cond-> (-> db
                  (assoc :keywording-sets-error message)
                  (assoc :keywording-sets-message ""))
        (and renaming (= from (:from renaming)))
        (assoc-in [:keywording-set-renaming :error] message)))))

;;; ---------------------------------------------------------------------------
;;; Slot assignment, clear and picker

(rf/reg-event-db
  :open-keywording-set-picker
  (fn [db [_ target-shortcut]]
    (-> db
        clear-set-status
        (assoc :keywording-set-picker {:target-shortcut target-shortcut}))))

(rf/reg-event-db
  :open-keywording-set-picker-manage
  (fn [db _]
    (-> db
        clear-set-status
        (assoc :keywording-set-picker {:target-shortcut nil}))))

(rf/reg-event-db
  :close-keywording-set-picker
  (fn [db _]
    (assoc db :keywording-set-picker nil)))

(rf/reg-event-fx
  :assign-keywording-set-slot
  (fn [{:keys [db]} [_ name shortcut]]
    (if (str/blank? (str name))
      {:db (assoc db :keywording-sets-error "Set name must not be blank.")}
      {:db         (clear-set-status db)
       :http-xhrio (http-request db :put "/keywording-sets/slot"
                                 {:name name :shortcut shortcut}
                                 [:keywording-set-slot-assigned name shortcut]
                                 [:keywording-set-slot-assign-failed name shortcut])})))

(rf/reg-event-fx
  :keywording-set-slot-assigned
  (fn [{:keys [db]} [_ name shortcut _response]]
    (let [sets (->> (:keywording-sets db)
                    (map (fn [set]
                           (cond
                             (= name (:name set))
                             (assoc set :shortcut shortcut)

                             (and shortcut (= shortcut (:shortcut set)))
                             (assoc set :shortcut nil)

                             :else set)))
                    (sort-by :name)
                    vec)]
      {:db       (-> db
                     clear-set-status
                     (assoc :keywording-sets sets)
                     (assoc :keywording-sets-message
                            (str "Assigned \"" name "\" to slot \"" shortcut "\"."))
                     (assoc :keywording-set-picker nil))
       :dispatch [:set-keys-for :left]})))

(rf/reg-event-db
  :keywording-set-slot-assign-failed
  (fn [db [_ name shortcut failure]]
    (-> db
        (assoc :keywording-sets-error
               (str "Could not assign keywording-set \"" name "\" to slot \""
                    shortcut "\"" (status-suffix failure) "."))
        (assoc :keywording-sets-message ""))))

(rf/reg-event-fx
  :clear-keywording-set-slot
  (fn [{:keys [db]} [_ shortcut]]
    (if-let [set-entry (some #(when (= shortcut (:shortcut %)) %) (:keywording-sets db))]
      (let [name (:name set-entry)]
        {:db         (clear-set-status db)
         :http-xhrio (http-request db :put "/keywording-sets/slot"
                                   {:name name}
                                   [:keywording-set-slot-cleared name shortcut]
                                   [:keywording-set-slot-clear-failed name shortcut])})
      {:db db})))

(rf/reg-event-fx
  :keywording-set-slot-cleared
  (fn [{:keys [db]} [_ name shortcut _response]]
    (let [sets (->> (:keywording-sets db)
                    (map (fn [set]
                           (if (= name (:name set))
                             (assoc set :shortcut nil)
                             set)))
                    (sort-by :name)
                    vec)]
      {:db       (-> db
                     clear-set-status
                     (assoc :keywording-sets sets)
                     (assoc :keywording-sets-message
                            (str "Cleared slot \"" shortcut "\"; \"" name
                                 "\" remains stored but unassigned.")))
       :dispatch [:set-keys-for :left]})))

(rf/reg-event-db
  :keywording-set-slot-clear-failed
  (fn [db [_ name shortcut failure]]
    (-> db
        (assoc :keywording-sets-error
               (str "Could not clear slot \"" shortcut "\" for keywording-set \""
                    name "\"" (status-suffix failure) "."))
        (assoc :keywording-sets-message ""))))
