(ns anh.launcher
  (:require [photo-api.core :as photo-api])
  (:gen-class))

(defn -main [& args]
  (apply photo-api/-main args))
