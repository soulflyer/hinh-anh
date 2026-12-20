(ns anh-front.keys.key-codes
  (:require [clojure.set :refer [map-invert]]))

(def key-codes
  {"1" 49
   "2" 50
   "3" 51
   "4" 52
   "5" 53
   "6" 54
   "7" 55
   "8" 56
   "9" 57
   "0" 48
   "-" 189
   "=" 187
   "q" 81
   "w" 87
   "e" 69
   "r" 82
   "t" 84
   "y" 89
   "u" 85
   "i" 73
   "o" 79
   "p" 80
   "a" 65
   "s" 83
   "d" 68
   "f" 70
   "g" 71
   "h" 72
   "j" 74
   "k" 75
   "l" 76
   "z" 90
   "x" 88
   "c" 67
   "v" 86
   "b" 66
   "n" 78
   "m" 77
   "," 188
   "." 190
   "/" 191
   ";" 186
   "up"     38
   "down"   40
   "left"   37
   "right"  39
   "space"  32
   "return" 13
   "delete" 8
   "esc"    27
   "f1"     112})

(def key-vals
  (map-invert key-codes))

(comment
  key-vals
  )
