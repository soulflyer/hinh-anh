(ns anh-front.ui-components.keywording.components
  (:require
    [anh-front.ui-components.popover.popovers :as popover]
    [clojure.string :as str]
    [re-com.core   :as rc]
    [re-frame.core :as rf]
    [reagent.core  :as reagent]))

(defn shortcut-label
  [shortcut]
  (let [shortcut-highlight @(rf/subscribe [:shortcut-highlight])]
    [:span {:style {:display    "inline-block"
                    :flex       "0 0 auto"
                    :width      "0.9em"
                    :padding    "1px 4px 0px 0px"
                    :color      shortcut-highlight
                    :font-weight "bold"}}
     (or shortcut "")]))

(defn shortcut
  [sk]
  [shortcut-label sk])

;;; ---------------------------------------------------------------------------
;;; Keyword slot bank

(defn keyword-button
  [kw]
  (let [header-background @(rf/subscribe [:details-header-background])
        background        @(rf/subscribe [:details-background])]
    [:button
     {:type "button"
      :style {:display      "block"
              :flex         "1 1 auto"
              :min-width    "0px"
              :height       "1.5em"
              :line-height  "1.35em"
              :padding      "0px 1px 0px 3px"
              :text-align   "left"
              :overflow     "hidden"
              :white-space  "nowrap"
              :text-overflow "ellipsis"
              :border       (str "solid 1px " header-background)
              :background   background
              :cursor       "pointer"}
      :on-click #(rf/dispatch [:add-keyword-to-photos kw])
      :on-context-menu (fn [e]
                         (.preventDefault e)
                         (rf/dispatch [:delete-keyword-from-photos kw]))}
     kw]))

(defn empty-keyword-row
  []
  (let [header-background @(rf/subscribe [:details-header-background])]
    [:div {:title "Empty keyword slot"
           :style {:flex          "1 1 auto"
                   :min-width     "0px"
                   :height        "1.5em"
                   :line-height   "1.35em"
                   :padding       "0px 3px"
                   :display       "flex"
                   :align-items   "center"
                   :border        (str "solid 1px " header-background)
                   :color         "#888"
                   :font-style    "italic"
                   :font-size     "0.88em"}}
     "Empty"]))

(defn- keyword-slot-input
  [index keyword]
  (let [focused? (reagent/atom false)
        draft    (reagent/atom (or keyword ""))]
    (fn [index keyword]
      (let [kw           (or keyword "")
            current      (if @focused? @draft kw)
            header-bg    @(rf/subscribe [:details-header-background])
            textbox-bg   @(rf/subscribe [:details-textbox-background])
            all-keywords @(rf/subscribe [:keyword-list])
            query        (str/lower-case (str/trim current))
            suggestions  (->> all-keywords
                              (filter #(and (string? %)
                                            (not (str/blank? %))
                                            (or (str/blank? query)
                                                (str/includes? (str/lower-case %) query))))
                              distinct
                              (take 20)
                              vec)
            commit       (fn []
                           (when @focused?
                             (reset! focused? false)
                             (let [new-value (str/trim @draft)]
                               (when (not= new-value kw)
                                 (rf/dispatch [:set-keyword-slot index @draft])))))
            cancel       (fn []
                           (reset! focused? false)
                           (reset! draft kw))
            list-id      (str "keyword-slot-suggestions-" index)]
        [:span {:style {:flex "1 1 auto" :min-width "0px" :display "inline-flex"}}
         [:input
          {:type "text"
           :value current
           :list list-id
           :placeholder (if keyword "" "Empty")
           :on-focus (fn [_]
                       (reset! draft kw)
                       (reset! focused? true))
           :on-change (fn [e]
                        (reset! focused? true)
                        (reset! draft (.-value (.-target e))))
           :on-blur (fn [_] (commit))
           :on-key-down (fn [e]
                          (let [code (.-keyCode e)]
                            (cond
                              (= code 13) (do
                                            (.preventDefault e)
                                            (.stopPropagation e)
                                            (commit))
                              (= code 27) (do
                                            (.preventDefault e)
                                            (.stopPropagation e)
                                            (cancel)))))
           :style {:width         "100%"
                   :height        "1.5em"
                   :padding       "0px 3px"
                   :background    textbox-bg
                   :border        (str "solid 1px " header-bg)
                   :border-radius "3px"
                   :font-size     "0.95em"}}]
         [:datalist {:id list-id}
          (for [suggestion suggestions]
            ^{:key suggestion}
            [:option {:value suggestion}])]]))))

