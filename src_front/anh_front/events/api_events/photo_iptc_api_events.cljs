(ns anh-front.events.api-events.photo-iptc-api-events
  "Events used to write IPTC data to pictures"
  (:require [ajax.core                :as ajax]
            [anh-front.helpers        :as helpers]
            [com.rpl.specter          :as sp]
            [day8.re-frame.http-fx    :as dont-delete-me-or-http-xhrio-will-go-away]
            [re-frame.core            :as rf]))

(rf/reg-event-fx
  :write-iptc-local
  (fn [{:keys [db]} [_ [pic field text]]]
    (let [id (helpers/path->id pic)]
      ;; (println (str "_id: " id " Field: " field " Title: " text))
      {:db (-> (sp/setval
                 [:picture-list
                  :pictures
                  (sp/walker #(= id (get % "_id")))
                  (sp/submap [field])]
                 {field text} db)
               (assoc :loading? false))})))

(def field->route
  "Map the database field names used by the UI to the photo-api sub-resource
  and JSON body key."
  {"Rating"           [:rating "rating"]
   "Object-Name"      [:title "title"]
   "Caption-Abstract" [:caption "caption"]})

(defn- body-value [field text]
  (if (= field "Rating")
    (js/parseFloat text)
    text))

(rf/reg-event-fx
  :write-iptc
  (fn [{:keys [db]} [_ [pic field text]]]
    (let [api-root      (rf/subscribe [:api-root])
          route         (get field->route (name field))
          sub-resource  (name (first route))
          body-key      (second route)]
      {:http-xhrio
       {:method          :put
        :cross-origin    true
        :uri             (str @api-root "/photos/" pic "/" sub-resource)
        :params          {(keyword body-key) (body-value field text)}
        :format          (ajax/json-request-format)
        :response-format (ajax/json-response-format {:keywords? true})
        :on-success      [:write-iptc-local [pic field text]]
        :on-failure      [:load-fail (str text " to " pic)]}
       :db               (assoc db :loading? true)})))

(rf/reg-event-fx
  :write-rating
  (fn [{:keys [db]} [_ [pic rating]]]
    {:dispatch [:write-iptc [pic "Rating" rating]]}))

(rf/reg-event-fx
  :rating
  (fn [_ [_ rating]]
    (let [focused (helpers/image-path @(rf/subscribe [:focused-pic]))]
      {:dispatch [:write-rating [focused rating]]})))
