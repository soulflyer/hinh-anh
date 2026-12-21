(ns anh-front.subs.key-subs
  (:require
   [anh-front.keys.shortcuts :as shortcuts]
   [re-frame.core :as rf]))

(rf/reg-sub
  :keydown
  (fn [db]
    (:re-pressed.core/keydown db)))

(rf/reg-sub
  :current-keys
  (fn [_ _]
    (rf/subscribe [:keydown]))
  (fn [keydown _]
    (map shortcuts/shortcut-string (:event-keys keydown))))

(comment
  (shortcuts/shortcut-string [[:select-all][{:keyCode 65 :metaKey true}]])
  )
