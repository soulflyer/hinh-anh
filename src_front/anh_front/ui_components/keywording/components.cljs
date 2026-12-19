(ns anh-front.ui-components.keywording.components
  (:require
    [anh-front.ui-components.popover.popovers :as popover]
    [clojure.string :as str]
    [re-com.core   :as rc]
    [re-frame.core :as rf]))

(defn delete-button
  [on-click kw]
  [rc/md-icon-button
   :md-icon-name "zmdi-minus"
   :size :smaller
   :on-click #(rf/dispatch [on-click kw])])

(defn kw-button
  [kw on-click on-right-click]
  (let [header-background (rf/subscribe [:details-header-background])
        background        (rf/subscribe [:details-background])]
    [rc/v-box
     ;; TODO find out how to style the box around a button. It's generated
     ;; automatically and only seems to allow the button to expand to full
     ;; width when it's contained in an otherwise spurious v-box
     :size "1 1 auto"
     :children
     [[rc/button
       :label kw
       :style {:padding    "0px 1px 0px 3px"
               :width      "100%"
               :overflow   "hidden"
               :border     (str "solid 1px " @header-background)
               :background @background}
       :attr {:on-context-menu #(rf/dispatch [on-right-click kw])
              :tabIndex "-1"}
       :on-click #(rf/dispatch [on-click kw])]]]))

(defn add-input
  [add-function source placeholder]
  (let [header-background (rf/subscribe [:details-header-background])
        textbox-background (rf/subscribe [:details-textbox-background])]
    [rc/box
     :child
     [rc/typeahead
      :data-source source
      :width "100%"
      :height "1.5em"
      :change-on-blur? true
      :model nil
      :placeholder placeholder
      :rigid? false
      :on-change #(rf/dispatch [add-function %])
      :style {:background    @textbox-background
              :border-radius "4px 4px 4px 4px"
              :border        (str "solid 1px " @header-background)
              :padding       "1px 3px 1px 3px"}]]))

(defn shortcut
  [sk]
  (let [shortcut-highlight (rf/subscribe [:shortcut-highlight])]
    [rc/box
     :child sk
     :style {:padding "1px 4px 0px 0px"
             :width   "0.75em"
             :color   @shortcut-highlight}]))

(defn button-set
  [button-map add remove on-click on-right-click show-edit suggestions name]
  (let [shortcut-highlight (rf/subscribe [:shortcut-highlight])]
    (println (str "button set name: " name))
    [rc/scroller
     :h-scroll :off
     :size "none"
     :child
     [rc/v-box
      :children
      [(let [buttons (sort (keys button-map))]
         (for [btn buttons]
           ;; TODO buttons are sorted here to keep buttons in order. Can't rely on them
           ;; staying sorted in button-map even though it works for less than 9 buttons
           ;; need to change implementation so button-map is a vector of maps instead.
           ^{:key (str "button-" name "-" btn)}
           [rc/h-box
            :children
            [[shortcut (str (get button-map btn))]
             [kw-button btn on-click on-right-click]
             (when show-edit
               [delete-button remove btn])]]))
       (if show-edit
         [add-input add suggestions (str "Add " name)])]]]))

;;; ---------------------------------------------------------------------------
;;; Keywording-set slot bank

(defn set-name-button
  [name on-click loaded?]
  (let [header-background (rf/subscribe [:details-header-background])
        background        (rf/subscribe [:details-background])]
    [rc/v-box
     :size "1 1 auto"
     :children
     [[rc/button
       :label name
       :style {:padding     "0px 1px 0px 3px"
               :width       "100%"
               :overflow    "hidden"
               :text-align  "left"
               :border      (str "solid 1px " @header-background)
               :background  (if loaded? @header-background @background)
               :font-weight (if loaded? "bold" "normal")}
       :attr {:tabIndex "-1"}
       :on-click on-click]]]))

(defn slot-row
  [slot name show-edit? loaded?]
  [rc/h-box
   :align :center
   :children
   [[shortcut slot]
    [set-name-button name #(rf/dispatch [:set-keyword-set-by-name name]) loaded?]
    [rc/md-icon-button
     :md-icon-name "zmdi-swap"
     :size :smaller
     :tooltip (str "Replace set in slot " slot)
     :tooltip-position :right-center
     :on-click #(rf/dispatch [:open-keywording-set-picker slot])]
    (when show-edit?
      [rc/md-icon-button
       :md-icon-name "zmdi-edit"
       :size :smaller
       :tooltip "Rename keywording-set"
       :tooltip-position :right-center
       :on-click #(rf/dispatch [:start-keywording-set-rename name])])
    (when show-edit?
      [rc/md-icon-button
       :md-icon-name "zmdi-minus"
       :size :smaller
       :tooltip "Delete keywording-set"
       :tooltip-position :right-center
       :on-click #(rf/dispatch [:request-delete-keywording-set name])])]])

(defn assign-slot-row
  [slot]
  (let [header-background (rf/subscribe [:details-header-background])
        background        (rf/subscribe [:details-background])]
    [rc/h-box
     :align :center
     :children
     [[shortcut slot]
      [rc/v-box
       :size "1 1 auto"
       :children
       [[rc/button
         :label "Assign a set…"
         :style {:padding    "0px 1px 0px 3px"
                 :width      "100%"
                 :text-align "left"
                 :border     (str "solid 1px " @header-background)
                 :background @background
                 :font-style "italic"}
         :attr {:tabIndex "-1"}
         :on-click #(rf/dispatch [:open-keywording-set-picker slot])]]]]]))

(defn keywording-set-slots
  []
  (let [buttons       @(rf/subscribe [:keywording-set-buttons])
        next-shortcut @(rf/subscribe [:next-free-shortcut])
        show-edit?    @(rf/subscribe [:show-edit-keyword-sets])
        loaded        @(rf/subscribe [:loaded-keyword-set])
        rows          (vec (for [{:keys [name shortcut]} buttons]
                             ^{:key (str "kw-slot-" shortcut)}
                             [slot-row shortcut name show-edit? (= name loaded)]))]
    [rc/scroller
     :h-scroll :off
     :size "none"
     :child
     [rc/v-box
      :children
      (cond-> rows
        next-shortcut
        (conj ^{:key "assign-slot"} [assign-slot-row next-shortcut]))]]))

(defn keywording-set-status
  []
  (let [status  @(rf/subscribe [:keywording-sets-status])
        error   @(rf/subscribe [:keywording-sets-error])
        pending @(rf/subscribe [:keyword-set-save-pending])]
    (cond
      (not (str/blank? error))
      [:p {:style {:color "#ffdddd" :font-size "0.75em" :margin "2px 0px"}}
       error]

      (= :loading status)
      [:p {:style {:font-size "0.75em" :margin "2px 0px"}}
       "Loading keywording-sets…"]

      pending
      [:p {:style {:font-size "0.75em" :margin "2px 0px"}}
       "Saving…"]

      :else nil)))

(defn footer-buttons
  []
  [rc/h-box
   :style {:padding "2px 0px 2px 0px"}
   :justify :between
   :children
   [[rc/h-box
     :children
     [[rc/md-icon-button
       :md-icon-name "zmdi-view-list"
       :size :smaller
       :tooltip "Manage keywording-sets"
       :tooltip-position :above-center
       :on-click #(rf/dispatch [:open-keywording-set-picker-manage])]
      [rc/md-icon-button
       :md-icon-name "zmdi-edit"
       :size :smaller
       :on-click #(rf/dispatch [:toggle-delete-keywording])]
      [rc/md-icon-button
       :md-icon-name "zmdi-scissors"
       :size :smaller
       :on-click #(rf/dispatch [:clear-keywords])]
      [popover/save-keyword-set]]]
    ;; [rc/md-icon-button
    ;;  :md-icon-name "zmdi-info"
    ;;  :size :smaller
    ;;  :on-click #(rf/dispatch [:toggle-footer])]
    ]])
