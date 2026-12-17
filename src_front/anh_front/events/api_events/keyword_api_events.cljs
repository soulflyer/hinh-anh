(ns anh-front.events.api-events.keyword-api-events
  "The events used to load the tree of keywords"
  (:require [ajax.core :as ajax]
            [anh-front.events.api-events.keyword-responses]
            [re-frame.core :as rf]))

(rf/reg-event-fx
  :load-keyword-tree
  (fn [{:keys [db]} _]
    (let [api-root (rf/subscribe [:api-root])]
      {:http-xhrio {:method          :get
                    :cross-origin    true
                    :uri             (str @api-root "/keywords/map/")
                    :format          (ajax/json-request-format)
                    :response-format (ajax/json-response-format {:keywords? true})
                    :on-success      [:keywords-response]
                    :on-failure      [:load-fail "keywords"]}
       :db         (-> db
                       (assoc :keyword-loading? true)
                       (assoc :error "Loading keywords..."))})))

(rf/reg-event-fx
  :load-keyword-list
  (fn [{:keys [db]} [_ response]]
    ;; TODO don't think response is necessary here.
    (let [api-root (rf/subscribe [:api-root])]
      {:http-xhrio
       {:method          :get
        :cross-origin    true
        :uri             (str @api-root "/keywords/all/")
        :format          (ajax/json-request-format)
        :response-format (ajax/json-response-format {:keywords? true})
        :on-success      [:keyword-list-response]
        :on-failure      [:load-fail "load-keyword-list"]}
       :db (-> db
               (assoc :loading? true)
               (assoc :error "Loading keyword list for autocomplete."))})))

(rf/reg-event-fx
  :open-keyword
  (fn [{:keys [db]} [_ kw]]
    (let [api-root (rf/subscribe [:api-root])]
      {:http-xhrio
       {:method          :get
        :cross-origin    true
        :uri             (str @api-root "/keywords/" kw "/path")
        :format          (ajax/json-request-format)
        :response-format (ajax/json-response-format {:keywords? true})
        :on-success      [:open-keyword-response]
        :on-failure      [:load-fail "open-keyword"]}
       :db (-> db
               (assoc :loading? true)
               (assoc :error (str "Opened keyword " kw)))
       :dispatch [:close-popovers]})))
