(ns anh-front.keyword-slots
  "Pure helpers for positional keyword slots.

  A keyword-slot vector is indexed by slot position; nil means an empty slot.
  Slot positions and gaps are significant and must never be sorted or
  compacted."
  (:require [clojure.string :as str]))

(defn normalize-value
  "Trim a keyword value; blank values become nil."
  [keyword]
  (when (some? keyword)
    (let [trimmed (str/trim (str keyword))]
      (when (not (str/blank? trimmed))
        trimmed))))

(defn trim-trailing-empty
  [slots]
  (vec (reverse (drop-while nil? (reverse (vec slots))))))

(defn normalize-slots
  "Trim every slot value and drop trailing empty slots while preserving
  positions and gaps."
  [slots]
  (->> (or slots [])
       (map normalize-value)
       (vec)
       (trim-trailing-empty)))

(defn legacy-keywords->slots
  "Convert the old sorted keyword list into consecutive positional slots.
  This mirrors the old keyword-map pairing (sorted keywords -> shortcut
  characters in string order)."
  [keywords]
  (->> (or keywords [])
       (keep normalize-value)
       (distinct)
       (sort)
       (vec)))

(defn migrate-preferences
  "One-time migration of stored preferences from :keyword-set to
  :keyword-slots. The legacy key is removed once migrated."
  [stored-preferences merged-preferences]
  (let [migrated
        (if (and (some? stored-preferences)
                 (not (contains? stored-preferences :keyword-slots)))
          (assoc merged-preferences
                 :keyword-slots
                 (legacy-keywords->slots (:keyword-set merged-preferences)))
          (update merged-preferences :keyword-slots
                  #(normalize-slots (or % []))))]
    (dissoc migrated :keyword-set)))

(defn- ensure-size
  [slots size]
  (let [slots (vec slots)]
    (if (< (count slots) size)
      (into slots (repeat (- size (count slots)) nil))
      slots)))

(defn assoc-slot
  "Set `index` to the trimmed `keyword` (or nil when blank).

  If the keyword already occupies another slot it is moved here, leaving that
  other slot empty. Gaps and trailing empty positions are trimmed but no other
  slot moves."
  [slots index keyword]
  (let [keyword (normalize-value keyword)
        slots   (ensure-size slots (inc index))
        slots   (if keyword
                  (mapv (fn [i value]
                          (if (and (= value keyword) (not= i index))
                            nil
                            value))
                        (range (count slots))
                        slots)
                  slots)
        slots   (assoc slots index keyword)]
    (trim-trailing-empty slots)))

(defn clear-slot
  [slots index]
  (-> (ensure-size slots (inc index))
      (assoc index nil)
      (trim-trailing-empty)))

(defn occupied-keywords
  [slots]
  (vec (remove nil? slots)))

(defn keyword->shortcut-map
  [slots shortcuts]
  (let [shortcut-chars (vec (seq (or shortcuts "")))]
    (into {}
          (keep (fn [[index keyword]]
                  (when-let [shortcut (get shortcut-chars index)]
                    (when keyword
                      [keyword (str shortcut)]))))
          (map-indexed vector slots))))
