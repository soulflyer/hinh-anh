(ns anh-front.keys.keywording
  (:require [anh-front.keys.key-codes :refer [key-codes]]
            [re-frame.core            :as rf]))

(defn- shortcut-modifiers
  []
  {:ctrlKey false
   :metaKey false
   :altKey  false})

(defn generate-keywording-shortcut-keys
  []
  (let [rows @(rf/subscribe [:keyword-slot-rows])]
    (->> rows
         (filter (fn [{:keys [keyword shortcut]}]
                   (and keyword
                        (seq shortcut)
                        (some? (key-codes shortcut)))))
         (mapcat (fn [{:keys [keyword shortcut]}]
                   [[[:add-keyword-to-photos keyword]
                     [(assoc (shortcut-modifiers)
                             :keyCode (key-codes shortcut)
                             :shiftKey false)]]
                    [[:delete-keyword-from-photos keyword]
                     [(assoc (shortcut-modifiers)
                             :keyCode (key-codes shortcut)
                             :shiftKey true)]]]))
         (vec))))

(defn generate-keywording-set-shortcut-keys
  []
  (let [rows @(rf/subscribe [:keywording-set-slot-rows])]
    (vec (for [{:keys [name shortcut]} rows
               :when (and name shortcut (some? (key-codes shortcut)))]
           [[:set-keyword-set-by-name name]
            [(assoc (shortcut-modifiers)
                    :keyCode (key-codes shortcut))]]))))

(comment
  @(rf/subscribe [:keyword-slot-rows])
  @(rf/subscribe [:keywording-set-slot-rows])
  (generate-keywording-shortcut-keys)
  (generate-keywording-set-shortcut-keys))
