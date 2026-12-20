(ns anh-front.events.show-events
  (:require [re-frame.core :as rf]))

(rf/reg-event-db
  :hide-help
  (fn [db _]
    (assoc-in db [:preferences :hide-help] true)))

(rf/reg-event-fx
  :toggle-help
  (fn [{:keys [db]} _]
    (let [hh (rf/subscribe [:hide-help])]
      {:db (assoc-in db [:preferences :hide-help] (not @hh))})))

(rf/reg-event-db
  :hide-footer
  (fn [db _]
    (assoc-in db [:preferences :hide-footer] true)))

(rf/reg-event-fx
  :toggle-footer
  (fn [{:keys [db]} _]
    (let [hf (rf/subscribe [:hide-footer])]
      {:db (assoc-in db [:preferences :hide-footer] (not @hf))})))

(rf/reg-event-db
  :toggle-keywording-edit-mode
  (fn [db _]
    (update db :keywording-edit-mode? not)))

(rf/reg-event-fx
  :exit-keywording-edit-mode
  (fn [{:keys [db]} _]
    {:db       (assoc db :keywording-edit-mode? false)
     :dispatch [:close-popovers]}))

(rf/reg-event-db
  :picture-filter-stars
  (fn [db [_ stars]]
    (println "****** " stars)
    (assoc db :picture-filter-stars stars)))
