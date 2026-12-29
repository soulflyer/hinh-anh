(ns anh-front.ui-components.single-pic
  (:require
    [anh-front.helpers :as help]
    [anh-front.images  :as images]
    [clojure.string    :as str]
    [re-com.core       :as rc]
    [re-frame.core     :as rf]))

(defn panel
  [pic]
  (let [preferences   @(rf/subscribe [:preferences])
        read-only?    @(rf/subscribe [:read-only?])
        path          (when (seq pic) (help/image-path pic))
        local-file    (when path (images/local-candidate-path preferences :single path))
        local-exists? (if local-file
                        @(rf/subscribe [:local-image-exists? local-file])
                        false)
        choice        (when path
                        (images/image-choice preferences local-exists? :single path))
        pic-path      (:src choice)
        failed?       (when pic-path
                        @(rf/subscribe [:image-failed? pic-path]))
        background    (rf/subscribe [:pictures-background])
        show-info?    (and read-only? (seq pic))
        title         (or (get pic "Object-Name") "")
        caption       (get pic "Caption-Abstract")
        rating        (get pic "Rating")
        keywords      (get pic "Keywords")]
    [rc/box
     :attr {:id path}
     :style {:background @background
             :border     "2px solid black"
             :position   "relative"}
     :height "100%"
     :child
     [:div {:style {:height          "100%"
                    :width           "100%"
                    :position        "relative"
                    :display         "flex"
                    :align-items     "center"
                    :justify-content "center"}}
      (if failed?
        [:p {:style {:color "#808080"}} "image not available"]
        [:img
         {:src   pic-path
          :style {:max-width  "100%"
                  :max-height "100%"
                  :object-fit "contain"
                  :display    "block"
                  :margin     "auto"}
          :on-error (fn [_]
                      (rf/dispatch (images/error-event choice)))}])
      (when show-info?
        [:div {:style {:position      "absolute"
                       :left          "0"
                       :right         "0"
                       :bottom        "0"
                       :z-index       2
                       :background    "rgba(0, 0, 0, 0.72)"
                       :color         "#f0f0f0"
                       :padding       "10px 14px"
                       :max-height    "45%"
                       :overflow-y    "auto"
                       :font-size     "14px"}}
         [:div {:style {:display         "flex"
                        :justify-content "space-between"
                        :align-items     "baseline"
                        :gap             "12px"}}
          [:h3 {:style {:margin "0"
                        :font-size "1.15em"
                        :font-weight "600"}}
           title]
          (when (some? rating)
            [:span {:style {:color       "#e0c060"
                            :white-space "nowrap"}
                    :title (str "Rating " rating)}
             (help/stars rating)])]
         (when-not (str/blank? caption)
           [:p {:style {:margin     "6px 0 0 0"
                        :line-height "1.35"}}
            caption])
         (when (seq keywords)
           [:div {:style {:margin-top "6px"
                          :display    "flex"
                          :flex-wrap  "wrap"
                          :gap        "4px"}}
            (for [kw keywords]
              ^{:key kw}
              [:button {:on-click #(rf/dispatch [:open-keyword kw])
                        :style    {:background   "rgba(255, 255, 255, 0.14)"
                                   :color        "#f0f0f0"
                                   :border       "1px solid rgba(255, 255, 255, 0.35)"
                                   :border-radius "3px"
                                   :padding      "1px 6px"
                                   :font-size    "12px"
                                   :cursor       "pointer"}}
               kw])])])
      (when show-info?
        [:button {:on-click #(rf/dispatch [:set-display 0])
                  :style    {:position     "absolute"
                             :top          "10px"
                             :left         "10px"
                             :z-index      3
                             :background   "rgba(0, 0, 0, 0.72)"
                             :color        "#f0f0f0"
                             :border       "1px solid rgba(255, 255, 255, 0.35)"
                             :border-radius "3px"
                             :padding      "4px 8px"
                             :font-size    "13px"
                             :cursor       "pointer"}}
         "← Back to grid"])]]))
