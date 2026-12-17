(ns anh-front.events.api-events.project-responses
  "Response handlers for the project tree."
  (:require [anh-front.project-tree :as project-tree]
            [cognitect.transit     :as transit]
            [re-frame.core         :as rf]))

(rf/reg-event-db
  :projects-response
  (fn [db [_ response]]
    (let [reader    (transit/reader :json)
          resp      (transit/read reader response)
          tree-data (project-tree/tree-data resp)]
      (-> db
          (assoc :loading? false)
          ;; TODO this should only load the :children section of :project-tree
          (assoc :project-tree tree-data)))))
