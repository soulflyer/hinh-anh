(ns anh-front.keys.key-events
  (:require [anh-front.keys.keys :as ks]
            [re-frame.core :as rf]
            [re-pressed.core :as rp]))

(rf/reg-event-fx
  :set-keys
  (fn [{:keys [db]} [_ panel]]
    (let [key-rules ks/picture-keys]
      (println (str "running set-keys for " panel))
      {:dispatch [::rp/set-keydown-rules (ks/key-rules panel)]})))

(rf/reg-event-fx
  :set-keys-for
  (fn [{:keys [db]} [_ _panel]]
    (let [panel-focus        (:panel-focus db)
          left-panel-display (:left-panel-display db)
          keys               (if (= :pictures panel-focus)
                               (if (= :keywording left-panel-display)
                                 :pictures-keywording
                                 :pictures)
                               left-panel-display)]
      (println (str "set-keys-for: " panel-focus " / " left-panel-display))
      {:dispatch [:set-keys keys]})))
