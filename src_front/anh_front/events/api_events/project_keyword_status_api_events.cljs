(ns anh-front.events.api-events.project-keyword-status-api-events
  "Opt-in per-project keyword coverage status."
  (:require [ajax.core              :as ajax]
            [anh-front.project-tree :as project-tree]
            [cognitect.transit      :as transit]
            [re-frame.core          :as rf]))

(defn- read-json-response
  [response]
  (cond
    (string? response) (try
                         (transit/read (transit/reader :json) response)
                         (catch :default _ nil))
    :else response))

(defn- field
  [m k]
  (cond
    (map? m)   (or (get m k) (get m (name k)))
    (some? m)  (aget m (name k))
    :else      nil))

(defn- parse-count
  [value]
  (cond
    (number? value) value
    (string? value) (let [n (js/parseInt value 10)]
                      (if (js/isNaN n) 0 n))
    :else 0))

(defn- normalize-project
  [row]
  (let [year    (some-> (field row :year) str)
        month   (some-> (field row :month) str)
        project (some-> (field row :project) str)]
    (when (and (seq year) (seq month) (seq project))
      (let [total     (parse-count (field row :total))
            keyworded (parse-count (field row :keyworded))]
        [[year month project]
         {:total     total
          :keyworded keyworded
          :status    (project-tree/keyword-status total keyworded)}]))))

(defn- status-map
  [response]
  (let [projects (or (field response :projects) [])]
    (into {} (keep normalize-project) projects)))

(rf/reg-event-fx
  :toggle-project-keyword-status
  (fn [{:keys [db]} [_ enabled?]]
    (let [currently? (boolean (get-in db [:preferences :show-project-keyword-status]))
          enabled?   (if (some? enabled?) (boolean enabled?) (not currently?))]
      (if enabled?
        {:db         (assoc-in db [:preferences :show-project-keyword-status] true)
         :dispatch-n [[:store-preferences]
                      [:refresh-project-keyword-status]]}
        {:db       (-> db
                       (assoc-in [:preferences :show-project-keyword-status] false)
                       (assoc :project-keyword-status {})
                       (assoc :project-keyword-status-loading? false)
                       (assoc :project-keyword-status-request-id
                              (inc (or (:project-keyword-status-request-id db) 0))))
         :dispatch [:store-preferences]}))))

(rf/reg-event-fx
  :refresh-project-keyword-status
  (fn [{:keys [db]} _]
    (if (get-in db [:preferences :show-project-keyword-status])
      (let [request-id (inc (or (:project-keyword-status-request-id db) 0))
            api-root   (get-in db [:preferences :api-root])]
        {:db (-> db
                 (assoc :project-keyword-status-loading? true)
                 (assoc :project-keyword-status-request-id request-id))
         :http-xhrio
         {:method          :get
          :uri             (str api-root "/project/keyword-status")
          :cross-origin    true
          :format          (ajax/json-request-format)
          :response-format (ajax/json-response-format {:keywords? true})
          :on-success      [:project-keyword-status-response request-id]
          :on-failure      [:project-keyword-status-failure request-id]}})
      {})))

(rf/reg-event-db
  :project-keyword-status-response
  (fn [db [_ request-id response]]
    (if (= request-id (:project-keyword-status-request-id db))
      (-> db
          (assoc :project-keyword-status (status-map (read-json-response response)))
          (assoc :project-keyword-status-loading? false))
      db)))

(rf/reg-event-db
  :project-keyword-status-failure
  (fn [db [_ request-id failure]]
    (if (= request-id (:project-keyword-status-request-id db))
      (let [status (when (map? failure) (:status failure))]
        (-> db
            (assoc :project-keyword-status {})
            (assoc :project-keyword-status-loading? false)
            (assoc :error (str "Project keyword status request failed"
                               (when status (str " (HTTP " status ")"))))))
      db)))
