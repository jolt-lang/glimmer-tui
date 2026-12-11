# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

## [0.3.3] - 2026-12-05

### Changed

- ncurses' escape delay is now 10 ms unless `ESCDELAY` is set, so Esc and alt chords respond at once. (#30)
- Measuring and truncating text is faster, because strings with no combining marks, joiners or flags are walked code point by code point instead of through the cluster machinery.

### Fixed

- An empty `ESCDELAY` is treated as unset. ncurses ignores it and would have kept its 1000 ms delay.

## [0.3.2] - 2026-11-23

### Fixed

- `glimmer-tui.core` no longer warns about replacing `clojure.core/run!` on every load.

## [0.3.1] - 2026-11-23

### Changed

- glimmer is pinned to v0.2.1.

## [0.3.0] - 2026-11-23

### Added

- `:patch-props!` is implemented. A widget's `:sync-state` now sees only the props that changed since the last render, so an entry's buffer or a list's cursor is overwritten only when the app's value changes. A render with unchanged props touches nothing and causes no repaint.

### Changed

- glimmer is pinned to v0.2.0.

## [0.2.15] - 2026-11-12

### Changed

- glimmer is pinned to v0.1.8, which puts a widget gained after its siblings in slot order, including when a reused container's child changes tag.
- The README names jolt 0.8.0 as the minimum version, matching `:jolt/min-version` in `deps.edn`.

## [0.2.14] - 2026-10-20

### Added

- Modified keys are named instead of typed. `shift+right` and its relatives arrive as an event with `:mods`, whether the terminal reports them through terminfo or as `ESC [ 1 ; 2 C`. Key bindings compare modifiers exactly, so `"shift+right"` matches only the shifted arrow and `"right"` only the plain one.
- Modified function keys such as `shift+F1` and `shift+F5` are recognised.

### Fixed

- Shifted arrows no longer type stray characters into the focused field.
- A modified escape sequence the backend doesn't know is dropped instead of being read as alt+`[` followed by typed text.

## [0.2.13] - 2026-10-19

### Fixed

- A hidden cursor is now placed where the widget asks instead of being left where painting ended. Terminals that ignore `curs_set(0)` no longer show it on a border or status line. A widget's `:cursor` may return `[x y false]` to park the caret there hidden, and a caret is no longer parked outside its clipping rect. (#20)

## [0.2.12] - 2026-10-15

### Changed

