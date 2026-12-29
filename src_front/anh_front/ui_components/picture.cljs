(ns anh-front.ui-components.picture
  (:require [anh-front.helpers              :as helpers]
            [anh-front.images               :as images]
            [anh-front.ui-components.styles :as styles]
            [cljs.reader                    :as reader]
            [clojure.string                 :as string]
            [re-frame.core                  :as rf]
            [re-com.core                    :as rc]))

(defn panel
  [pic]
  (let [preferences   @(rf/subscribe [:preferences])
        path          (when (seq pic) (helpers/image-path pic))
        local-file    (when path (images/local-candidate-path preferences :grid path))
        local-exists? (if local-file
                        @(rf/subscribe [:local-image-exists? local-file])
                        false)
        choice        (when path
                        (images/image-choice preferences local-exists? :grid path))
        pic-path      (:src choice)
        failed?       (when pic-path
                        @(rf/subscribe [:image-failed? pic-path]))
        focused-pic   (rf/subscribe [:focused-pic-path])
        border        (rf/subscribe [:picture-border])
        border-sel    (rf/subscribe [:picture-border-focused])
        border-un     (rf/subscribe [:picture-border-unfocused])
        border-width  (rf/subscribe [:picture-border-width])
        pic-bg        (rf/subscribe [:picture-background])
        selected      (rf/subscribe [:selected-pics])
        pic-sel-col   (rf/subscribe [:picture-selected-colour])
        panel-focus   (rf/subscribe [:panel-focus])
        focused       (= :pictures @panel-focus)
        version       (get pic "Version")
        id            (get pic "_id")
        width         (reader/read-string (get pic "Image-Width"))
        height        (reader/read-string (get pic "Image-Height"))
        pic-width     (if (< height width)
                        "100%"
                        (str (int (* 100 (/ width height))) "%"))
        rating        (get pic "Rating")]
    ;; ^{:key (get pic "_id")}
    [rc/box
     :attr {:id       path
            :on-click #(rf/dispatch [:toggle-select-and-focus path])}
     :size "auto"
     :width "100%"
     :style (if (= @focused-pic path)
              (if (= :pictures @panel-focus)
                {:border (str @border-width " solid " @border-sel)}
                {:border (str @border-width " solid " @border-un)})
              {:border (str @border-width " solid " @border)})
     :child [rc/v-box
             :class "image-container"
             :style (when version
                      (if (some #(= % path) @selected)
                        {:background @pic-sel-col}
                        {:background @pic-bg}))
             :size "auto"
             :children
             (when version
               [[rc/h-box
                 :justify :between
                 :children
                 [[rc/box
                   :child [:p version]]
                  (when (some? rating)
                    [rc/box
                     :child [:p {:style {:color "#807020"}}
                             (helpers/stars rating)]])]]
                [rc/box
                 :child
                 (if failed?
                   [:div {:style {:margin          "auto"
                                  :width           pic-width
                                  :height          "140px"
                                  :display         "flex"
                                  :align-items     "center"
                                  :justify-content "center"
                                  :background      "#1a1a1a"
                                  :color           "#777777"
                                  :font-size       "0.8em"}}
                    "image not available"]
                   [:img
                    {:src   pic-path
                     :loading "lazy"
                     :decoding "async"
                     :style {:margin "auto"}
                     :width pic-width
                     :on-error (fn [_]
                                 (rf/dispatch (images/error-event choice)))}])]
                [rc/scroller
                 :child
                 [:p (string/join ", " (get pic "Keywords"))]]])]]))
