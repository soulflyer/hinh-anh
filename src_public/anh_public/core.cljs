(ns anh-public.core
  "Entry point for the static, read-only public gallery."
  (:require
    [anh-front.events.api-events.keyword-pics-responses]
    [anh-front.events.api-events.keyword-responses]
    [anh-front.events.api-events.project-pics-responses]
    [anh-front.events.api-events.project-responses]
    [anh-front.events.image-events]
    [anh-front.events.keyword-events]
    [anh-front.events.panel-events]
    [anh-front.events.picture-events]
    [anh-front.events.picture-select-events]
    [anh-front.events.preference-events]
    [anh-front.events.project-events]
    [anh-front.events.show-events]
    [anh-front.subs.colour-preferences-subs]
    [anh-front.subs.image-subs]
    [anh-front.subs.layout-preferences-subs]
    [anh-front.subs.picture-subs]
    [anh-front.subs.preferences-subs]
    [anh-front.subs.subs]
    [anh-front.tree.tree-events]
    [anh-public.events]
    [anh-public.keys]
    [anh-public.routes :as routes]
    [anh-public.ui :as ui]
    [re-frame.core :as rf]
    [re-pressed.core :as rp]
    [reagent.core :as reagent]))

(defn mount-root
  []
  (rf/clear-subscription-cache!)
  (reagent/render [ui/panel]
                  (.getElementById js/document "app")))

(defn ^:export init
  []
  (rf/dispatch-sync [:public-initialize-db])
  (rf/dispatch [::rp/add-keyboard-event-listener "keydown"])
  (routes/install-hash-listener!)
  (rf/dispatch [:set-keys :projects])
  (rf/dispatch [:public-load-manifest])
  (mount-root))
