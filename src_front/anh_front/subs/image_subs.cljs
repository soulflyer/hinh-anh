(ns anh-front.subs.image-subs
  (:require [re-frame.core :as rf]))

(rf/reg-sub
  :local-image-exists?
  (fn [db [_ local-path]]
    ;; Unknown paths are treated as present so that `:auto` prefers local until
    ;; detection (or an image load failure) says otherwise.
    (get (:local-images db) local-path true)))

(rf/reg-sub
  :image-failed?
  (fn [db [_ url]]
    (contains? (:failed-images db) url)))
