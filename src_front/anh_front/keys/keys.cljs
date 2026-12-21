(ns anh-front.keys.keys
  (:require [anh-front.atoms           :as atoms]
            [anh-front.helpers         :as helpers]
            [anh-front.keys.key-codes  :refer [key-codes key-vals]]
            [anh-front.keys.keywording :refer [generate-keywording-shortcut-keys
                                               generate-keywording-set-shortcut-keys]]
            [re-frame.core :as rf]))

(def always-listen-keys
  [{:keyCode (key-codes "esc")}
   ;; {:keyCode (key-codes "space")}
   {:keyCode (key-codes "return")}
   {:keyCode (key-codes "f1")}])

(def prevent-keys
  [{:keyCode 65
    :ctrlKey true}
   {:keyCode (key-codes "p")
    :ctrlKey true}
   {:keyCode (key-codes "s")
    :ctrlKey true}
   {:keyCode (key-codes "f1")}])

(def common-keys
  [[[:inc-picture-columns]
    [{:keyCode (key-codes "right")
      :ctrlKey true}]]
   [[:dec-picture-columns]
    [{:keyCode (key-codes "left")
      :ctrlKey true}]]
   ;; [[:set-keys :projects]
   ;;  [{:keyCode (key-codes ",")}]]
   ;; [[:set-keys :pictures]
   ;;  [{:keyCode (key-codes ".")}]]
   [[:clear-all]
    [{:keyCode (key-codes "delete")}]]
   [[:select-all]
    [{:keyCode (key-codes "a")
      :ctrlKey true}]]
   [[:open-project-external]
    [{:keyCode (key-codes "p")
      :metaKey true}]]
   [[:go-to-focused-project]
    [{:keyCode (key-codes "p")
      :ctrlKey true}]]
   [[:open-pictures]
    [{:keyCode (key-codes "o")
      :metaKey true}]]
   [[:toggle-help]
    [{:keyCode (key-codes "f1")}]]
   [[:toggle-help]
    [{:keyCode (key-codes "/")
      :shiftKey true}]]
   [[:next-panel]
    [{:keyCode (key-codes "/")}]]
   [[:toggle-footer]
    [{:keyCode (key-codes "f")
      :metaKey true}]]
   [[:rotate-left-panel]
    [{:keyCode (key-codes "q")
      :ctrlKey false}]]
   [[:set-left-panel :projects]
    [{:keyCode (key-codes "w")}]]
   [[:set-left-panel :keywording]
    [{:keyCode (key-codes "e")
      :ctrlKey false
      :shiftKey false}]]
   [[:set-left-panel :keywords]
    [{:keyCode (key-codes "r")
      :shiftKey false
      :ctrlKey false}]]
   [[:fill-keyword-set]
    [{:keyCode (key-codes "u")}]]
   [[:picture-filter-stars 5]
    [{:keyCode (key-codes "5")
      :ctrlKey true}]]
   [[:picture-filter-stars 4]
    [{:keyCode (key-codes "4")
      :ctrlKey true}]]
   [[:picture-filter-stars 3]
    [{:keyCode (key-codes "3")
      :ctrlKey true}]]
   [[:picture-filter-stars 2]
    [{:keyCode (key-codes "2")
      :ctrlKey true}]]
   [[:picture-filter-stars 1]
    [{:keyCode (key-codes "1")
      :ctrlKey true}]]
   [[:picture-filter-stars 0]
    [{:keyCode (key-codes "0")
      :ctrlKey true}]]
   [[:rating 5]
    [{:keyCode (key-codes "5")
      :ctrlKey false}]]
   [[:rating 4]
    [{:keyCode (key-codes "4")
      :ctrlKey false}]]
   [[:rating 3]
    [{:keyCode (key-codes "3")
      :ctrlKey false}]]
   [[:rating 2]
    [{:keyCode (key-codes "2")
      :ctrlKey false}]]
   [[:rating 1]
    [{:keyCode (key-codes "1")
      :ctrlKey false}]]
   [[:rating 0]
    [{:keyCode (key-codes "0")
      :ctrlKey false}]]
   [[:exit-keywording-edit-mode]
    [{:keyCode (key-codes "esc")}]]])

(def details-keys
  [[[:say-hello "Details"]
    [{:keyCode (key-codes "down")}]]])

(def project-keys
  [[[:next-project-open]
    [{:keyCode (key-codes "down")
      :ctrlKey false}]]
   [[:prev-project-open]
    [{:keyCode (key-codes "up")
      :ctrlKey false}]]
   [[:up-or-close :project-tree]
    [{:keyCode (key-codes "left")}]]
   [[:toggle-button-show atoms/export-json-button-show]
    [{:keyCode (key-codes "j")}]]
   [[:expand-selected :project-tree]
    [{:keyCode (key-codes "right")
      :ctrlKey false}]]])

