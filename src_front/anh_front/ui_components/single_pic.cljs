(ns anh-front.ui-components.single-pic
  (:require
    [anh-front.helpers :as help]
    [anh-front.images  :as images]
    [re-com.core       :as rc]
    [re-frame.core     :as rf]))

(defn panel
  [pic]
  (let [preferences   @(rf/subscribe [:preferences])
        path          (when (seq pic) (help/image-path pic))
        local-src     (when path (images/local-candidate preferences :single path))
        local-exists? (if local-src
                        @(rf/subscribe [:local-image-exists? local-src])
                        false)
        choice        (when path
                        (images/image-choice preferences local-exists? :single path))
        pic-path      (:src choice)
        failed?       (when pic-path
                        @(rf/subscribe [:image-failed? pic-path]))
        background    (rf/subscribe [:pictures-background])]
    [rc/box
     :attr {:id path}
     :style {:background @background
             :border     "2px solid black"}
     :height "100%"
     :child
     [:div {:style {:height          "100%"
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
                      (rf/dispatch (images/error-event choice)))}])]]))
