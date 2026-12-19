(ns anh-front.keys.keywording
  (:require [anh-front.keys.key-codes :refer [key-codes]]
            [re-frame.core            :as rf]))

(defn generate-keywording-shortcut-keys
  []
  (let [keyword-shortcuts @(rf/subscribe [:keyword-map])
        keyword-set       @(rf/subscribe [:keyword-set])]
    (reduce into (for [kw keyword-set]
                   [[[:add-keyword-to-photos kw]
                     [{:keyCode (key-codes (get keyword-shortcuts kw))
                       :shiftKey false}]]
                    [[:delete-keyword-from-photos kw]
                     [{:keyCode (key-codes (get keyword-shortcuts kw))
                       :shiftKey true}]]]))))

(defn generate-keywording-set-shortcut-keys
  []
  (let [buttons @(rf/subscribe [:keywording-set-buttons])]
    (vec (for [{:keys [name shortcut]} buttons]
           [[:set-keyword-set-by-name name]
            [{:keyCode (key-codes shortcut)}]]))))

(comment
  @(rf/subscribe [:keyword-map])
  @(rf/subscribe [:keywording-set-buttons])
  (generate-keywording-shortcut-keys)
  (generate-keywording-set-shortcut-keys)
  )
