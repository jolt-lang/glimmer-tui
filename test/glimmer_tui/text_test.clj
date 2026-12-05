(ns glimmer-tui.text-test
  (:require [clojure.test :refer [deftest is testing]]
            [glimmer-tui.text :as text]))

(deftest width-counts-cells-not-characters
  (testing "ascii is one cell per character"
    (is (= 5 (text/width "hello"))))
  (testing "CJK takes two"
    (is (= 4 (text/width "日本")))
    (is (= 7 (text/width "日本 ok"))))
  (testing "combining marks take none"
    (is (= 1 (text/width "é"))))
  (testing "empty and nil"
    (is (= 0 (text/width "")))
    (is (= 0 (text/width nil)))))

(deftest truncate-never-splits-a-wide-glyph
  (is (= "hel" (text/truncate "hello" 3)))
  (is (= "hello" (text/truncate "hello" 10)))
  (testing "a wide glyph that would straddle the edge is dropped whole"
    (is (= "日" (text/truncate "日本" 3)))
    (is (= "日本" (text/truncate "日本" 4)))))

(deftest pad-fills-to-exactly-the-width
  (is (= "hi   " (text/pad "hi" 5)))
  (is (= 5 (text/width (text/pad "日本x" 5))))
  (testing "overlong text is truncated, not overflowed"
    (is (= "hel" (text/pad "hello" 3)))))

(deftest lines-and-block-width
  (is (= ["a" "bb"] (text/lines "a\nbb")))
  (is (= [""] (text/lines "")))
  (is (= 2 (text/block-width "a\nbb"))))

(deftest clusters-hold-an-emoji-sequence-together
  (testing "a base and its combining mark are one cluster"
    (is (= ["é"] (text/clusters "é"))))
  (testing "a skin tone binds to the emoji before it"
    (is (= ["👍🏽"] (text/clusters "👍🏽")))
    (is (= 2 (text/width "👍🏽")) "one glyph, two cells — not two glyphs"))
  (testing "a ZWJ sequence is one cluster"
    (is (= 1 (count (text/clusters "👨‍💻")))))
  (testing "two regional indicators make one flag"
    (is (= 1 (count (text/clusters "🇯🇵"))))
    (is (= 2 (text/width "🇯🇵"))))
  (testing "a variation selector asks for emoji presentation, which is two cells"
    (is (= 2 (text/width "❤️")))
    (is (= 1 (text/width "❤"))))
  (testing "and a cluster is never cut in half"
    (is (= "" (text/truncate "👍🏽" 1)))
    (is (= "👍🏽" (text/truncate "👍🏽ok" 2)))))

(deftest drop-cells-cuts-from-the-left-on-a-cell-boundary
  (is (= "llo" (text/drop-cells "hello" 2)))
  (is (= "hello" (text/drop-cells "hello" 0)))
  (is (= "" (text/drop-cells "hello" 9)))
  (testing "a wide glyph straddling the cut becomes a space, so columns still line up"
    (is (= "本" (text/drop-cells "日本" 2)))
    (is (= " 本" (text/drop-cells "日本" 1)))
    (is (= 4 (text/width (text/drop-cells "日本x" 1))))
    (is (= " 本x" (text/drop-cells "日本x" 1)))))

(deftest the-ascii-fast-path-agrees-with-the-cluster-walk
  (testing "printable ASCII is measured by counting"
    (is (= 12 (text/width "hello, world")))
    (is (= 1 (text/width " ")))
    (is (= 1 (text/width "~")) "0x7e is the top of the fast path")
    (is (= ["a" "b" "c"] (text/clusters "abc"))))
  (testing "a control character still goes the long way round"
    (is (= 2 (text/width (str "a" (char 1) "b"))) "ctrl-a takes no cells")
    (is (= 1 (text/width (str (char 127) "x"))) "DEL takes none either")
    (is (= 2 (text/width (str "a\tb"))) "and neither does a tab"))
  (testing "cutting ASCII lands where cutting clusters would"
    (is (= "hello" (text/truncate "hello, world" 5)))
    (is (= "" (text/truncate "hello" 0)))
    (is (= "hello" (text/truncate "hello" 99)))
    (is (= ", world" (text/drop-cells "hello, world" 5)))
    (is (= "" (text/drop-cells "hello" 5)))
    (is (= "" (text/drop-cells "hello" 99)))
    (is (= "hel  " (text/pad "hel" 5)))))

;; --- text that is not ASCII, code point by code point ------------------------

(defn- ref-width
  "Width the long way: every cluster measured."
  [s]
  (reduce + 0 (map text/cluster-width (text/clusters (or s "")))))

(defn- ref-truncate [s cells]
  (let [s (or s "")]
    (if (<= (ref-width s) cells)
      s
      (loop [cs (text/clusters s) used 0 acc []]
        (if-let [c (first cs)]
          (let [w (text/cluster-width c)]
            (if (> (+ used w) cells) (apply str acc) (recur (next cs) (+ used w) (conj acc c))))
          (apply str acc))))))

(defn- ref-drop-cells [s cells]
  (let [s (or s "")]
    (if (<= cells 0)
      s
      (loop [cs (text/clusters s) skipped 0]
        (cond
          (= skipped cells) (apply str cs)
          (empty? cs) ""
          :else (let [c (first cs) w (text/cluster-width c)]
                  (if (<= (+ skipped w) cells)
                    (recur (next cs) (+ skipped w))
                    (str (apply str (repeat (- (+ skipped w) cells) " ")) (apply str (next cs))))))))))

(def ^:private corpus
  ;; escapes for every code point that is invisible or looks like another
  ["hello" "日本 ok" "é" "é" "áb" "日́本" "café crème" "…" "— dash “quoted”"
   "Look around: 세션 목록 … 120 ms → 23 ms" "한글자 한글자" "가 jamo" "→ ← ↑ ↓"
   "👍" "👍🏽 ok" "👨‍👩‍👧 family" "🇰🇷🇯🇵" "🇰🇷🇯" "x️" "❤️ love"
   "a​b" "﻿bom" "\u0007bell" "tab\tstop" "\u0007́"
   "日本️語" "ok 日" "日日日日日" "αβγ δ" "Привет"])

(deftest non-ascii-text-measures-as-its-clusters-do
  (doseq [s corpus]
    (testing (pr-str s)
      (is (= (ref-width s) (text/width s)))
      (doseq [n (range 0 (+ 3 (ref-width s)))]
        (is (= (ref-truncate s n) (text/truncate s n)) (str "truncate " n))
        (is (= (ref-drop-cells s n) (text/drop-cells s n)) (str "drop-cells " n))
        (let [t (ref-truncate s n)]
          (is (= (str t (apply str (repeat (max 0 (- n (ref-width t))) " "))) (text/pad s n))
              (str "pad " n)))))))

(deftest a-string-with-no-joining-code-point-is-measured-without-clusters
  (let [simple #'text/simple-width]
    (is (= 6 (simple "한글자")) "Hangul, two cells each")
    (is (= 4 (simple "ok …")) "a typographic ellipsis is one")
    (is (= 2 (simple "👍")) "an emoji with nothing joined to it")
    (is (nil? (simple "é")) "a combining mark hands it to the clusters")
    (is (nil? (simple "👍🏽")) "so does a skin tone")
    (is (nil? (simple "a‍b")) "and a joiner")
    (is (nil? (simple "🇰🇷")) "and a regional indicator")))
