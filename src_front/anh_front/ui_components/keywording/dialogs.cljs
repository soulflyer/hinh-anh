(ns anh-front.ui-components.keywording.dialogs
  "Searchable keywording-set picker and confirmation/rename dialogs."
  (:require
    [clojure.string :as str]
    [re-com.core   :as rc]
    [re-frame.core :as rf]
    [reagent.core  :as reagent]))

(defn- modal-button
  [label on-click primary?]
  [:button
   {:type "button"
    :class (str "btn " (if primary? "btn-primary" "btn-default"))
    :style {:margin-left "6px"}
    :on-click on-click}
   label])

;;; ---------------------------------------------------------------------------
;;; Confirm overwrite / delete

(defn confirm-modal
  []
  (let [confirm @(rf/subscribe [:keywording-set-confirm])]
    (when confirm
      (let [{:keys [action name shortcut]} confirm
            overwrite-slot? (= action :overwrite-in-slot)
            overwrite?      (or overwrite-slot? (= action :overwrite))
            title           (cond
                              overwrite-slot?
                              (str "Overwrite keywording-set in slot \"" shortcut "\"")

                              overwrite?
                              "Overwrite keywording-set"

                              :else
                              "Delete keywording-set")
            message         (cond
                              overwrite-slot?
                              (str "Replace the stored keywords of \"" name
                                   "\" with the current keywords and assign it to slot \""
                                   shortcut "\"? Any set currently in that slot will "
                                   "become unassigned.")

                              overwrite?
                              (str "Replace the stored keywords of \"" name
                                   "\" with the current keywords?")

                              :else
                              (str "Delete keywording-set \"" name
                                   "\"? Its shortcut slot will be freed."))
            confirm-label   (cond
                              overwrite-slot? "Overwrite & assign"
                              overwrite?      "Overwrite"
                              :else           "Delete")]
        [rc/modal-panel
         :backdrop-on-click #(rf/dispatch [:cancel-keywording-set-confirm])
         :child
         [rc/v-box
          :style {:width "440px" :max-width "90vw"}
          :children
          [[rc/label
            :label title
            :style {:font-weight "bold" :font-size "1.1em" :margin-bottom "8px"}]
           [:p {:style {:margin-bottom "0px"}} message]
           [rc/h-box
            :justify :end
            :style {:margin-top "16px"}
            :children
            [[modal-button "Cancel"
              #(rf/dispatch [:cancel-keywording-set-confirm]) false]
             [modal-button confirm-label
              #(rf/dispatch [:confirm-keywording-set-action]) true]]]]]]))))

;;; ---------------------------------------------------------------------------
;;; Rename

(defn- rename-modal-inner
  [renaming]
  (let [value (reagent/atom (:from renaming))]
    (fn [renaming]
      (let [from  (:from renaming)
            error (:error renaming)
            submit #(rf/dispatch [:rename-keyword-set from @value])]
        [rc/modal-panel
         :backdrop-on-click #(rf/dispatch [:cancel-keywording-set-rename])
         :child
         [rc/v-box
          :style {:width "420px" :max-width "90vw"}
          :children
          [[rc/label
            :label (str "Rename keywording-set \"" from "\"")
            :style {:font-weight "bold" :font-size "1.1em" :margin-bottom "8px"}]
           [:input
            {:type "text"
             :value @value
             :auto-focus true
             :on-change #(reset! value (-> % .-target .-value))
             :on-key-down #(let [code (.-keyCode %)]
                             (cond
                               (= 13 code) (do
                                             (.preventDefault %)
                                             (.stopPropagation %)
                                             (submit))
                               (= 27 code) (do
                                             (.preventDefault %)
                                             (.stopPropagation %)
                                             (rf/dispatch [:cancel-keywording-set-rename]))))
             :style {:width "100%"
                     :padding "6px 8px"
                     :border "1px solid #ccc"
                     :border-radius "4px"}}]
           (when-not (str/blank? error)
             [:p {:style {:color "#c62828" :margin "8px 0px 0px 0px"}} error])
           [rc/h-box
            :justify :end
            :style {:margin-top "16px"}
            :children
            [[modal-button "Cancel"
              #(rf/dispatch [:cancel-keywording-set-rename]) false]
             [modal-button "Rename" submit true]]]]]]))))

(defn rename-modal
  []
  (let [renaming @(rf/subscribe [:keywording-set-renaming])]
    (when renaming
      ^{:key (str "rename-" (:from renaming))}
      [rename-modal-inner renaming])))

;;; ---------------------------------------------------------------------------
;;; Searchable picker / manager

(defn- picker-row
  [{:keys [name shortcut keywords]} target-shortcut loaded?]
  (let [assign?       (some? target-shortcut)
        keyword-count (count (remove nil? keywords))
        action        (if assign?
                        #(rf/dispatch [:assign-keywording-set-slot name target-shortcut])
                        #(do
                           (rf/dispatch [:set-keyword-set-by-name name])
                           (rf/dispatch [:close-keywording-set-picker])))]
    [rc/h-box
     :align :center
     :style {:padding "6px 4px"
             :border-bottom "1px solid #eee"}
     :children
     [[rc/v-box
       :size "1 1 auto"
       :children
       [[:span
         {:style {:cursor "pointer"
                  :font-weight (if loaded? "bold" "normal")}
          :on-click action}
         name]
        [:span
         {:style {:font-size "0.78em" :color "#666"}}
         (str (if shortcut (str "slot " shortcut) "not in a slot")
              " · " keyword-count " keyword"
              (when (not= 1 keyword-count) "s")
              (when loaded? " · loaded"))]]]
      [rc/button
       :label (if assign? "Assign" "Load")
       :style {:padding "2px 8px"}
       :on-click action]
      [rc/md-icon-button
       :md-icon-name "zmdi-edit"
       :size :smaller
       :tooltip "Rename keywording-set"
       :tooltip-position :left-center
       :on-click #(rf/dispatch [:start-keywording-set-rename name])]
      [rc/md-icon-button
       :md-icon-name "zmdi-delete"
       :size :smaller
       :tooltip "Delete stored keywording-set"
       :tooltip-position :left-center
       :on-click #(rf/dispatch [:request-delete-keywording-set name])]]]))

(defn- picker-modal-inner
  [picker]
  (let [search       (reagent/atom "")
        create-open? (reagent/atom false)
        new-name     (reagent/atom "")]
    (fn [picker]
      (let [target        (:target-shortcut picker)
            sets          @(rf/subscribe [:keywording-sets])
            loaded        @(rf/subscribe [:loaded-keyword-set])
            status        @(rf/subscribe [:keywording-sets-status])
            error         @(rf/subscribe [:keywording-sets-error])
            message       @(rf/subscribe [:keywording-sets-message])
            query         (str/lower-case (str/trim @search))
            filtered      (->> sets
                               (filter (fn [{:keys [name keywords]}]
                                         (or (str/blank? query)
                                             (str/includes? (str/lower-case (str name)) query)
                                             (some (fn [kw]
                                                     (and kw
                                                          (str/includes?
                                                            (str/lower-case (str kw))
                                                            query)))
                                                   keywords))))
                               (sort-by :name))
            loading?      (= :loading status)
            assign?       (some? target)
            create-submit (fn []
                            (rf/dispatch [:create-keywording-set-in-slot @new-name target]))]
        [rc/modal-panel
         :backdrop-on-click #(rf/dispatch [:close-keywording-set-picker])
         :child
         [rc/v-box
          :style {:width "580px" :max-width "90vw"}
          :children
          [[rc/h-box
            :justify :between
            :align :center
            :children
            [[rc/label
              :label (if assign?
                       (str "Choose a keywording-set for slot \"" target "\"")
                       "Manage keywording-sets")
              :style {:font-weight "bold" :font-size "1.1em"}]
             [rc/md-icon-button
              :md-icon-name "zmdi-close"
              :size :smaller
              :tooltip "Close"
              :tooltip-position :left-center
              :on-click #(rf/dispatch [:close-keywording-set-picker])]]]
           [:input
            {:type "text"
             :value @search
             :placeholder "Search by name or keyword"
             :on-change #(reset! search (-> % .-target .-value))
             :style {:width "100%"
                     :padding "6px 8px"
                     :margin "10px 0px"
                     :border "1px solid #ccc"
                     :border-radius "4px"}}]
           (when-not (str/blank? error)
             [:p {:style {:color "#c62828" :margin "0px 0px 8px 0px"}} error])
           (when-not (str/blank? message)
             [:p {:style {:color "#1b5e20" :margin "0px 0px 8px 0px"}} message])
           [:div
            {:style {:max-height "42vh"
                     :overflow-y "auto"
                     :border "1px solid #eee"
                     :border-radius "4px"
                     :padding "0px 4px"}}
            (cond
              (and loading? (empty? sets))
              [:p {:style {:padding "8px" :color "#666"}}
               "Loading keywording-sets…"]

              (empty? sets)
              [:p {:style {:padding "8px" :color "#666"}}
               "No keywording-sets stored yet."]

              (empty? filtered)
              [:p {:style {:padding "8px" :color "#666"}}
               "No matching keywording-sets."]

              :else
              (for [{:keys [name] :as set-entry} filtered]
                ^{:key (str "picker-set-" name)}
                [picker-row set-entry target (= name loaded)]))]
           (when assign?
             [rc/v-box
              :style {:margin-top "10px"
                      :padding "8px"
                      :border "1px solid #ddd"
                      :border-radius "4px"
                      :background "#fafafa"}
              :children
              [(if @create-open?
                 [rc/v-box
                  :children
                  [[:label
                    {:style {:font-size "0.85em" :margin-bottom "4px" :display "block"}}
                    (str "Save current keywords as a new set in slot \"" target "\":")]
                   [:input
                    {:type "text"
                     :value @new-name
                     :placeholder "New keywording-set name"
                     :auto-focus true
                     :on-change #(reset! new-name (-> % .-target .-value))
                     :on-key-down #(let [code (.-keyCode %)]
                                     (cond
                                       (= 13 code) (do
                                                     (.preventDefault %)
                                                     (.stopPropagation %)
                                                     (create-submit))
                                       (= 27 code) (do
                                                     (.preventDefault %)
                                                     (.stopPropagation %)
                                                     (reset! create-open? false))))
                     :style {:width "100%"
                             :padding "5px 8px"
                             :border "1px solid #ccc"
                             :border-radius "4px"}}]
                   [rc/h-box
                    :justify :end
                    :style {:margin-top "6px"}
                    :children
                    [[modal-button "Cancel"
                      #(do (reset! create-open? false)
                           (reset! new-name "")) false]
                     [modal-button "Create & assign" create-submit true]]]]]
                 [modal-button
                  (str "Save current keywords as a new set in slot \"" target "\"…")
                  #(reset! create-open? true)
                  false])]])
           [rc/h-box
            :justify :between
            :align :center
            :style {:margin-top "14px"}
            :children
            [(if assign?
               [modal-button "Manage all sets"
                #(rf/dispatch [:open-keywording-set-picker-manage]) false]
               [:span])
             [modal-button "Close"
              #(rf/dispatch [:close-keywording-set-picker]) false]]]]]]))))

(defn picker-modal
  []
  (let [picker @(rf/subscribe [:keywording-set-picker])]
    (when picker
      ^{:key (str "picker-" (:target-shortcut picker))}
      [picker-modal-inner picker])))

;;; ---------------------------------------------------------------------------
;;; Host

(defn modal-host
  []
  (let [confirm  @(rf/subscribe [:keywording-set-confirm])
        renaming @(rf/subscribe [:keywording-set-renaming])
        picker   @(rf/subscribe [:keywording-set-picker])]
    (cond
      confirm  [confirm-modal]
      renaming [rename-modal]
      picker   [picker-modal]
      :else    nil)))