- glimmer is pinned to v0.1.6. (#19)

## [0.2.11] - 2026-09-30

### Changed

- Maintenance release with no change to the library.

## [0.2.10] - 2026-10-01

### Changed

- glimmer is pinned to v0.1.4, where `swap!` on a ratom is atomic, so concurrent swaps no longer lose writes.

### Fixed

- Handling of a paste that stalls part way through.

## [0.2.9] - 2026-09-30

### Added

- `run!` and `attach!` take `:on-mouse`. It is called with every decoded mouse event before the loop acts, and a truthy return claims the event. (#15)
- Mouse events carry `:motion`, so a drag reads as a drag. Drag reporting is on, and a motion report no longer counts as a click. (#15)
- Tab and Shift-Tab go through the same dispatch as every other key, so a widget or an ancestor's `:on-key` can claim them. Only an unclaimed Tab moves focus. (#15)

### Fixed

- A multi-byte UTF-8 key or paste is decoded as the character it spells instead of one byte at a time. (#15)
- An entry ignores a `:keys` action it doesn't know instead of throwing.

## [0.2.8] - 2026-09-29

### Added

- `run!` takes `:on-error`, a function of the throwable and the phase. A throwing key handler, timer, queued re-render or paint no longer ends `ui/run`. Each queued thunk and each due timer is caught on its own, and a failed paint isn't presented, so the terminal stays on the last good frame. Without `:on-error` the fault escapes as before, and an `:on-error` that throws ends the loop. (#12)

## [0.2.7] - 2026-09-25

### Fixed

- The mouse wheel is read from SGR reports instead of ncurses, so wheel-up works on macOS and wheel-down is available at all. Mouse reporting uses modes 1000 and 1006.
- A report that ncurses 6 terminfo splits after `ESC [ <` (Linux, Homebrew) is read as a mouse event instead of being typed into the focused field.
- The horizontal wheel is no longer decoded as up and down, and extra buttons are no longer read as a wheel or a left click.

## [0.2.6] - 2026-09-24

### Fixed

- A caret now appears where it belongs. An empty entry shows it at the start of the field instead of after the placeholder, because `leaveok` is cleared while a caret is shown. (#7)
- The caret hides when its widget has scrolled out of a viewport instead of parking on a wrong row.
- A caret after the last character of a full or overflowing entry no longer sits one cell past the field's right edge.

## [0.2.5] - 2026-09-23

### Changed

- glimmer is pinned to v0.1.3, which makes `make-reaction` public. The `reaction` macro needs that on jolt 0.8.11.

### Fixed

- The test runner exited 0 on any failure, and a test namespace that failed to load counted as a clean run. It now exits non-zero and counts load failures.

## [0.2.4] - 2026-09-22

### Added

- Bracketed paste. A paste arrives as one `{:type :paste :text "..."}` event, dispatched to the focused widget and then its ancestors. An `:entry` inserts it at the caret with control characters flattened to spaces, or hands the text to its `:on-paste`. A pasted newline is no longer a Return. (#5)
- `:table` takes row and cell styles, so an app can derive presentation from row data.

### Changed

- The project is relicensed under MIT.
- The ffi/write call sites use jolt 0.8.0's argument order (value before offset), and `deps.edn` declares `:jolt/min-version "0.8.0"`.
- Measuring printable ASCII is faster, because a string of it is counted instead of split into clusters. A full screen of text went from 19.3 ms a frame to 1.7 ms. (#4)

### Fixed

- `isendwin` and `has_colors` are bound as bools. Before, `stop!` could skip `endwin` and leave the terminal in the alternate screen with mouse reporting on.

## [0.2.3] - 2026-08-24

### Fixed

- Content wider than a `:scroll` viewport no longer paints over the scrollbar column.

## [0.2.2] - 2026-08-24

### Added

- `:autofocus true` names the widget that should start with the focus, instead of the first one in tree order.

## [0.2.1] - 2026-08-24

### Fixed

- A `:scroll` gives up its rows before its siblings do, so a footer under a scrolling pane no longer disappears. Layout gives every node a `:natural` and a `:min` size, and a widget can set its own minimum through a `:min-size` hook.

## [0.2.0] - 2026-08-24

### Added

- Scrolling and overlays. Layout learns `:padding` (with CSS shorthand), `:scroll` and `:overlay`, and an overlay is laid out against the screen so a dialog can be written inside the component that owns it.
- Eight widgets: `:scroll`, `:listbox`, `:table`, `:progress`, `:spinner`, `:paginator`, `:help` and `:overlay`. They live in `glimmer-tui.widgets` and the namespaces under it.
- `after!`, `every!` and `cancel!` run a thunk on the loop thread, which is how a spinner or progress bar animates.
- Key routing. A key goes to the focused widget, then to its ancestors, and only what nobody wanted becomes a quit key. Changing focus scrolls the widget into view, a modal overlay restricts the focus ring to itself, the wheel scrolls what is under the pointer, and a click on a list or table selects the row under it.
- `glimmer-tui.keys` decodes ncurses codes into events and matches them against bindings written as `"ctrl+u"`, `"pgdn"`, `"shift+tab"` or `:page-up`.
- Colour can be a name, a 256-palette index, `"#ff6432"` or `[255 100 50]`. It is reduced to what the terminal has, so a hex prop still works on a 16-colour tty.
- `glimmer-tui.border` offers normal, rounded, thick, double, block, half-block, ascii and hidden border sets.
- The entry widget gets readline bindings, echo modes for passwords, a character limit and horizontal scrolling.
- `jolt showcase` shows the whole widget set on one screen.

### Changed

- Breaking: a spec's `:focusable?` is handed the node instead of its props, and `:key` is handed a decoded event and a context map instead of an integer.
- Text is measured in grapheme clusters. Combining marks, variation selectors, ZWJ sequences, flags and skin tones no longer shift what is drawn to their right, and truncating can't cut an emoji in half.
- A widget gets its own rect and a screen clipped to the visible part of it, so a partly visible node draws only the visible part.

## [0.1.1] - 2026-08-13

### Fixed

- Starting the UI in a terminal that can't host one is refused with an ordinary exception instead of ncurses exiting the process. `glimmer-tui.core/usable-terminal?` exposes the check.
- The check loads the terminfo entry with `setupterm` instead of trusting the name in `TERM`, so a bogus `TERM` reports unusable and the process survives.

## [0.1.0] - 2026-08-13

### Added

- The terminal backend for glimmer: a widget set, box layout, painting through ncursesw, and an event loop with keyboard focus and mouse support. Requiring `glimmer-tui.core` registers it, and components written against glimmer-gtk render as text without changes.
- Only the ncurses 6.0 API is bound, so nothing needs installing on macOS or Linux.
- Painting goes through a screen abstraction with an ncurses and an in-memory implementation, so layout, focus, entry editing and keyed reordering can be tested on rendered text without a tty.
