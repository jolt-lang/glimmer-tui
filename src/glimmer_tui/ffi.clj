(ns glimmer-tui.ffi
  "Raw C bindings for ncursesw, plus the three libc calls a terminal app needs.
  A thin defcfn layer — no logic. The screen implementation in
  glimmer-tui.curses is built on top of these.

  Only the ncurses 6.0 subset is bound, deliberately. macOS ships ncurses
  6.0.20150808 in the dyld shared cache, so binding nothing newer means the
  backend runs with no install at all on macOS and on every Linux that has
  libncursesw. The 6.1 extended-colour entry points (init_extended_pair,
  alloc_pair) are NOT bound: they are absent from Apple's build, and binding
  them would trade universal availability for colour pairs past 256, which a
  terminal UI does not need.

  One ABI detail worth knowing, verified against the ncurses headers:

    attr_t / chtype is `unsigned int` (32 bits) on macOS and Linux alike — the
    LP64 `unsigned long` variant in the header sits behind a disabled `#if 0`.
    So attributes marshal as :uint.

  No mouse entry point is bound. ncurses' mouse ABI differs by build (the
  per-button shift is 6 bits under mouse version 1, which is what stock macOS
  ships, and 5 under version 2; version 1 has no button 5 at all), so the wheel
  is read from SGR reports decoded in glimmer-tui.keys instead. See
  glimmer-tui.curses for the terminal modes that turn those reports on."
  (:require [jolt.ffi :as ffi]))

;; --- libc --------------------------------------------------------------------
;; A UTF-8 ctype locale must be set before initscr, or ncursesw renders
;; multibyte text as question marks.
;;
;; The LC_* constants differ between platforms: on macOS LC_ALL is 0 and
;; LC_CTYPE is 2; on glibc LC_CTYPE is 0 and LC_ALL is 6. Rather than detect the
;; platform, glimmer-tui.curses calls setlocale with BOTH 0 and 6 — category 0
;; is LC_ALL on macOS and LC_CTYPE on Linux, so one call does the necessary work
;; on either, and the other is a harmless no-op that returns NULL.
;; The return value is the resulting locale name, or NULL for an unknown
;; category — read as :pointer so a NULL return is just a null pointer rather
;; than an attempt to marshal one into a string.
(ffi/defcfn setlocale "setlocale" [:int :string] :pointer)

;; Whether a file descriptor is a terminal. initscr on a pipe prints
;; "Error opening terminal" and exits the PROCESS, taking the REPL with it, so
;; glimmer-tui.curses checks first and throws something catchable instead.
(ffi/defcfn isatty "isatty" [:int] :int)

;; Bytes straight onto a file descriptor, for the one thing ncurses has no entry
;; point for: the private mode that turns bracketed paste on and off (see
;; glimmer-tui.curses). Going through write(2) rather than an ncurses output
;; call keeps it unbuffered, which is what makes the disable reliable — a mode
;; still set after the process exits is left for the user's shell to trip over.
(ffi/defcfn write-fd "write" [:int :string :size_t] :ssize_t)

;; --- lifecycle ---------------------------------------------------------------
;; initscr returns stdscr, which is the only window this backend draws into:
;; layout is computed in jolt, so ncurses windows would buy nothing over one
;; full-screen buffer, and a single window keeps the diffing in doupdate.
(ffi/defcfn initscr  "initscr"  [] :pointer)
;; setupterm(term, filedes, errret) is the only way to ask ncurses "would
;; initscr work?" without risking the process: given a non-NULL errret it
;; RETURNS ERR for a missing terminfo entry, where initscr would print
;; "Error opening terminal" and exit. A NULL term means read $TERM.
(ffi/defcfn setupterm "setupterm" [:pointer :int :pointer] :int)
(ffi/defcfn endwin   "endwin"   [] :int)
;; isendwin and has_colors return NCURSES_BOOL, which is a one-byte `bool` — so
;; they bind as :bool, not :int. Read as an int, the upper three bytes are
;; whatever the call left in the register: isendwin answered "the screen is
;; already down" with a different large number every run, and stop! quietly
;; skipped endwin on a terminal it had just taken over.
(ffi/defcfn isendwin "isendwin" [] :bool)
;; raw rather than cbreak: raw also turns off ISIG, so ctrl-c arrives as key 3
;; instead of a SIGINT that would kill the process with the terminal still in
;; raw mode. The loop can then quit through its normal path and restore the tty.
(ffi/defcfn raw      "raw"      [] :int)
(ffi/defcfn cbreak   "cbreak"   [] :int)
(ffi/defcfn noecho   "noecho"   [] :int)
(ffi/defcfn nonl     "nonl"     [] :int)
(ffi/defcfn curs-set "curs_set" [:int] :int)
(ffi/defcfn flushinp "flushinp" [] :int)

