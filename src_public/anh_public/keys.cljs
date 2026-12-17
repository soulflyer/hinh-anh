(ns anh-public.keys
  "Reduced keyboard rules for the read-only public gallery."
  (:require [anh-front.keys.key-codes :refer [key-codes]]
            [re-frame.core :as rf]
            [re-pressed.core :as rp]))

(def always-listen-keys
  [{:keyCode (key-codes "esc")}
   {:keyCode (key-codes "return")}])

(def prevent-keys
  [])

(def common-keys
  [[[:picture-filter-stars 5]
    [{:keyCode (key-codes "5")
      :ctrlKey true}]]
   [[:picture-filter-stars 4]
    [{:keyCode (key-codes "4")
      :ctrlKey true}]]
   [[:picture-filter-stars 3]
    [{:keyCode (key-codes "3")
      :ctrlKey true}]]
   [[:picture-filter-stars 2]
    [{:keyCode (key-codes "2")
      :ctrlKey true}]]
   [[:picture-filter-stars 1]
    [{:keyCode (key-codes "1")
      :ctrlKey true}]]
   [[:picture-filter-stars 0]
    [{:keyCode (key-codes "0")
      :ctrlKey true}]]
   [[:next-panel]
    [{:keyCode (key-codes "/")}]]
   [[:set-display 0]
    [{:keyCode (key-codes "esc")}]]])

(def project-keys
  [[[:next-project-open]
    [{:keyCode (key-codes "down")
      :ctrlKey false}]]
   [[:prev-project-open]
    [{:keyCode (key-codes "up")
      :ctrlKey false}]]
   [[:up-or-close :project-tree]
    [{:keyCode (key-codes "left")}]]
   [[:expand-selected :project-tree]
    [{:keyCode (key-codes "right")
      :ctrlKey false}]]])

(def keyword-keys
  [[[:next-keyword-open]
    [{:keyCode (key-codes "down")
      :ctrlKey false}]]
   [[:prev-keyword-open]
    [{:keyCode (key-codes "up")
      :ctrlKey false}]]
   [[:up-or-close :keyword-tree]
    [{:keyCode (key-codes "left")}]]
   [[:expand-selected :keyword-tree]
    [{:keyCode (key-codes "right")}]]
   [[:toggle-keyword-pic-display]
    [{:keyCode (key-codes "b")}]]])

(def picture-keys
  [[[:next-picture]
    [{:keyCode (key-codes "right")
      :ctrlKey false}]]
   [[:prev-picture]
    [{:keyCode (key-codes "left")
      :ctrlKey false}]]
   [[:down-picture]
    [{:keyCode (key-codes "down")
      :ctrlKey false}]]
   [[:up-picture]
    [{:keyCode (key-codes "up")
      :ctrlKey false}]]
   [[:rotate-display]
    [{:keyCode (key-codes "return")}]]])

(def project-key-set
  {:event-keys           (into common-keys project-keys)
   :prevent-default-keys prevent-keys
   :always-listen-keys   always-listen-keys})

(def keywords-key-set
  {:event-keys           (into common-keys keyword-keys)
   :prevent-default-keys prevent-keys
   :always-listen-keys   always-listen-keys})

(def picture-key-set
  {:event-keys           (into common-keys picture-keys)
   :prevent-default-keys prevent-keys
   :always-listen-keys   always-listen-keys})

(defn key-rules
  [panel]
  (case panel
    :keywords keywords-key-set
    :pictures picture-key-set
    project-key-set))

(rf/reg-event-fx
  :set-keys
  (fn [_ [_ panel]]
    {:dispatch [::rp/set-keydown-rules (key-rules panel)]}))

(rf/reg-event-fx
  :set-keys-for
  (fn [{:keys [db]} [_ panel]]
    (let [target (case panel
                   :left     (let [left (:left-panel-display db)]
                               (if (#{:projects :keywords} left)
                                 left
                                 :projects))
                   :pictures :pictures
                   panel)]
      {:dispatch [:set-keys target]})))