(defn keyword-slot-row
  [index shortcut keyword edit-mode?]
  (let [occupied? (some? keyword)]
    [:div {:style {:display     "flex"
                   :align-items "center"
                   :min-height  "1.55em"
                   :height      "1.55em"
                   :margin-bottom "1px"}}
     [shortcut-label shortcut]
     (if edit-mode?
       [:div {:style {:display "flex" :align-items "center" :flex "1 1 auto" :min-width "0px"}}
        [keyword-slot-input index keyword]
        (if occupied?
          [rc/md-icon-button
           :md-icon-name "zmdi-minus"
           :size :smaller
           :style {:width "22px" :height "22px"}
           :tooltip (str "Clear keyword slot "
                         (if shortcut (str "\"" shortcut "\"") (str "index " index)))
           :tooltip-position :right-center
           :on-click #(rf/dispatch [:clear-keyword-slot index])]
          [:span {:style {:display "inline-block" :width "22px" :height "22px"}}])]
       (if occupied?
         [keyword-button keyword]
         [empty-keyword-row]))]))

(defn keyword-slots
  []
  (let [rows   @(rf/subscribe [:keyword-slot-rows])
        edit?  @(rf/subscribe [:keywording-edit-mode?])]
    (if (seq rows)
      [:div {:class "keyword-slot-bank"
             :style {:margin-bottom "4px"}}
       (for [{:keys [index shortcut keyword]} rows]
         ^{:key (str "keyword-slot-" index)}
         [keyword-slot-row index shortcut keyword edit?])]
      [:p {:style {:color "#888" :font-style "italic"}}
       "No keyword slots configured."])))

(defn fill-button
  []
  (let [header-background @(rf/subscribe [:details-header-background])
        background        @(rf/subscribe [:details-background])]
    [:button
     {:type "button"
      :title "Fill keyword slots from the keywords of the selected photos"
      :style {:display    "block"
              :flex       "1 1 auto"
              :min-width  "0px"
              :height     "1.5em"
              :line-height "1.35em"
              :padding    "0px 1px 0px 3px"
              :text-align "left"
              :border     (str "solid 1px " header-background)
              :background background
              :cursor     "pointer"}
      :on-click #(rf/dispatch [:fill-keyword-set])}
     "Current Keywords"]))

(defn current-keywords-row
  []
  [:div {:style {:display "flex" :align-items "center" :height "1.6em" :margin "2px 0px"}}
   [shortcut-label "u"]
   [fill-button]])

;;; ---------------------------------------------------------------------------
;;; Keywording-set slot bank

(defn set-name-button
  [name loaded?]
  (let [header-background @(rf/subscribe [:details-header-background])
        background        @(rf/subscribe [:details-background])]
    [:button
     {:type "button"
      :style {:display      "block"
              :flex         "1 1 auto"
              :min-width    "0px"
              :height       "1.5em"
              :line-height  "1.35em"
              :padding      "0px 1px 0px 3px"
              :text-align   "left"
              :overflow     "hidden"
              :white-space  "nowrap"
              :text-overflow "ellipsis"
              :border       (str "solid 1px " header-background)
              :background   (if loaded? header-background background)
              :font-weight  (if loaded? "bold" "normal")
              :cursor       "pointer"}
      :on-click #(rf/dispatch [:set-keyword-set-by-name name])}
     name]))

(defn empty-set-button
  [shortcut]
  (let [header-background @(rf/subscribe [:details-header-background])
        background        @(rf/subscribe [:details-background])]
    [:button
     {:type "button"
      :title (str "Assign a keywording-set to slot \"" shortcut "\"")
      :style {:display      "block"
              :flex         "1 1 auto"
              :min-width    "0px"
              :height       "1.5em"
              :line-height  "1.35em"
              :padding      "0px 1px 0px 3px"
              :text-align   "left"
              :border       (str "solid 1px " header-background)
              :background   background
              :color        "#777"
              :font-style   "italic"
              :cursor       "pointer"}
      :on-click #(rf/dispatch [:open-keywording-set-picker shortcut])}
     "Assign a set…"]))

(defn set-slot-row
  [shortcut name loaded? edit-mode?]
  (let [occupied? (some? name)]
    [:div {:style {:display      "flex"
                   :align-items  "center"
                   :min-height   "1.55em"
                   :height       "1.55em"
                   :margin-bottom "1px"}}
     [shortcut-label shortcut]
     (if occupied?
       [set-name-button name loaded?]
       [empty-set-button shortcut])
     [rc/md-icon-button
      :md-icon-name "zmdi-swap"
      :size :smaller
      :style {:width "22px" :height "22px"}
      :tooltip (if occupied?
                 (str "Replace set in slot \"" shortcut "\"")
                 (str "Assign a set to slot \"" shortcut "\""))
      :tooltip-position :right-center
      :on-click #(rf/dispatch [:open-keywording-set-picker shortcut])]
     (when (and edit-mode? occupied?)
       [rc/md-icon-button
        :md-icon-name "zmdi-edit"
        :size :smaller
        :style {:width "22px" :height "22px"}
        :tooltip (str "Rename keywording-set \"" name "\"")
        :tooltip-position :right-center
        :on-click #(rf/dispatch [:start-keywording-set-rename name])])
     (when (and edit-mode? occupied?)
       [rc/md-icon-button
        :md-icon-name "zmdi-minus-circle"
        :size :smaller
        :style {:width "22px" :height "22px"}
        :tooltip (str "Clear slot \"" shortcut "\" (set \"" name "\" stays stored, unassigned)")
        :tooltip-position :right-center
        :on-click #(rf/dispatch [:clear-keywording-set-slot shortcut])])
     (when (and edit-mode? occupied?)
       [rc/md-icon-button
        :md-icon-name "zmdi-delete"
        :size :smaller
        :style {:width "22px" :height "22px"}
        :tooltip (str "Delete stored keywording-set \"" name "\"")
        :tooltip-position :right-center
        :on-click #(rf/dispatch [:request-delete-keywording-set name])])]))

(defn keywording-set-slots
  []
  (let [rows   @(rf/subscribe [:keywording-set-slot-rows])
        loaded @(rf/subscribe [:loaded-keyword-set])
        edit?  @(rf/subscribe [:keywording-edit-mode?])]
    (if (seq rows)
      [:div {:class "keywording-set-slot-bank"}
       (for [{:keys [shortcut name]} rows]
         ^{:key (str "set-slot-" shortcut)}
         [set-slot-row shortcut name (= name loaded) edit?])]
      [:p {:style {:color "#888" :font-style "italic"}}
       "No keywording-set slots configured."])))

;;; ---------------------------------------------------------------------------
;;; Status and footer

(defn keywording-set-status
  []
  (let [status  @(rf/subscribe [:keywording-sets-status])
        error   @(rf/subscribe [:keywording-sets-error])
        message @(rf/subscribe [:keywording-sets-message])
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

      (not (str/blank? message))
      [:p {:style {:color "#bfe6bf" :font-size "0.75em" :margin "2px 0px"}}
       message]

      :else nil)))

(defn footer-buttons
  []
  (let [edit-mode? @(rf/subscribe [:keywording-edit-mode?])]
    [rc/h-box
     :style {:padding   "2px 0px 2px 0px"
             :border-top "1px solid #666"}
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
         :emphasise? edit-mode?
         :style (if edit-mode?
                  {:background "#2d5f8b" :color "#ffffff" :border-radius "3px"}
                  {})
         :tooltip (if edit-mode?
                    "Exit keywording edit mode (Ctrl+E)"
                    "Edit keyword and keywording-set slots (Ctrl+E)")
         :tooltip-position :above-center
         :on-click #(rf/dispatch [:toggle-keywording-edit-mode])]
        [rc/md-icon-button
         :md-icon-name "zmdi-scissors"
         :size :smaller
         :tooltip "Clear all active keyword slots"
         :tooltip-position :above-center
         :on-click #(rf/dispatch [:clear-keywords])]
        [popover/save-keyword-set]]]]]))
