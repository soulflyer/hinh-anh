(ns anh-front.events.api-events.keyword-edit-api-events
  "The events used to edit the keyword tree."
  (:require [ajax.core      :as ajax]
            [cemerick.url   :as url]
            [clojure.string :as str]
            [re-frame.core  :as rf]))

(rf/reg-event-fx
  :keyword-tree-changed
  (fn [{:keys [db]} [_ response]]
    {:db (-> db
             (assoc :loading? false)
             (assoc :error response))
     :dispatch-n [[:load-keyword-list]
                  [:load-keyword-tree]
                  [:refresh-project-keyword-status]]}))

(rf/reg-event-fx
  :keyword-edit-complete
  (fn [{:keys [db]} [_ response]]
    {:db (-> db
             (assoc :loading? false)
             (assoc :error response))
     :dispatch [:refresh-project-keyword-status]}))

(rf/reg-event-fx
  :set-sample
  (fn [{:keys [db]} [_ _]]
    (let [api-root (rf/subscribe [:api-root])
          kw       (last @(rf/subscribe [:keyword-focus]))
          pic-path (rf/subscribe [:focused-pic-path])]
      (println (str "%%%%%%%%%% set " @pic-path " as best for " kw))
      {:http-xhrio
       {:method          :put
        :cross-origin    true
        :uri             (str @api-root "/keywords/" (url/url-encode kw) "/sample")
        :params          {:sample @pic-path}
        :format          (ajax/json-request-format)
        :response-format (ajax/json-response-format {:keywords? true})
        :on-success      [:simple-response]
        :on-failure      [:load-fail "set-sample"]}
       :db (-> db
               (assoc :loading? true)
               (assoc :error (str "Setting " @pic-path " as best for " kw)))
       :dispatch [:close-popovers]})))

(rf/reg-event-fx
  :delete-focused-keyword
  (fn [{:keys [db]} [_ _]]
    (let [api-root (rf/subscribe [:api-root])
          kw       (rf/subscribe [:keyword-focus])]
      (println (str "%%%%%%%%%%  delete " kw))
      {:http-xhrio
       {:method          :delete
        :cross-origin    true
        :uri             (str @api-root "/keywords/" (url/url-encode (last @kw)))
        :format          (ajax/json-request-format)
        :response-format (ajax/json-response-format {:keywords? true})
        :on-success      [:keyword-tree-changed]
        :on-failure      [:load-fail "delete-focused-keyword"]}
       :db (-> db
               (assoc :loading? true)
               (assoc :error (str "Deleting keyword " (last @kw))))
       :dispatch [:close-popovers]})))

(rf/reg-event-fx
  :add-to-focused-keyword
  (fn [{:keys [db]} [_ kw]]
    (let [kw (str/trim (or kw ""))]
      (if (str/blank? kw)
        {:dispatch [:close-popovers]}
        (let [api-root (rf/subscribe [:api-root])
              focus    (rf/subscribe [:keyword-focus])
              parent   (or (last @focus) "Root")]
          (println (str "%%%%%%%%%% add " kw " to " parent))
          {:http-xhrio
           {:method          :post
            :cross-origin    true
            :uri             (str @api-root "/keywords")
            :params          {:keyword kw :parent parent}
            :format          (ajax/json-request-format)
            :response-format (ajax/json-response-format {:keywords? true})
            :on-success      [:keyword-tree-changed]
            :on-failure      [:load-fail "{add-to-focused-keyword}"]}
           :db (-> db
                   (assoc :loading? true)
                   (assoc :error (str "Added " kw " to " parent)))
           :dispatch [:close-popovers]})))))

(rf/reg-event-fx
  :move-focused-keyword
  (fn [{:keys [db]} [_ new-parent]]
    (let [api-root (rf/subscribe [:api-root])
          focus    (rf/subscribe [:keyword-focus])
          kw       (last @focus)]
      (println (str "%%%%%%%%%% move " kw " to " new-parent))
      {:http-xhrio
       {:method          :patch
        :cross-origin    true
        :uri             (str @api-root "/keywords/" (url/url-encode kw))
        :params          {:parent new-parent}
        :format          (ajax/json-request-format)
        :response-format (ajax/json-response-format {:keywords? true})
        :on-success      [:keyword-tree-changed]
        :on-failure      [:load-fail "move-focused-keyword"]}
       :db (-> db
               (assoc :loading? true)
               (assoc :error (str "Moved " kw " to " new-parent)))
       :dispatch [:close-popovers]})))

(rf/reg-event-fx
  :rename-focused-keyword
  (fn [{:keys [db]} [_ new-name]]
    (let [new-name (str/trim (or new-name ""))]
      (if (str/blank? new-name)
        {:dispatch [:close-popovers]}
        (let [api-root (rf/subscribe [:api-root])
              focus    (rf/subscribe [:keyword-focus])
              kw       (last @focus)]
          (println (str "%%%%%%%%%% rename " kw " to " new-name))
          {:http-xhrio
           {:method          :patch
            :cross-origin    true
            :uri             (str @api-root "/keywords/" (url/url-encode kw))
            :params          {:name new-name}
            :format          (ajax/json-request-format)
            :response-format (ajax/json-response-format {:keywords? true})
            :on-success      [:keyword-edit-complete]
            :on-failure      [:load-fail "rename-focused-keyword"]}
           :db (-> db
                   (assoc :loading? true)
                   (assoc :error (str "Renamed " kw " to " new-name)))
           :dispatch [:close-popovers]})))))

(rf/reg-event-fx
  :merge-focused-keyword
  (fn [{:keys [db]} [_ merge-with]]
    (let [api-root (rf/subscribe [:api-root])
          focus    (rf/subscribe [:keyword-focus])
          kw       (last @focus)]
      (println (str "%%%%%%%%%% merge " kw " with " merge-with))
      {:http-xhrio
       {:method          :post
        :cross-origin    true
        :uri             (str @api-root "/keywords/" (url/url-encode kw) "/merge")
        :params          {:keep merge-with}
        :format          (ajax/json-request-format)
        :response-format (ajax/json-response-format {:keywords? true})
        :on-success      [:keyword-edit-complete (str kw "-" merge-with)]
        :on-failure      [:load-fail "merge-focused-keyword"]}
       :db (-> db
               (assoc :loading? true)
               (assoc :error (str "Merged " kw " with " merge-with)))
       :dispatch [:close-popovers]})))

(rf/reg-event-fx
  :add-missing-keywords
  (fn [{:keys [db]} _]
    (let [api-root (rf/subscribe [:api-root])]
      (println "%%%%%%%%%% add-missing keywords")
      {:http-xhrio
       {:method          :post
        :cross-origin    true
        :uri             (str @api-root "/keywords/missing")
        :format          (ajax/json-request-format)
        :response-format (ajax/json-response-format {:keywords? true})
        :on-success      [:keyword-edit-complete]
        :on-failure      [:load-fail "add-missing-keywords"]}
       :dispatch [:close-popovers]})))

(rf/reg-event-fx
  :delete-unused-keywords
  (fn [{:keys [db]} _]
    (let [api-root (rf/subscribe [:api-root])]
      (println "%%%%%%%%%% delete unused keywords")
      {:http-xhrio
       {:method          :delete
        :cross-origin    true
        :uri             (str @api-root "/keywords/unused")
        :format          (ajax/json-request-format)
        :response-format (ajax/json-response-format {:keywords? true})
        :on-success      [:keyword-edit-complete]
        :on-failure      [:load-fail "delete-unused-keywords"]}
       :dispatch [:close-popovers]})))
