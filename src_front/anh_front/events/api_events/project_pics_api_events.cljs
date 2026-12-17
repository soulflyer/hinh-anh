(ns anh-front.events.api-events.project-pics-api-events
  "Events used to load the pictures for a project."
  (:require [ajax.core          :as ajax]
            [anh-front.events.api-events.project-pics-responses]
            [re-frame.core      :as rf]))

(rf/reg-event-fx
  :load-pictures-for-project
  (fn [{db :db} [_ path]]
    (let [api-root     (rf/subscribe [:api-root])
          project-path (reduce str (interpose "/" path))]
      {:http-xhrio {:method          :get
                    :cross-origin    true
                    :uri             (str @api-root "/photos/" project-path)
                    :format          (ajax/json-request-format)
                    :response-format (ajax/json-response-format {:keywords? true})
                    :on-success      [:pictures-response]
                    :on-failure      [:load-fail (str "Project " project-path)]}
       :db         (-> db
                       (assoc :loading? true)
                       (assoc :error "Loading pictures...")
                       (assoc-in [:preferences :last-project] path))})))
