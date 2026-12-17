(ns anh-front.events.events
  (:require [akiroz.re-frame.storage :as store]
            [anh-front.private-db :as db]
            [re-frame.core :as rf]))

(rf/reg-fx
  :set-html-focus
  (fn [element]
    (let [dom-element (.getElementById js/document element)]
      (when dom-element
        (.focus dom-element)))))

(rf/reg-event-fx
  :set-html-focus
  (fn [{:keys [db]} [_ panel]]
    {:set-html-focus panel}))

(store/reg-co-fx! :anh
                  {:fx   :store
                   :cofx :store})

(rf/reg-event-fx
  :store-preferences
  [(rf/inject-cofx :store)]
  (let [prefs (rf/subscribe [:preferences])]
    (fn [{:keys [store db]} _]
      {:store (assoc store :preferences @prefs)})))

(rf/reg-event-fx
  :load-preferences
  [(rf/inject-cofx :store)]
  (fn [{:keys [db store]} _]
    {:db (assoc db :preferences
                (merge (:preferences db/default-db)
                       (:preferences store)))}))

(rf/reg-event-db
  ::initialize-db
  (fn [_ _]
    (println "Initialize db")
    (if-let [stored (:preferences (store/<-store :anh))]
      ;; Merge rather than replace so preferences added since the user last
      ;; saved still get their defaults.
      (update db/default-db :preferences #(merge % stored))
      db/default-db)))

(rf/reg-event-db
  :set-error-message
  (fn [db [_ message]]
    (assoc db :error message)))

(rf/reg-event-db
  :api-startup-failed
  (fn [db [_ message log-path]]
    (assoc db :api-status :error
              :api-error-message message
              :api-log-path log-path)))

(rf/reg-event-db
  :api-retry-failed
  (fn [db _]
    (assoc db :api-retry-failed true)))

(rf/reg-event-db
  :say-hello
  (fn [db [_ who]]
    ;; (js/alert (str "hello " who))
    (println (str "hello " who))
    db))

(rf/reg-event-db
  :print-sub
  (fn [db [_ sub]]
    (let [sub-val (rf/subscribe [sub])]
      (println (str @sub-val)))
    db))
