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

(defn- keyword-suggestions
  [all-keywords value]
  (let [query (str/lower-case (str/trim (or value "")))]
    (->> all-keywords
         (filter #(and (string? %)
                       (not (str/blank? %))
                       (or (str/blank? query)
                           (str/includes? (str/lower-case %) query))))
         distinct
         vec)))

(defn- scroll-option-into-view!
  [list-id pos]
  (when-let [node (.getElementById js/document (str list-id "-option-" pos))]
    (.scrollIntoView node #js {:block "nearest"})))

(defn- keyword-slot-input
  [index keyword slot-count]
  (let [focused?   (reagent/atom false)
        draft      (reagent/atom (or keyword ""))
        menu-open? (reagent/atom false)
        selected   (reagent/atom nil)]
    (fn [index keyword slot-count]
      (let [kw             (or keyword "")
            current        (if @focused? @draft kw)
            header-bg      @(rf/subscribe [:details-header-background])
            textbox-bg     @(rf/subscribe [:details-textbox-background])
            shortcut-color @(rf/subscribe [:shortcut-highlight])
            all-keywords   @(rf/subscribe [:keyword-list])
            suggestions    (keyword-suggestions all-keywords current)
            menu-visible?  (and @focused? @menu-open? (seq suggestions))
            selected-index (when (and menu-visible?
                                      (some? @selected)
                                      (< @selected (count suggestions)))
                             @selected)
            commit-value   (fn [value]
                             (when @focused?
                               (reset! focused? false)
                               (reset! menu-open? false)
                               (reset! selected nil)
                               (let [new-value (str/trim (or value @draft))]
                                 (when (not= new-value kw)
                                   (rf/dispatch [:set-keyword-slot index (or value @draft)])))))
            commit         (fn [] (commit-value @draft))
            accept         (fn [active-suggestions menu-open]
                             (if (and menu-open
                                      (some? @selected)
                                      (< @selected (count active-suggestions)))
                               (commit-value (nth active-suggestions @selected))
                               (commit)))
            cancel         (fn []
                             (reset! focused? false)
                             (reset! menu-open? false)
                             (reset! selected nil)
                             (reset! draft kw))
            move-slot      (fn [direction]
                             (let [target-index (+ index direction)]
                               (when (and (<= 0 target-index)
                                          (< target-index slot-count))
                                 (when-let [target (js/document.getElementById
                                                    (str "keyword-slot-input-" target-index))]
                                   (.focus target)))))
            list-id        (str "keyword-slot-suggestions-" index)
            select-item    (fn [suggestions direction]
                             (let [n          (count suggestions)
                                   current    (when (and (some? @selected)
                                                         (< @selected n))
                                                @selected)
                                   next-index (if (nil? current)
                                                (if (neg? direction) (dec n) 0)
                                                (mod (+ current direction) n))]
                               (reset! selected next-index)
                               (js/setTimeout
                                 #(scroll-option-into-view! list-id next-index)
                                 0)))]
        [:span {:class "keyword-slot-input-wrap"
                :style {:position "relative"
                        :flex     "1 1 auto"
                        :min-width "0px"
                        :display  "inline-flex"}}
         [:input
          {:type "text"
           :class "keyword-slot-input"
           :id (str "keyword-slot-input-" index)
           :value current
           :auto-complete "off"
           :placeholder (if keyword "" "Empty")
           :role "combobox"
           :aria-autocomplete "list"
           :aria-expanded (if menu-visible? "true" "false")
           :aria-controls list-id
           :aria-activedescendant (when selected-index
                                    (str list-id "-option-" selected-index))
           :on-focus (fn [_]
                       (reset! draft kw)
                       (reset! focused? true)
                       (reset! menu-open? false)
                       (reset! selected nil))
           :on-change (fn [e]
                        (reset! focused? true)
                        (reset! draft (.-value (.-target e)))
                        (reset! menu-open? true)
                        (reset! selected nil))
           :on-blur (fn [_]
                      (reset! menu-open? false)
                      (reset! selected nil)
                      (commit))
           :on-key-down (fn [e]
                          (let [code (.-keyCode e)
                                active-suggestions (keyword-suggestions all-keywords @draft)
                                menu-open (and @menu-open? (seq active-suggestions))]
                            (cond
                              (or (= code 38) (= code 40))
                              (do
                                (.preventDefault e)
                                (.stopPropagation e)
                                (if menu-open
                                  (select-item active-suggestions (if (= code 38) -1 1))
                                  (move-slot (if (= code 38) -1 1))))

                              (= code 13)
                              (do
                                (.preventDefault e)
                                (.stopPropagation e)
                                (accept active-suggestions menu-open))

                              (= code 27)
                              (do
                                (.preventDefault e)
                                (.stopPropagation e)
                                (cancel)
                                (rf/dispatch [:exit-keywording-edit-mode]))

                              (and (= code 69) (.-ctrlKey e))
                              (do
                                (.preventDefault e)
                                (.stopPropagation e)
                                (accept active-suggestions menu-open)
                                (rf/dispatch [:exit-keywording-edit-mode])))))
           :style {:width         "100%"
                   :height        "1.5em"
                   :padding       "0px 3px"
                   :background    textbox-bg
                   :border        (str "solid 1px " header-bg)
                   :border-radius "3px"
                   :font-size     "0.95em"}}]
         (when menu-visible?
           [:div {:class "keyword-slot-suggestions"
                  :id list-id
                  :role "listbox"
                  :style {:position   "absolute"
                          :top        "100%"
                          :left       "0"
                          :right      "0"
                          :z-index    "100"
                          :margin-top "1px"
                          :max-height "220px"
                          :overflow-y "auto"
                          :background textbox-bg
                          :border     (str "solid 1px " header-bg)
                          :border-radius "3px"
                          :box-shadow "0 2px 6px rgba(0, 0, 0, 0.45)"}}
            (doall
             (for [[pos suggestion] (map-indexed vector suggestions)]
               ^{:key suggestion}
               [:div {:class (str "keyword-slot-suggestion"
                                  (when (= pos selected-index) " selected"))
                      :id (str list-id "-option-" pos)
                      :role "option"
                      :aria-selected (if (= pos selected-index) "true" "false")
                      :title suggestion
                      :on-mouse-down (fn [e]
                                       (.preventDefault e)
                                       (commit-value suggestion))
                      :on-mouse-enter (fn [_] (reset! selected pos))
                      :style {:padding      "1px 4px"
                              :cursor       "pointer"
                              :white-space  "nowrap"
                              :overflow     "hidden"
                              :text-overflow "ellipsis"
                              :background   (when (= pos selected-index)
                                              shortcut-color)
                              :color        (when (= pos selected-index)
                                              "#ffffff")}}
                suggestion]))])]))))

(defn keyword-slot-row
  [index shortcut keyword edit-mode? slot-count]
  (let [occupied? (some? keyword)]
    [:div {:style {:display     "flex"
                   :align-items "center"
                   :min-height  "1.55em"
                   :height      "1.55em"
                   :margin-bottom "1px"}}
     [shortcut-label shortcut]
     (if edit-mode?
       [:div {:style {:display "flex" :align-items "center" :flex "1 1 auto" :min-width "0px"}}
        [keyword-slot-input index keyword slot-count]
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
         [keyword-slot-row index shortcut keyword edit? (count rows)])]
      [:p {:style {:color "#888" :font-style "italic"}}
       "No keyword slots configured."])))

(defn fill-button
  []
  (let [header-background @(rf/subscribe [:details-header-background])
        background        @(rf/subscribe [:details-background])]
    [:button
     {:type "button"
      :title "Fill keyword slots from the keywords of the selected photos (U)"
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
      [:p {:style {:font-size "0.75em" :margin "2px 0px"}}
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
