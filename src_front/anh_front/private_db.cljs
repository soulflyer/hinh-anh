(ns anh-front.private-db
  "Private desktop-app defaults. Kept separate from anh-front.db so the public
  bundle never contains local paths, private keyword sets or the local API URL."
  (:require [anh-front.db :as db]
            [anh-front.images :as images]))

(def default-db
  (update db/default-db :preferences merge
          {:api-root              "http://localhost:31001/api"
           :image-source          :local
           :remote-photos-root    "https://soulflyer.co.uk/photos"
           :remote-grid-size      :small
           :show-empty-exif       false
           :last-project          []
           :screen-split          15
           :help-split            90
           :hide-help             true
           :fullsize-directory    (images/expand-home "~/Pictures/Published/fullsize")
           :medium-directory      (images/expand-home "~/Pictures/Published/medium")
           :large-directory       (images/expand-home "~/Pictures/Published/large")
           :view-fullsize         false
           :iptc-fields           [[:Object-Name "Title" 1]
                                   [:Caption-Abstract "Caption" 3]]
           :picture-columns       5
           :picture-sort-field    "_id"
           :picture-grid-gap      "14px"
           :picture-border-width  "1px"
           :hide-footer           false
           :keyword-slots         []
           :keyword-set           []
           :keyword-sets          [{:name "Tools"
                                    :keywords ["dovetail gauge" "kerfing plane"]}
                                   {:name "Wood"
                                    :keywords ["Plank" "dao" "rosewood"]}
                                   {:name "Paper"
                                    :keywords ["Blackboard" "disassembly" "origami-crane" "origami-millipede" "painting"]}
                                   {:name "Elements"
                                    :keywords ["rainbow"]}
                                   {:name "Saigon"
                                    :keywords ["Bui Vien" "Couroupita guianensis" "Nelumbo nucifera" "Plumeria obtusa" "Quang Duc" "Saigon" "Station" "TNR" "Train"]}
                                   {:name "Plants"
                                    :keywords ["Carica papaya" "Couroupita guianensis" "Mimosa pigra" "Nelumbo nucifera" "Passifloraceae" "Plumeria obtusa"]}
                                   {:name "Animals"
                                    :keywords ["Lizards" "gecko"]}
                                   {:name "people"
                                    :keywords ["Nhâm" "Pen" "me"]}
                                   {:name "Bugs"
                                    :keywords ["Unidentified Coleoptera" "Unidentified Hexapoda" "salticidae (jumping Spiders)" "unidentified Hymenoptera"]}
                                   {:name "surface"
                                    :keywords ["entry" "under" "over" "under-over" "boat" "ladder" "rope"]}]
           :favorite-keywords     "people"
           :keyword-shortcuts     "asdfgzxcvbty"
           :keyword-set-shortcuts "hjkl;nm,.iop"
           :dive-centre           "Sailing Club"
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
            :button-background          "gray"}}))
