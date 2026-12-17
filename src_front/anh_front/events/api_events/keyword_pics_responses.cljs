(ns anh-front.events.api-events.keyword-pics-responses
  "Response handlers for pictures loaded by keyword."
  (:require [anh-front.helpers :as helpers]
            [cognitect.transit :as transit]
            [re-frame.core     :as rf]))

(rf/reg-event-fx
  :keyword-pics-response
  (fn [{:keys [db]} [_ response]]
    (let [reader (transit/reader :json)
          resp   (transit/read reader response)]
      {:db (-> db
               (assoc :loading? false)
               (assoc :error "")
               (assoc :displaying :keywords)
               (assoc :picture-list {:pictures (set resp)
                                     :focus    (helpers/image-path (first resp))
                                     :selected []}))
       :dispatch [:detect-local-images (keep helpers/image-path resp)]})))

(rf/reg-event-fx
  :keyword-pic-response
  (fn [{:keys [db]} [_ response]]
    (let [reader (transit/reader :json)
          resp   (transit/read reader response)]
      {:db (-> db
               (assoc :loading? false)
               (assoc :error "")
               (assoc :displaying :keywords)
               (assoc :picture-list {:pictures [resp]
                                     :focus (helpers/image-path resp)
                                     :selected []}))
       :dispatch [:detect-local-images [helpers/image-path resp]]})))
