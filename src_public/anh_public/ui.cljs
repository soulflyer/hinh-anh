(ns anh-public.ui
  "Read-only public layout. The project and keyword trees are intentionally
  small copies without any edit popovers or export controls."
  (:require [anh-front.tree.tree                  :as tree]
            [anh-front.ui-components.footer       :as footer]
            [anh-front.ui-components.pictures     :as pictures]
            [anh-front.ui-components.styles       :as styles]
            [re-com.core                          :as rc]
            [re-frame.core                        :as rf]))

(defn- toolbar-panel
  []
  (let [left-panel (rf/subscribe [:left-panel-display])
        loading    (rf/subscribe [:loading?])]
    [rc/h-box
     :align :center
     :gap "8px"
     :style {:padding    "6px 10px"
             :background "#1b1b1b"
             :color      "#f0f0f0"}
     :children
     [[:button {:on-click #(rf/dispatch [:set-left-panel :projects])
                :style    {:background    (if (= :projects @left-panel)
                                            "#2953d0"
                                            "#333333")
                           :color         "#f0f0f0"
                           :border        "1px solid #555555"
                           :border-radius "3px"
                           :padding       "4px 10px"
                           :cursor        "pointer"}}
       "Projects"]
      [:button {:on-click #(rf/dispatch [:set-left-panel :keywords])
                :style    {:background    (if (= :keywords @left-panel)
                                            "#2953d0"
                                            "#333333")
                           :color         "#f0f0f0"
                           :border        "1px solid #555555"
                           :border-radius "3px"
                           :padding       "4px 10px"
                           :cursor        "pointer"}}
       "Keywords"]
      (when @loading
        [:span {:style {:color "#cccccc" :font-size "0.85em"}}
         "Loading..."])]]))

(defn- projects-panel
  []
  (let [tree-name :project-tree
        tree      (rf/subscribe [tree-name])]
    [rc/v-box
     :justify :between
     :height "100%"
     :children
     [[rc/scroller
       :v-scroll :auto
       :h-scroll :off
       :child
       [rc/box
        :child
        (tree/root
          (for [year (:children @tree)]
            (tree/node @tree tree-name [(:name year)] :fetch-pictures)))]]]]))

(defn- keywords-panel
  []
  (let [tree-name :keyword-tree
        tree      (rf/subscribe [tree-name])]
    [rc/v-box
     :justify :between
     :height "100%"
     :children
     [[rc/scroller
       :v-scroll :auto
       :h-scroll :off
       :child
       [rc/box
        :child
        (tree/root
          (for [kw (get-in @tree [:children])]
            (tree/node @tree tree-name [(:name kw)] :keyword-open)))]]]]))

(defn- stop-button-click
  [handler]
  (fn [event]
    (when-not (= "BUTTON" (.-tagName (.-target event)))
      (handler event))))

(defn panel
  []
  (let [focus        (rf/subscribe [:panel-focus])
        left-panel   (rf/subscribe [:left-panel-display])
        screen-split (rf/subscribe [:screen-split])
        hide-footer  (rf/subscribe [:hide-footer])
        pictures-panel
        [rc/v-box
         :attr {:id "panel-2"
                :on-click (stop-button-click
                            #(rf/dispatch [:set-panel-focus :pictures]))}
         :size "auto"
         :children [[pictures/panel]]]]
    [rc/v-box
     :height "100vh"
     :children
     [[toolbar-panel]
      [rc/h-split
       :style (styles/main)
       :size "auto"
       :panel-1
       [rc/v-box
        :attr {:id "panel-1"
               :on-click #(rf/dispatch [:set-panel-focus :left])}
        :width "100%"
        :style {:padding-left "0px"}
        :class (if (= :left @focus)
                 "focused-panel"
                 "unfocused-panel")
        :children [(case @left-panel
                     :keywords [keywords-panel]
                     [projects-panel])]]
       :panel-2 pictures-panel
       :initial-split (str (or @screen-split 22) "%")]
      (when-not @hide-footer
        [rc/box
         :child [footer/panel]])]]))
