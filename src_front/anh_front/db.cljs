(ns anh-front.db)

(def default-db
  "Safe shared defaults. Private settings live in anh-front.private-db so they
  are never pulled into the public bundle."
  {:name                    "Projects"
   :read-only?              false
   :picture-list            {:pictures [{}] :focus "" :selected []}
   :error                   "All is well."
   :local-images            {}
   :failed-images           #{}
   :api-status              :ok
   :api-error-message       ""
   :api-log-path            ""
   :api-retry-failed        false
   :panel-focus             :left
   :panel-focus-list        [:left :pictures]
   :left-panel-list         [:projects :details :keywording :keywords :preferences]
   :left-panel-display      :projects
   :details-textfields      []
   :details-focused-textbox ""
   ;; picture-display-index refers to picture-display-list.
   ;; First entry must be :grid or odd things will happen.
   ;; TODO change this to use the same technique as panel-focus.
   :picture-display-index   0
   :picture-display-list    [:grid :single]
   ;; :keyword-set             []

   :keyword-pic-display-all false
   :keyword-pic-display-sub false

   ;; Keywording-sets are stored in the database and loaded through the API.
   :keywording-sets         []
   :keywording-sets-status  :loading
   :keywording-sets-error   ""
   :keywording-sets-message ""
   :loaded-keyword-set      nil
   :keywording-set-picker   nil
   :keywording-set-renaming nil
   :keywording-set-confirm  nil
   :keyword-set-save-pending nil
   :keywording-edit-mode?   false

   ;; re-com popover won't accept these so they are now defined in atoms.cljs
   ;; :keyword-add-button-show   false
   ;; :keyword-move-button-show  false
   ;; :keyword-merge-button-show false
   :picture-filter-stars   0

   :project-keyword-status            {}
   :project-keyword-status-loading?   false
   :project-keyword-status-request-id 0

   :preferences
   {:api-root              ""
    :image-source          :local
    :remote-photos-root    "https://soulflyer.co.uk/photos"
    :remote-grid-size      :small
    :show-empty-exif       false
    :show-project-keyword-status false
    :last-project          []
    :screen-split          15
    :help-split            90
    :hide-help             true
    :fullsize-directory    ""
    :medium-directory      ""
    :large-directory       ""
    :view-fullsize         false
    ;; This vector specifies the writeable fields in the details panel
    :iptc-fields           [[:Object-Name "Title" 1]
                            [:Caption-Abstract "Caption" 3]]
    :picture-columns       5
    :picture-sort-field    "_id"
    :picture-grid-gap      "14px"
    :picture-border-width  "1px"
    :hide-footer           false
    :keyword-slots         []
    :keyword-set           []
    :keyword-sets          []
    :favorite-keywords     ""
    :keyword-shortcuts     ""
    :keyword-set-shortcuts ""
    :dive-centre           ""
    :colours
    {:picture-text-colour        "#9e9e9e"
     :pictures-background        "#262626"
     :picture-background         "#121212"
     :picture-border             "black"
     :picture-border-focused     "lightblue"
     :picture-border-unfocused   "#666666"
     :picture-selected-colour    "#1c4563"
     :footer-colour              "#808080"
     :footer-background          "#f1f1f1"
     :project-background         "red"
     :details-background         "darkgray"
     :details-textbox-background "#cccccc"
     :details-header-background  "gray"
     :shortcut-highlight         "#2953d0"
     :button-background          "gray"}}})
