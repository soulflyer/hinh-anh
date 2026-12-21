(ns anh-front.keyword-tree
  (:require [clojure.walk :as walk]
            [com.rpl.specter :as sp]))

(def keystr
  {"name" "Root"
   "children" [{"name" "child1"
                "children" [{"name" "grandchild1"}]}
               {"name" "child2"}]})

(def HAS-CHILDREN
  (sp/recursive-path
    [] p
    [(sp/walker #(and (:name %) (:children %)))
     (sp/stay-then-continue [:children p])]))

(defn tree-data
  "convert the keys from string to keyword"
  [tree]
  (let [kw-tree (walk/keywordize-keys tree)
        tr      (sp/setval [HAS-CHILDREN :expanded] false kw-tree)]
    (assoc tr :expanded true)))

(defn- expanded-paths
  "Return a map of path vectors (excluding Root) to expanded state."
  [tree]
  (letfn [(collect [nodes path acc]
            (reduce
              (fn [acc node]
                (let [node-path (conj path (:name node))
                      acc       (assoc acc node-path (boolean (:expanded node)))]
                  (if (seq (:children node))
                    (collect (:children node) node-path acc)
                    acc)))
              acc
              nodes))]
    (collect (:children tree) [] {})))

(defn- restore-expanded
  [nodes path expanded]
  (mapv
    (fn [node]
      (let [node-path (conj path (:name node))
            node      (if (contains? expanded node-path)
                        (assoc node :expanded (get expanded node-path))
                        node)]
        (if (seq (:children node))
          (assoc node :children (restore-expanded (:children node) node-path expanded))
          node)))
    nodes))

(defn- focus-exists?
  [tree focus]
  (let [names (if (= "Root" (first focus)) (rest focus) focus)]
    (loop [node  tree
           names names]
      (if-let [name (first names)]
        (when-let [child (some #(when (= name (:name %)) %) (:children node))]
          (recur child (rest names)))
        (boolean node)))))

(defn restore-state
  "Apply the previous tree's expanded nodes and focused position to a freshly
  loaded tree. Paths that no longer exist in the new tree are ignored."
  [new-tree previous-tree]
  (if (nil? previous-tree)
    new-tree
    (let [expanded (expanded-paths previous-tree)
          focus    (:focus previous-tree)
          updated  (cond-> new-tree
                     (seq (:children new-tree))
                     (update :children restore-expanded [] expanded))]
      (cond-> updated
        (and (seq focus) (focus-exists? updated focus))
        (assoc :focus focus)))))