(def keyword-keys
  [[[:next-keyword-open]
    [{:keyCode (key-codes "down")
      :ctrlKey false}]]
   [[:prev-keyword-open]
    [{:keyCode (key-codes "up")
      :ctrlKey false}]]
   [[:up-or-close :keyword-tree]
    [{:keyCode (key-codes "left")}]]
   [[:expand-selected :keyword-tree]
    [{:keyCode (key-codes "right")}]]
   [[:toggle-keyword-sub-display]
    [{:keyCode (key-codes "a")}]]
   [[:toggle-keyword-pic-display]
    [{:keyCode (key-codes "b")}]]
   [[:toggle-button-show atoms/keyword-add-button-show]
    [{:keyCode (key-codes "=")}]]
   [[:toggle-button-show atoms/keyword-delete-button-show]
    [{:keyCode (key-codes "-")}]]
   [[:toggle-button-show atoms/keyword-move-button-show]
    [{:keyCode (key-codes "m")
      :shiftKey false}]]
   [[:toggle-button-show atoms/keyword-merge-button-show]
    [{:keyCode (key-codes "m")
      :shiftKey true}]]
   [[:toggle-button-show atoms/keyword-rename-button-show]
    [{:keyCode (key-codes "r")
      :ctrlKey true}]]
   [[:toggle-button-show atoms/keyword-set-best-button-show]
    [{:keyCode (key-codes "s")}]]
   [[:toggle-button-show atoms/keyword-add-orphans-button-show]
    [{:keyCode (key-codes "o")}]]
   [[:toggle-button-show atoms/go-to-project-button-show]
    [{:keyCode (key-codes "p")
      :shiftKey false}]]
   [[:toggle-button-show atoms/keyword-purge-unused-button-show]
    [{:keyCode (key-codes "p")
      :shiftKey true}]]
   [[:load-keyword-tree]
    [{:keyCode (key-codes "r")
      :shiftKey true}]]
   [[:toggle-button-show atoms/keyword-find-button-show]
    [{:keyCode (key-codes "f")}]]
   [[:toggle-button-show atoms/export-json-button-show]
    [{:keyCode (key-codes "j")}]]
   ;; [[:close-popovers]
   ;;  [{:keyCode (key-codes "return")}]]
   ])

(def picture-keys
  [[[:next-picture]
    [{:keyCode (key-codes "right")
      :ctrlKey false}]]
   [[:prev-picture]
    [{:keyCode (key-codes "left")
      :ctrlKey false}]]
   [[:down-picture]
    [{:keyCode (key-codes "down")
      :ctrlKey false}]]
   [[:up-picture]
    [{:keyCode (key-codes "up")
      :ctrlKey false}]]
   [[:toggle-select-focused-pic]
    [{:keyCode (key-codes "space")}]]
   [[:rotate-display]
    [{:keyCode (key-codes "return")}]]])

(def keywording-edit-keys
  [[[:toggle-keywording-edit-mode]
    [{:keyCode (key-codes "e")
      :ctrlKey true}]]
   [[:toggle-keywording-edit-mode]
    [{:keyCode (key-codes "e")
      :shiftKey true}]]
   [[:toggle-button-show atoms/save-keyword-set-show]
    [{:keyCode (key-codes "s")
      :ctrlKey true}]]])

(def keywording-keys
  (conj keywording-edit-keys
        [[:close-popovers]
         [{:keyCode (key-codes "return")}]]))

(def project-key-set
  {:event-keys (into common-keys project-keys)
   :prevent-default-keys prevent-keys
   :always-listen-keys always-listen-keys})

(def keywords-key-set
  {:event-keys (into common-keys keyword-keys)
   :prevent-default-keys prevent-keys
   :always-listen-keys always-listen-keys})

(def picture-key-set
  {:event-keys (into common-keys picture-keys)
   :prevent-default-keys prevent-keys
   :always-listen-keys always-listen-keys})

(def details-key-set
  {:event-keys (into common-keys picture-keys)
   :prevent-default-keys prevent-keys
   :always-listen-keys [{:keyCode 13}]})


;; On the pictures panel, keep picture navigation and display rotation, but
;; also allow keywording shortcuts while the keywording screen is displayed
;; on the left. Return stays bound to rotate-display here rather than
;; close-popovers.
(defn picture-keywording-key-set
  []
  {:event-keys (vec (concat common-keys
                            picture-keys
                            keywording-edit-keys
                            (generate-keywording-shortcut-keys)
                            (generate-keywording-set-shortcut-keys)))
   :prevent-default-keys prevent-keys
   :always-listen-keys always-listen-keys})

;; TODO test this. Why does it throw errors in the console
(defn keywording-key-set
  []
  {:event-keys (vec (concat common-keys
                            ;; picture-keys
                            keywording-keys
                            (generate-keywording-shortcut-keys)
                            (generate-keywording-set-shortcut-keys)))
   :prevent-default-keys prevent-keys
   :always-listen-keys always-listen-keys})

(defn key-rules
  [panel]
  (case panel
    :projects            project-key-set
    :pictures            picture-key-set
    :pictures-keywording (picture-keywording-key-set)
    :details             details-key-set
    :keywords            keywords-key-set
    :keywording          (keywording-key-set)
    project-key-set))

(comment
  @(rf/subscribe [:current-keys])
  (keywording-key-set)
  (key-rules :projects)
  (key-rules :pictures)
  (key-rules :details)
  (key-rules :keywords)
  (key-rules :keywording)
  (key-rules :default)
  )
