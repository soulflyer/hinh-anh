(ns anh-front.ui-components.api-banner
  (:require
    [clojure.string :as string]
    [re-frame.core  :as rf]))

(defn- health-url [api-root]
  (str (string/replace api-root #"/api/?$" "") "/health"))

(defn- retry! [api-root]
  (let [request (js/XMLHttpRequest.)]
    (.open request "GET" (health-url api-root))
    (.setRequestHeader request "Accept" "application/json")
    (set! (.-timeout request) 1500)
    (set! (.-onload request)
          (fn []
            (if (= 200 (.-status request))
              ;; The query string was stripped by the startup code, so a
              ;; reload runs the normal initialisation.
              (.reload (.-location js/window))
              (rf/dispatch [:api-retry-failed]))))
    (set! (.-onerror request) (fn [] (rf/dispatch [:api-retry-failed])))
    (set! (.-ontimeout request) (fn [] (rf/dispatch [:api-retry-failed])))
    (.send request)))

(defn panel
  []
  (let [status       (rf/subscribe [:api-status])
        message      (rf/subscribe [:api-error-message])
        log-path     (rf/subscribe [:api-log-path])
        retry-failed (rf/subscribe [:api-retry-failed])
        api-root     (rf/subscribe [:api-root])]
    (when (= :error @status)
      [:div.api-banner
       {:style {:background  "#8b1e1e"
                :color       "white"
                :padding     "8px 12px"
                :font-size   "14px"
                :display     "flex"
                :align-items "center"
                :flex-wrap   "wrap"
                :gap         "12px"}}
       [:strong "photo-api is not running."]
       [:span @message]
       (when @retry-failed
         [:span {:style {:font-style "italic"}} "Still not responding."])
       (when (seq @log-path)
         [:span
          [:span "Log: "]
          [:code {:style {:background   "#00000040"
                          :color        "white"
                          :padding      "0 4px"
                          :border-radius "2px"}} @log-path]])
       [:button {:on-click #(retry! (or @api-root "http://localhost:31001/api"))
                 :style    {:background   "white"
                            :color        "#8b1e1e"
                            :border       "none"
                            :border-radius "3px"
                            :padding      "3px 10px"
                            :cursor       "pointer"
                            :font-weight  "bold"}}
        "Retry"]])))
