(ns anh-front.events.api-events.open-api-events
  "Events used to open pictures in an external viewer"
  (:require [ajax.core                :as ajax]
            [clojure.string           :as str]
            [day8.re-frame.http-fx    :as dont-delete-me-or-http-xhrio-will-go-away]
            [re-frame.core            :as rf]))

(rf/reg-event-fx
  :open-project
  (fn [{:keys [db]} [_ path]]
    (let [api-root             (rf/subscribe [:api-root])
          [year month project] (str/split path #"/")]
      {:http-xhrio {:method          :post
                    :cross-origin    true
                    :uri             (str @api-root "/open/project")
                    :params          {:year    year
                                      :month   month
                                      :project project}
                    :format          (ajax/json-request-format)
                    :response-format (ajax/json-response-format {:keywords? true})
                    :on-success      [:set-error-message (str "Opened " path)]
                    :on-failure      [:load-fail (str "Open " path)]}})))

(rf/reg-event-fx
  :open-pictures
  (fn [{:keys [db]} _]
    (let [api-root      (rf/subscribe [:api-root])
          selected-pics (rf/subscribe [:selected-pics])]
      {:http-xhrio {:method          :post
                    :cross-origin    true
                    :uri             (str @api-root "/open")
                    :params          {:size  "medium"
                                      :files (vec @selected-pics)}
                    :format          (ajax/json-request-format)
                    :response-format (ajax/json-response-format {:keywords? true})
                    :on-success      [:set-error-message "Opened selected pics"]
                    :on-failure      [:load-fail "Open pictures"]}})))
