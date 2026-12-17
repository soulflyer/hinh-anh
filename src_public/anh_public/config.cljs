(ns anh-public.config
  "Constants for the static public gallery build.")

(def data-root
  "Relative data directory. The site must be opened with a trailing slash
  (for example /gallery/) so this resolves beside index.html."
  "data")

(def image-root
  "Default remote photo host. manifest.json can override this."
  "https://soulflyer.co.uk/photos")

(def manifest-uri
  (str data-root "/manifest.json"))
