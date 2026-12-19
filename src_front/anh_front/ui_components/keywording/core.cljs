(ns anh-front.ui-components.keywording.core
  (:require
    [anh-front.suggestions :as suggestions]
    [anh-front.ui-components.keywording.components :as components]
    [re-com.core   :as rc]
    [re-frame.core :as rf]))

(defn panel
  []
  (let [keyword-map        @(rf/subscribe [:keyword-map])
        loaded-set         @(rf/subscribe [:loaded-keyword-set])
        show-edit-keywords @(rf/subscribe [:show-edit-keywords])]
    [rc/v-box
     :size "100"
     :style {:padding-left "5px"}
     :justify :between
     :children
     [[rc/v-box
       :children
       [[rc/label
         :label (if (seq loaded-set)
                  (str "Loaded keywording-set: " loaded-set)
                  "No keywording-set loaded")]
        [components/button-set
         keyword-map
         :add-to-keyword-set
         :remove-from-keyword-set
         :add-keyword-to-photos
         :delete-keyword-from-photos
         show-edit-keywords
         suggestions/keywords
         "keyword"]]]
      [rc/v-box
       :style {:margin-bottom "5px"}
       :children
       [[rc/h-box
         :children
         [[components/shortcut "u"]
          [components/kw-button "Current Keywords"
           :fill-keyword-set nil]]]
        [components/keywording-set-slots]
        [components/keywording-set-status]
        [rc/line :style {:margin "6px 0px 0px 6px"}]
        [components/footer-buttons]]]]]))
