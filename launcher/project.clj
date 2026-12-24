(defproject anh-launcher "0.2.0"
  :description "Launcher for the photo-api bundled with Hình Ảnh"
  :url "https://github.com/soulflyer/hinh-anh"
  :license {:name "Eclipse Public License"
            :url "https://www.eclipse.org/legal/epl-v10.html"}
  :dependencies [[org.clojure/clojure "1.12.5"]
                 [com.github.soulflyer/photo-api "0.2.0"]]
  :source-paths ["src"]
  :target-path "target/%s/"
  :main ^:skip-aot anh.launcher
  :profiles {:uberjar {:aot [anh.launcher]
                       :uberjar-name "photo-api.jar"}})
