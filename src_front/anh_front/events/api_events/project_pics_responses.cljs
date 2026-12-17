(ns anh-front.events.api-events.project-pics-responses
  "Response handler for the pictures in a project."
  (:require [anh-front.helpers  :as helpers]
            [cognitect.transit :as transit]
            [re-frame.core     :as rf]))

(rf/reg-event-fx
  :pictures-response
  (fn [{:keys [db]} [_ response]]
    (let [reader (transit/reader :json)
          resp   (transit/read reader response)]
      {:db (-> db
               (assoc    :loading? false)
               (assoc    :error "")
               (assoc-in [:picture-list :pictures] resp)
               (assoc    :displaying :projects)
               ;; TODO This should probably be a sub
               (assoc    :displayed-project (get-in db [:project-tree :focus])))
       :dispatch [:detect-local-images (keep helpers/image-path resp)]})))
