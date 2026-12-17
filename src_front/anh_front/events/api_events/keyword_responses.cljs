(ns anh-front.events.api-events.keyword-responses
  "Response handlers for the keyword tree, keyword list and keyword path."
  (:require [anh-front.keyword-tree :as keyword-tree]
            [cognitect.transit     :as transit]
            [re-frame.core         :as rf]))

(rf/reg-event-db
  :keywords-response
  (fn [db [_ response]]
    (let [reader (transit/reader :json)
          resp   (transit/read reader response)]
      (-> db
          (assoc :keyword-loading? false)
          (assoc :error "Keywords loaded")
          (assoc :keyword-tree (keyword-tree/tree-data resp))))))

(rf/reg-event-db
  :keyword-list-response
  (fn [db [_ response]]
    (let [reader (transit/reader :json)
          resp   (transit/read reader response)]
      (-> db
          (assoc :keyword-list resp)
          (assoc :loading? false)
          (assoc :error "Loaded keyword list for autocomplete.")))))

(rf/reg-event-fx
  :open-keyword-response
  (fn [{:keys [db]} [_ response]]
    (let [reader (transit/reader :json)
          resp   (transit/read reader response)]
      {:db (-> db
               (assoc :loading? false)
               (assoc :error "Opened keyword ")
               (assoc-in [:keyword-tree :focus] resp))
       :dispatch-n [[:keyword-pics (last resp)]
                    [:expand-path [:keyword-tree resp]]]})))
