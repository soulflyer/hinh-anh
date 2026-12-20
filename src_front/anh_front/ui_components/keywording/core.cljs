(ns anh-front.ui-components.keywording.core
  (:require
    [anh-front.ui-components.keywording.components :as components]
    [re-com.core   :as rc]
    [re-frame.core :as rf]))

(defn panel
  []
  (let [loaded-set @(rf/subscribe [:loaded-keyword-set])]
    [rc/v-box
     :size "1 1 auto"
     :style {:padding-left "5px"
             :height       "100%"
             :overflow     "hidden"}
     :children
     [[rc/label
       :label (if (seq loaded-set)
                (str "Loaded keywording-set: " loaded-set)
                "No keywording-set loaded")
       :style {:font-weight (if (seq loaded-set) "bold" "normal")}]
      [:div {:class "keywording-scroll"
             :style {:flex        "1 1 auto"
                     :display     "flex"
                     :flex-direction "column"
                     :overflow-y  "auto"
                     :overflow-x  "hidden"
                     :min-height  "0px"
                     :padding-right "4px"}}
       [:div {:style {:flex "0 0 auto"}}
        [components/keyword-slots]
        [components/current-keywords-row]]
       [:div {:style {:flex "1 1 auto" :min-height "8px"}}]
       [:div {:style {:flex "0 0 auto"}}
        [:div {:style {:font-size "0.75em"
                       :color     "#bbb"
                       :margin    "6px 0px 2px 0px"
                       :border-top "1px solid #666"
                       :padding-top "4px"}}
         "Keywording-set slots"]
        [components/keywording-set-slots]
        [components/keywording-set-status]]]
      [components/footer-buttons]]]))
