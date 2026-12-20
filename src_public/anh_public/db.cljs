(ns anh-public.db
  "Default database for the read-only public gallery. Built from the shared
  safe defaults so no private paths, keyword sets or local API address are
  pulled into the public bundle."
  (:require [anh-front.db :as shared-db]))

(def default-db
  (-> shared-db/default-db
      (assoc :read-only?              true
             :left-panel-list         [:projects :keywords]
             :left-panel-display      :projects
             :keyword-pic-display-all true
             :error                   ""
             :displayed-project       []
             :picture-list            {:pictures [] :focus "" :selected []}
             :public-loaded           #{}
             :public-route-ready?     false
             :pending-photo           nil)
      (update :preferences merge
              {:api-root              ""
               :image-source          :remote
               :remote-photos-root    "https://soulflyer.co.uk/photos"
               :remote-grid-size      :thumbs
               :view-fullsize         false
               :fullsize-directory    ""
               :medium-directory      ""
               :large-directory       ""
               :hide-footer           false
               :hide-help             true
               :screen-split          22
               :picture-columns       6
               :keyword-slots         []
               :keyword-set           []
               :keyword-sets          []
               :favorite-keywords     ""
               :keyword-shortcuts     ""
               :keyword-set-shortcuts ""
               :dive-centre           ""})))
