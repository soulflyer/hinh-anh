(ns anh.snapshot-plan-test
  (:require [anh.snapshot-plan :as plan]
            [clojure.test :refer :all]))

(def shared-v1 {:identity "snap-1" :written-at "2026-01-01T10:00:00Z"
                :hostname "linux" :path "/tmp/photos-latest.db"})
(def shared-v2 {:identity "snap-2" :written-at "2026-01-02T10:00:00Z"
                :hostname "mac" :path "/tmp/photos-latest.db"})
(def older {:identity "snap-0" :written-at "2025-12-31T10:00:00Z"
            :hostname "linux" :path "/tmp/old.db"})
(def conflict-a {:identity "conflict-a" :written-at "2026-01-03T10:00:00Z"
                 :hostname "mac" :path "/tmp/photos-latest.conflict-mac.db"})

(def clean-state
  {:last-identity "snap-1"
   :last-written-at "2026-01-01T10:00:00Z"
   :clean? true
   :keep-local? false})

(deftest test-no-local-database-loads-newest
  (is (= {:action :load :candidate shared-v1 :reason :no-local-db}
         (plan/plan-start {:local-db? false :shared shared-v1 :conflicts []})))
  (is (= {:action :start-fresh :reason :no-local-db}
         (plan/plan-start {:local-db? false :shared nil :conflicts []})))
  (is (= {:action :load :candidate conflict-a :reason :no-local-db}
         (plan/plan-start {:local-db? false
                           :shared shared-v1
                           :conflicts [conflict-a]}))))

(deftest test-clean-machine-loads-newer-shared-snapshot
  (is (= {:action :load
          :candidate shared-v2
          :reason :newer-shared-snapshot}
         (plan/plan-start {:local-db? true
                           :shared shared-v2
                           :conflicts []
                           :state clean-state}))))

(deftest test-clean-machine-keeps-current-snapshot
  (is (= {:action :keep-local :reason :already-current}
         (plan/plan-start {:local-db? true
                           :shared shared-v1
                           :conflicts []
                           :state clean-state}))))

(deftest test-clean-machine-asks-when-shared-is-older
  (is (= :shared-older
         (:reason (plan/plan-start {:local-db? true
                                    :shared older
                                    :conflicts []
                                    :state clean-state})))))

(deftest test-unknown-local-state-asks
  (is (= :unknown-local-state
         (:reason (plan/plan-start {:local-db? true
                                    :shared shared-v1
                                    :conflicts []
                                    :state nil})))))

(deftest test-unclean-local-database-is-never-auto-overwritten
  (let [unclean (assoc clean-state :clean? false)]
    (is (= :unclean-local
           (:reason (plan/plan-start {:local-db? true
                                      :shared shared-v2
                                      :conflicts []
                                      :state unclean}))))))

(deftest test-conflict-copies-cause-a-choice
  (is (= :conflict-copies
         (:reason (plan/plan-start {:local-db? true
                                    :shared shared-v1
                                    :conflicts [conflict-a]
                                    :state clean-state})))))

(deftest test-keep-local-choice-persists-until-shared-changes
  (let [state {:last-identity "snap-0"
               :last-written-at "2025-12-31T10:00:00Z"
               :clean? false
               :keep-local? true
               :baseline-identity "snap-1"}]
    (is (= {:action :keep-local :reason :local-chosen}
           (plan/plan-start {:local-db? true
                             :shared shared-v1
                             :conflicts []
                             :state state})))
    (is (= :shared-changed-since-choice
           (:reason (plan/plan-start {:local-db? true
                                      :shared shared-v2
                                      :conflicts []
                                      :state state}))))))

(deftest test-finish-writes-shared-only-when-unchanged
  (is (= {:action :write-shared :reason :no-shared-at-start}
         (plan/plan-finish {:baseline nil :shared nil})))
  (is (= {:action :write-shared :reason :unchanged}
         (plan/plan-finish {:baseline shared-v1 :shared shared-v1})))
  (is (= {:action :write-conflict :reason :shared-appeared}
         (plan/plan-finish {:baseline nil :shared shared-v1})))
  (is (= {:action :write-conflict :reason :shared-disappeared}
         (plan/plan-finish {:baseline shared-v1 :shared nil})))
  (is (= {:action :write-conflict :reason :shared-changed}
         (plan/plan-finish {:baseline shared-v1 :shared shared-v2}))))

(deftest test-sanitize-host
  (is (= "Iains-MacBook-Pro.local" (plan/sanitize-host "Iains-MacBook-Pro.local")))
  (is (= "mac-mini" (plan/sanitize-host "mac mini")))
  (is (= "machine" (plan/sanitize-host "  "))))
