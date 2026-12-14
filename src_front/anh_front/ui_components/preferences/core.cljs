(ns anh-front.ui-components.preferences.core
  (:require
    [anh-front.ui-components.preferences.components :as components]
    [re-com.core :as rc]))

(defn panel
  []
  [rc/v-box
   :style {:padding-left "5px"}
   :children
   [[rc/gap :size "3px"]
    [components/text-pref "api root path" :api-root :set-api-root]
    [components/choice-pref "Photo source" :image-source :set-image-source
     [{:id :local  :label "Local only"}
      {:id :auto   :label "Automatic (local, else online)"}
      {:id :remote :label "Online only"}]]
    [components/text-pref "Online photos address" :remote-photos-root :set-remote-photos-root]
    [components/choice-pref "Online grid size" :remote-grid-size :set-remote-grid-size
     [{:id :small  :label "Small (512px)"}
      {:id :medium :label "Medium (1024px)"}]]
    [components/boolean-pref "view masters" :view-fullsize :toggle-view-fullsize]
    [components/text-pref "Dive centre" :dive-centre :set-dive-centre]
    [components/number-pref "Picture columns" :picture-columns :set-picture-columns 12 1]]])
