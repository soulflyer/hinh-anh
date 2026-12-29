(ns anh-front.subs.preferences-subs
  (:require [anh-front.keyword-slots :as keyword-slots]
            [re-frame.core :as rf]))

(rf/reg-sub
  :preferences
  (fn [db _]
    (:preferences db)))

(rf/reg-sub
  :medium-directory
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [root _]
    (:medium-directory root)))

(rf/reg-sub
  :large-directory
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:large-directory preferences)))

(rf/reg-sub
  :fullsize-directory
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:fullsize-directory preferences)))

(rf/reg-sub
  :screen-split
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:screen-split preferences)))

(rf/reg-sub
  :help-split
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:help-split preferences)))

(rf/reg-sub
  :view-fullsize
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:view-fullsize preferences)))

(rf/reg-sub
  :show-project-keyword-status
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (boolean (:show-project-keyword-status preferences))))

(rf/reg-sub
  :last-project
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:last-project preferences)))

(rf/reg-sub
  :api-root
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:api-root preferences)))

(rf/reg-sub
  :image-source
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (or (:image-source preferences) :local)))

(rf/reg-sub
  :remote-photos-root
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:remote-photos-root preferences)))

(rf/reg-sub
  :remote-grid-size
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (or (:remote-grid-size preferences) :small)))

(rf/reg-sub
  :dive-centre
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:dive-centre preferences)))

(rf/reg-sub
  :picture-sort-field
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:picture-sort-field preferences)))

(rf/reg-sub
  :keywording-sets
  (fn [db _]
    (or (:keywording-sets db) [])))

(rf/reg-sub
  :keywording-sets-status
  (fn [db _]
    (or (:keywording-sets-status db) :ready)))

(rf/reg-sub
  :keywording-sets-error
  (fn [db _]
    (or (:keywording-sets-error db) "")))

(rf/reg-sub
  :keywording-sets-message
  (fn [db _]
    (or (:keywording-sets-message db) "")))

(rf/reg-sub
  :keywording-set-picker
  (fn [db _]
    (:keywording-set-picker db)))

(rf/reg-sub
  :keywording-set-renaming
  (fn [db _]
    (:keywording-set-renaming db)))

(rf/reg-sub
  :keywording-set-confirm
  (fn [db _]
    (:keywording-set-confirm db)))

(rf/reg-sub
  :keyword-set-save-pending
  (fn [db _]
    (:keyword-set-save-pending db)))

(rf/reg-sub
  :favorite-keywords
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:favorite-keywords preferences)))

;; (rf/reg-sub
;;   :favorite-keyword-set
;;   (fn [_ _]
;;     [(rf/subscribe [:favorite-keywords]) (rf/subscribe [:keyword-sets])])
;;   (fn [[favorite-keywords keyword-sets] _]
;;     (:keywords (first (filter #(= favorite-keywords (:name %)) keyword-sets)))))

(rf/reg-sub
  :keyword-shortcuts
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:keyword-shortcuts preferences)))

(rf/reg-sub
  :keyword-set-shortcuts
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:keyword-set-shortcuts preferences)))

(rf/reg-sub
  :keyword-slots
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (keyword-slots/normalize-slots (:keyword-slots preferences))))

(rf/reg-sub
  :keyword-slot-rows
  (fn [_ _]
    [(rf/subscribe [:keyword-slots]) (rf/subscribe [:keyword-shortcuts])])
  (fn [[slots shortcuts] _]
    (let [shortcut-chars (vec (seq (or shortcuts "")))
          slots          (vec slots)
          total          (max (count shortcut-chars) (count slots))]
      (mapv (fn [index]
              {:index    index
               :shortcut (get shortcut-chars index)
               :keyword  (get slots index)})
            (range total)))))

(rf/reg-sub
  :keyword-map
  (fn [_ _]
    [(rf/subscribe [:keyword-slots]) (rf/subscribe [:keyword-shortcuts])])
  (fn [[slots shortcuts] _]
    (keyword-slots/keyword->shortcut-map slots shortcuts)))

(rf/reg-sub
  :keywording-set-names
  (fn [_ _]
    (rf/subscribe [:keywording-sets]))
  (fn [keyword-sets _]
    (sort (map :name keyword-sets))))

(rf/reg-sub
  :keywording-set-slot-rows
  (fn [_ _]
    [(rf/subscribe [:keywording-sets])
     (rf/subscribe [:keyword-set-shortcuts])])
  (fn [[sets shortcuts] _]
    (let [by-shortcut (into {}
                            (keep (fn [{:keys [shortcut] :as set}]
                                    (when (seq shortcut)
                                      [shortcut set])))
                            sets)]
      (vec (for [shortcut (seq (or shortcuts ""))]
             (let [set-entry (get by-shortcut shortcut)]
               {:shortcut shortcut
                :name     (:name set-entry)
                :set      set-entry}))))))

(rf/reg-sub
  :hide-footer
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:hide-footer preferences)))

(rf/reg-sub
  :hide-help
  (fn [_ _]
    (rf/subscribe [:preferences]))
  (fn [preferences _]
    (:hide-help preferences)))