;; --- window state ------------------------------------------------------------
(ffi/defcfn keypad   "keypad"   [:pointer :int] :int)
(ffi/defcfn notimeout "notimeout" [:pointer :int] :int)

;; set_escdelay caps how long wgetch waits, in milliseconds, for the bytes that
;; follow a lone ESC before giving up on an escape sequence. ncurses defaults to
;; 1000, which is a full second of latency on every plain Escape press.
(ffi/defcfn set-escdelay "set_escdelay" [:int] :void)
;; wtimeout sets how long wgetch blocks: the event loop uses a short timeout so
;; it can also drain work posted from other threads and notice a resize.
(ffi/defcfn wtimeout "wtimeout" [:pointer :int] :void)
(ffi/defcfn wgetch   "wgetch"   [:pointer] :int :blocking)
(ffi/defcfn getmaxx  "getmaxx"  [:pointer] :int)
(ffi/defcfn getmaxy  "getmaxy"  [:pointer] :int)
(ffi/defcfn leaveok  "leaveok"  [:pointer :int] :int)

;; --- drawing -----------------------------------------------------------------
(ffi/defcfn werase      "werase"      [:pointer] :int)
(ffi/defcfn wmove       "wmove"       [:pointer :int :int] :int)
;; waddnstr takes a byte count, and ncursesw decodes those bytes as UTF-8 once a
;; ctype locale is set — so painting never has to build cchar_t arrays.
(ffi/defcfn waddnstr    "waddnstr"    [:pointer :string :int] :int)
(ffi/defcfn mvwaddnstr  "mvwaddnstr"  [:pointer :int :int :string :int] :int)
;; wattrset takes attributes and the colour pair packed into one chtype: the
;; pair number occupies bits 8..15 (COLOR_PAIR(n) is n << NCURSES_ATTR_SHIFT).
(ffi/defcfn wattrset    "wattrset"    [:pointer :int] :int)
(ffi/defcfn wbkgd       "wbkgd"       [:pointer :uint] :int)
(ffi/defcfn mvwhline    "mvwhline"    [:pointer :int :int :uint :int] :int)
(ffi/defcfn mvwvline    "mvwvline"    [:pointer :int :int :uint :int] :int)
(ffi/defcfn wnoutrefresh "wnoutrefresh" [:pointer] :int)
(ffi/defcfn doupdate    "doupdate"    [] :int)

;; --- colour ------------------------------------------------------------------
(ffi/defcfn has-colors         "has_colors"         [] :bool)
(ffi/defcfn start-color        "start_color"        [] :int)
;; Maps colour -1 onto the terminal's own default foreground/background, which is
;; what keeps a glimmer UI transparent over the user's colour scheme.
(ffi/defcfn use-default-colors "use_default_colors" [] :int)
(ffi/defcfn init-pair          "init_pair"          [:int :int :int] :int)
;; How many colours the terminal actually claims. The COLORS global is a
;; variable rather than a function, and reading a library global through the FFI
;; is more trouble than asking terminfo the same question — which is what
;; ncurses does to set COLORS in the first place. Valid once initscr (or
;; setupterm) has run.
(ffi/defcfn tigetnum           "tigetnum"           [:string] :int)

;; --- constants ---------------------------------------------------------------
;; Attributes: NCURSES_BITS(1U, n) is 1 << (n + 8).
(def A-NORMAL    0)
(def A-STANDOUT  (bit-shift-left 1 16))
(def A-UNDERLINE (bit-shift-left 1 17))
(def A-REVERSE   (bit-shift-left 1 18))
(def A-BLINK     (bit-shift-left 1 19))
(def A-DIM       (bit-shift-left 1 20))
(def A-BOLD      (bit-shift-left 1 21))

(defn color-pair
  "Pack colour pair `n` into the chtype attribute word (COLOR_PAIR(n))."
  [n] (bit-shift-left n 8))

;; The eight terminfo colours, by ncurses index. -1 means \"whatever the terminal
;; was already using\", enabled by use_default_colors.
(def COLOR-DEFAULT -1)
(def COLOR-BLACK 0)
(def COLOR-RED 1)
(def COLOR-GREEN 2)
(def COLOR-YELLOW 3)
(def COLOR-BLUE 4)
(def COLOR-MAGENTA 5)
(def COLOR-CYAN 6)
(def COLOR-WHITE 7)

;; Key codes (octal in the header, decimal here).
(def KEY-DOWN 258)
(def KEY-UP 259)
(def KEY-LEFT 260)
(def KEY-RIGHT 261)
(def KEY-HOME 262)
(def KEY-BACKSPACE 263)
(def KEY-DC 330)
(def KEY-NPAGE 338)
(def KEY-PPAGE 339)
(def KEY-ENTER 343)
(def KEY-BTAB 353)
(def KEY-END 360)
(def KEY-MOUSE 409)
(def KEY-RESIZE 410)
(def ERR -1)

