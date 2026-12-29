(ns anh-front.ui-components.projects
  (:require
    [anh-front.tree.tree                      :as tree]
    [anh-front.ui-components.popover.popovers :as popover]
    [anh-front.ui-components.styles           :as styles]
    [re-com.core                              :as rc]
    [re-frame.core                            :as rf]))

(defn- keyword-status-controls
  [status-enabled?]
  [rc/h-box
   :align :center
   :style {:margin-left "6px"}
   :children
   [[rc/checkbox
     :model status-enabled?
     :on-change #(rf/dispatch [:toggle-project-keyword-status %])]
    [rc/label
     :label "Keyword status"]
    (when @status-enabled?
      [rc/md-icon-button
       :style (styles/icon-button)
       :size :smaller
       :md-icon-name "zmdi-refresh"
       :tooltip "Refresh keyword status"
       :tooltip-position :above-center
       :on-click #(rf/dispatch [:refresh-project-keyword-status])])]])

(defn panel
  []
  (let [tree-name       :project-tree
        tree            (rf/subscribe [tree-name])
        status-enabled? (rf/subscribe [:show-project-keyword-status])
        status-loading? (rf/subscribe [:project-keyword-status-loading?])
        statuses        (rf/subscribe [:project-keyword-status])
        dive-centre     (rf/subscribe [:dive-centre])
        status-map      (when (and @status-enabled? (not @status-loading?))
                          @statuses)]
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
            (tree/node @tree tree-name [(:name year)] :fetch-pictures status-map)))]]
      [rc/line
       :style {:margin-left "6px"}]
      [rc/h-box
       :justify :center
       :align :center
       :children
       [(popover/json-export @dive-centre)
        (keyword-status-controls status-enabled?)]]]]))

(defn selected-project
  []
  (let [sp (rf/subscribe [:selected-project])]
    [:p (str "selected: " @sp)]))
