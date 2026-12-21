(ns anh-front.keys.shortcuts
  "Human-readable descriptions and shortcut hints for key bindings."
  (:require [anh-front.atoms :as atoms]
            [anh-front.keys.key-codes :refer [key-vals]]
            [clojure.string :as str]))

(def atom-action-labels
  {atoms/export-json-button-show          "Export JSON"
   atoms/keyword-find-button-show         "Find keyword"
   atoms/keyword-add-button-show          "Add keyword"
   atoms/keyword-rename-button-show       "Rename keyword"
   atoms/keyword-move-button-show         "Move keyword"
   atoms/keyword-merge-button-show        "Merge keyword"
   atoms/keyword-delete-button-show       "Delete focused keyword"
   atoms/keyword-purge-unused-button-show "Remove unused keywords"
   atoms/keyword-add-orphans-button-show  "Add orphan keywords"
   atoms/keyword-set-best-button-show     "Set best image for keyword"
   atoms/go-to-project-button-show        "Go to project"
   atoms/save-keyword-set-show            "Save keywording-set"})

;; Display labels for popover tooltips. Keep these in step with the key rules
;; in anh-front.keys.keys.
(def atom-shortcut-hints
  {atoms/export-json-button-show          "J"
   atoms/keyword-find-button-show         "F"
   atoms/keyword-add-button-show          "+"
   atoms/keyword-rename-button-show       "Ctrl+R"
   atoms/keyword-move-button-show         "M"
   atoms/keyword-merge-button-show        "Shift+M"
   atoms/keyword-delete-button-show       "-"
   atoms/keyword-purge-unused-button-show "Shift+P"
   atoms/keyword-add-orphans-button-show  "O"
   atoms/keyword-set-best-button-show     "S"
   atoms/go-to-project-button-show        "P"
   atoms/save-keyword-set-show            "Ctrl+S"})

(def ^:private special-key-labels
  {"return" "Return"
   "esc"    "Esc"
   "delete" "Delete"
   "space"  "Space"
   "up"     "Up"
   "down"   "Down"
   "left"   "Left"
   "right"  "Right"
   "f1"     "F1"})

(defn- display-key
  [key-code]
  (case key-code
    187 "+"
    (let [key-name (get key-vals key-code)]
      (or (get special-key-labels key-name)
          (some-> key-name str/upper-case)))))

(def ^:private modifiers
  [[:ctrlKey "Ctrl"]
   [:metaKey "Meta"]
   [:altKey "Alt"]
   [:shiftKey "Shift"]])

(defn key-combo-label
  [key-map]
  (let [key-label (or (display-key (:keyCode key-map)) "?")
        mods      (keep (fn [[k label]]
                          (when (get key-map k) label))
                        modifiers)]
    (str/join "+" (concat mods [key-label]))))

(defn- panel-label
  [panel]
  (case panel
    :projects    "projects"
    :details     "details"
    :keywording  "keywording"
    :keywords    "keywords"
    :preferences "preferences"
    (name panel)))

(defn event-label
  [[event-id & args]]
  (case event-id
    :inc-picture-columns "Increase picture columns"
    :dec-picture-columns "Decrease picture columns"
    :clear-all "Clear picture selection"
    :select-all "Select all pictures"
    :open-project-external "Open project externally"
    :go-to-focused-project "Go to focused photo's project"
    :open-pictures "Open selected pictures externally"
    :toggle-help "Toggle help panel"
    :next-panel "Switch panel focus"
    :toggle-footer "Toggle footer"
    :rotate-left-panel "Cycle left panel"
    :set-left-panel (str "Show " (panel-label (first args)) " panel")
    :fill-keyword-set "Fill keyword slots from current keywords"
    :picture-filter-stars (str "Show pictures rated " (first args) "+ stars")
    :rating (str "Apply " (first args) "-star rating")
    :exit-keywording-edit-mode "Cancel edit / close popovers"
    :next-project-open "Next project"
    :prev-project-open "Previous project"
    :up-or-close (if (= :keyword-tree (first args))
                   "Close keyword or go up"
                   "Close project folder or go up")
    :expand-selected (if (= :keyword-tree (first args))
                       "Expand selected keyword"
                       "Expand selected project folder")
    :next-keyword-open "Next keyword"
    :prev-keyword-open "Previous keyword"
    :toggle-keyword-sub-display "Toggle sub-keyword picture display"
    :toggle-keyword-pic-display "Toggle all pictures for keyword"
    :load-keyword-tree "Reload keyword tree"
    :toggle-button-show (get atom-action-labels (first args) "Toggle button")
    :next-picture "Next picture"
    :prev-picture "Previous picture"
    :down-picture "Picture below"
    :up-picture "Picture above"
    :toggle-select-focused-pic "Toggle selection of focused picture"
    :rotate-display "Toggle grid / single picture view"
    :toggle-keywording-edit-mode "Toggle keywording edit mode"
    :close-popovers "Close popovers"
    :add-keyword-to-photos (str "Add keyword \"" (first args) "\"")
    :delete-keyword-from-photos (str "Remove keyword \"" (first args) "\"")
    :set-keyword-set-by-name (str "Load keywording-set \"" (first args) "\"")
    (name event-id)))

(defn shortcut-string
  "Given an entry from re-pressed event-keys returns its display key and label."
  [[event key-maps]]
  {:key      (key-combo-label (first key-maps))
   :function (event-label event)})

(defn with-shortcut
  [tooltip shortcut]
  (if (seq shortcut)
    (str tooltip " (" shortcut ")")
    tooltip))

(defn popover-tooltip
  [showing-atom title]
  (with-shortcut title (get atom-shortcut-hints showing-atom)))
