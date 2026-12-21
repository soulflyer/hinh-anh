(ns anh-front.ui-components.popover.wrapper
  (:require
    [anh-front.keys.shortcuts :as shortcuts]
    [anh-front.ui-components.popover.core :as pc]
    [re-com.core :as rc]
    [re-frame.core :as rf]
    [reagent.core :as reagent]))

(defn- focus-first-input!
  "Focus the input inside node. `node` may be the input itself or a
  container holding one (re-com's typeahead only accepts :attr on its outer
  container)."
  [node]
  (when node
    (let [input (if (= "INPUT" (.-tagName node))
                  node
                  (.querySelector node "input"))]
      (when input
        (.focus input)))))

(defn- focus-on-mount
  "Render child and focus its input as soon as the popover content mounts."
  [child]
  (reagent/create-class
    {:component-did-mount
     (fn [this]
       (focus-first-input! (reagent/dom-node this)))
     :reagent-render
     (fn [child] child)}))

(defn popover-button-wrapper
  [showing-atom icon title description on-click]
  [rc/popover-anchor-wrapper
   :showing? showing-atom
   :position :above-center
   :anchor (pc/anchor-icon icon #(swap! showing-atom not)
                           (shortcuts/popover-tooltip showing-atom title))
   :popover (pc/popover
              title
              [rc/v-box
               :children
               [[:p description]
                [rc/button
                 :attr {:id "popover-"}
                 :label "ok"
                 :on-click on-click]]])])

(defn popover-textbox-wrapper
  [showing-atom icon title description suggestions on-click]
  (let [background (rf/subscribe [:details-textbox-background])
        input-style {:padding "0px 5px 0px 5px"
                     :height "1.2em"}]
    [rc/popover-anchor-wrapper
     :showing? showing-atom
     :position :above-center
     :anchor (pc/anchor-icon icon #(swap! showing-atom not)
                           (shortcuts/popover-tooltip showing-atom title))
     :popover (pc/popover
                title
                [focus-on-mount
                 [rc/v-box
                  :children [[rc/label
                              :label description]
                             (if suggestions
                               [rc/typeahead
                                :data-source suggestions
                                :change-on-blur? true
                                :style input-style
                                :model nil
                                :rigid? false
                                :attr {:id "popover-"}
                                :on-change on-click]
                               [rc/input-text
                                :change-on-blur? true
                                :style input-style
                                :attr {:id "popover-"}
                                :on-change on-click])]]])]))
