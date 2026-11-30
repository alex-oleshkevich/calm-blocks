# Falling-blocks game for Android: plan

Working title: **Calm Blocks** (still replaceable; the name is open question 1 in Section 16; must not contain "Tetris" or "Tetrimino"; see Risks R1).
Status: plan, greenfield repo. Decisions so far: vanilla Kotlin, no monetization, no ads, no tracking.

**Scope.** **Core product first**: rules, Marathon, touch + controller, portrait + landscape, skins (light/dark), audio, haptics, settings. **Phase 2 (deferred, kept in this plan)**: extra modes (Section 4), achievements (Section 6), retention features (Section 5), Play Games Services. Sections marked *Phase 2* are not built in the core milestones.

Clickable screen prototype: `design/prototype/index.html`.

## 1. Decisions

| # | Decision | Why |
|---|----------|-----|
| D1 | Kotlin + Jetpack Compose, custom game loop, **no engine** | 2D grid game; Compose `Canvas` + AGSL shaders cover all graphics. Smallest APK, native Play Games / haptics / lifecycle, one language. |
| D2 | `:core` = pure Kotlin/JVM module, zero Android deps | Rules unit-tested on JVM in ms; deterministic replays; could later target desktop/iOS via KMP. |
| D3 | Fixed 60 Hz logic tick, input as per-tick commands | Determinism → replays, PB ghosts, daily-challenge fairness, reproducible bug reports. |
| D4 | Follow the modern Guideline rules (SRS, 7-bag, hold, ghost, lock delay) | What every competent player expects; well documented (tetris.wiki/Guideline). |
| D5 | *Phase 2:* offline-first; local achievements/stats are the source of truth, Play Games Services v2 mirrors them | Works without Google account; PGS adds free leaderboards. Core product ships without PGS. |
| D6 | No monetization, no analytics SDK | Play Data-safety form = "no data collected" (except PGS, Google-owned). |
| D7 | minSdk 26, targetSdk 36 | Play requires API 36 for new apps/updates since 2026-08-31. API 26 gives `VibrationEffect`, adaptive icons. AGSL needs 33 → fallback path. |
| D8 | Portrait **and** landscape are first-class; light and dark variants of every theme, following the system setting by default | Requested; phones get rotated, tablets/foldables/Chromebooks run landscape. |
| D9 | Minimal, friendly HUD: pause, score, level/lines, hold, next — nothing else on the game screen | Requested "not overloaded"; fine-tuning lives in Settings → Controls → Fine-tune movement. |
| D10 | Physical controllers are first-class (e.g. Retroid Pocket 6, Xbox/PS/8BitDo pads, keyboards): whole game, menus included, playable without touching the screen | Requested; also needed for Play's "controller supported" badge and the large-screen Tier 2 bar. |
| D11 | **Calm by default.** Feedback is quiet, brief and placed where the eye already is; emphasis only for moments that matter. No confetti, screen shake, particle bursts, flashing, idle animations or celebratory pop-ups. Haptics carry most of the "feel". | Requested: "not another Candy Crush". Calm also reads as professional and is kinder for long sessions. |
| D12 | **No onboarding.** The app opens straight to the main menu (Play, Settings). No tutorial, theme or sound setup before playing; the first game shows small contextual hints instead | Requested; players want to play, defaults must already be good. |

## 2. Architecture

```mermaid
flowchart LR
  Input[Touch / gamepad / keyboard] --> Cmd[Per-tick command queue]
  Cmd --> Core
  subgraph Core[":core (pure Kotlin)"]
    Game[Game state machine] --> Board
    Game --> Rot[SRS rotation + kicks]
    Game --> Rand[Seeded 7-bag]
    Game --> Score[Scoring / gravity / lock delay]
    Game --> Mode[Mode rules: goals, end conditions]
    Game --> Ev[Event stream]
  end
  Ev --> Fx[Renderer + feedback]
  Ev --> Audio[SoundPool SFX + music]
  Ev --> Haptics
  Ev --> Meta[Phase 2: achievements / XP / missions]
  Ev --> Store[(DataStore + JSON: settings, best score, saved run)]
  Meta --> PGS[Phase 2: Play Games Services v2]
```

### Modules / packages

```
:core
  model/      Piece, Rotation (0, R, 2, L), Board (10 × 40: rows 0–19 visible, 20–39 hidden), ActivePiece, RunConfig
  rules/      Srs (kick tables JLSTZ + I), Gravity (fixed-point table), LockDelay, Scoring, TSpinDetector
  random/     Xoshiro128** PRNG seeded via SplitMix64 (own impl: identical output everywhere), SevenBag (Fisher–Yates)
  game/       Game(tick(cmds): List<GameEvent>), GameState (serializable, canonical hash), Command
  mode/       Marathon (core). Phase 2: ModeRules interface lands with the 2nd mode (Sprint, Ultra, Zen, Daily, Dig, Puzzle, Master)
  replay/     Replay(header: formatVersion, rulesVersion, seed, RunConfig; commands: run-length per tick)
:app
  loop/       GameLoop (withFrameNanos + accumulator, resets on resume), GameViewModel (owns Game; survives recreation)
  render/     BoardRenderer, BlockSpriteCache, Feedback (fades, trail, labels; Section 8), Background (static gradient / AGSL)
  theme/      Skin, Palette, BlockStyle renderers, SkinRegistry (assets/skins/*.json), LocalSkin, Material3 scheme bridge
  input/      InputRouter (touch/keys/axes → normalized actions; dedupe; edge-trigger), GestureInput, KeyInput, Repeat (DAS/ARR in ticks)
  audio/      Sfx (SoundPool, packs), Music (Media3 ExoPlayer), AudioFocusPolicy, FeedbackSelector (placement outcome → one haptic, sound(s), label)
  meta/       Phase 2: Achievements, Progression (XP/unlocks), Missions, Streak, Stats
  data/       SettingsStore, ProfileStore (best score, saved run; kotlinx.serialization), ReplayStore
  pgs/        Phase 2: PlayGames (sign-in, unlock/increment, submitScore, show UIs)
  ui/         Core: Home, Game (+ Pause / Game over overlays, first-game hints), Settings (Graphics, Effects, Sound, Gameplay, Controls, Button mapping, How to play, About)
              Phase 2: ModeSelect, Stats, Achievements, Daily
```

### Game loop

- `withFrameNanos` per frame: add elapsed time to an accumulator, run fixed 60 Hz ticks while the accumulator holds ≥ 1 tick, at most 5 per frame; if time is still left after 5 ticks, **discard it** (the game slows down for that frame instead of spiralling).
- Input: actions are queued as they arrive; each tick drains the queue at its start. Input arriving during a catch-up burst lands in the first tick of the next frame.
- Works at 60/90/120 Hz displays; frames follow the display, logic stays 60 Hz.
- Pause, `ON_STOP` and any resume reset the frame timestamp and accumulator to 0, so the game never jumps ahead on return.
- Lifecycle `ON_PAUSE` → auto-pause; window focus loss lasting more than 300 ms → auto-pause. Saving: see Section 10 (checkpoint after every lock; a run the app restores on its own opens paused, Continue starts it live).

### Can vanilla Kotlin do the visuals? Yes:

| Effect | API |
|--------|-----|
| Flat blocks (no bevel, gradient or glow) | Pre-rendered per color/theme into `ImageBitmap` cache, `drawImage` (200 cells = trivial) |
| Line-clear fade, rows settling, lock brighten | Event-driven animations in renderer, `drawRect` with alpha |
| Hard-drop trail, labels beside the board | faded copies of the piece; Compose text with alpha animation |
| Skin backgrounds (Aurora Glass gradient) | one static linear gradient (ΔL ≤ 0.03, C ≤ 0.04); AGSL `RuntimeShader` (API 33+) only for static texture, no animation |
| UI transitions, menus, text | Compose animation APIs |

Budget: < 4 ms/frame on a low-end device (checked with Macrobenchmark).

### Libraries

Rule: platform/Jetpack first; a third-party library only where it saves real work. All licenses below are permissive (Apache 2.0 / MIT) and listed in-app via AboutLibraries.

| Need | Library | Notes |
|------|---------|-------|
| UI, layout, focus/D-pad navigation | Jetpack Compose (BOM), Material 3, `material3-adaptive` (window size classes), Navigation Compose | Compose focus system handles controller menus |
| Window bounds, folds | Jetpack WindowManager (`WindowMetricsCalculator`, `WindowInfoTracker`) | current window size, insets, hinge position |
| Launch screen | AndroidX `core-splashscreen` | system splash on API 31+, same look back to API 26 |
| State, async | Lifecycle/ViewModel, kotlinx.coroutines | |
| Save data | DataStore + kotlinx.serialization | settings + profile JSON |
| Sound effects | `SoundPool` (platform) | low latency, preloaded OGG |
| Music | Media3 ExoPlayer | gapless looping (`REPEAT_MODE_ONE`); track changes are a short volume fade done by us, not a built-in crossfade |
| Controllers | platform `KeyEvent` / `MotionEvent` / `InputManager.InputDeviceListener` | no library needed; AGDK Game Controller Library (Paddleboat) is C++-only, not for us |
| Haptics | platform `Vibrator` / `VibratorManager`, `InputDevice.vibratorManager` for controller rumble (API 31+) | |
| *Phase 2:* achievements, leaderboards | Play Games Services v2 (`play-services-games-v2`) | not in the core build |
| Glass blur (Aurora Glass skin) | Haze 2.x (Chris Banes) | Compose backdrop blur, native backdrops on Android |
| *Phase 2:* wallpaper skin | platform `dynamicLightColorScheme` / `dynamicDarkColorScheme` (API 31+) | |
| Open-source license screen | AboutLibraries (Mike Penz) | Gradle plugin collects licenses; ready Compose screen |
| Tests | kotlin.test/JUnit, Kotest property testing, Roborazzi (JVM screenshots), colormath (CIEDE2000 in skin guard tests), Macrobenchmark + Baseline Profile plugin | test-only, not shipped (except Baseline Profile) |
| Code style | Android Lint, ktlint via Spotless | |

Asset tools (not shipped): jsfxr / ChipTone (SFX), Bosca Ceoil / LMMS (music), Kenney.nl packs (CC0).

Build: package `com.alex.calmblocks`; compileSdk 37, targetSdk 36, minSdk 26; AGP 9.3.3, Kotlin 2.4.21, Compose BOM 2026.09.00.

Considered and not used: libGDX / KorGE / Godot (engine not needed, see D1), Lottie (APK size; Compose animation is enough), Konfetti (excluded by D11), Firebase/analytics/crash SDKs (D6: no data collection; Play Console's Android vitals gives crash reports without an SDK).

## 3. Game rules (contract for `:core`)

Follows the modern Guideline. Every number here is pinned by a `:core` test (Section 12). Time is counted in **ticks** (60 per second), never in wall-clock time.

**Board and coordinates**

- 10 columns × 40 rows: rows 0–19 visible, rows 20–39 hidden above. Origin (0, 0) is the bottom-left cell; x grows right, y grows **up** (same sign convention as the SRS kick tables on tetris.wiki/SRS).
- Spawn: rotation state 0 (flat side down), occupying rows 20–21; columns 3–5 for J, L, S, T, Z; 3–6 for I; 4–5 for O. If the cells one row below are free, the piece moves down one row on the spawn tick.

**Rotation**: SRS, states 0 → R → 2 → L. On rotate, try the 5 kick offsets of the JLSTZ or I table in order; the first that fits wins; none fits → `RotateBlocked`. O never kicks. 180° rotation is v1.1.

**Randomizer**: 7-bag. PRNG = xoshiro128** with its 128-bit state seeded from the 64-bit run seed via SplitMix64; bag shuffle = Fisher–Yates with unbiased bounded integers (rejection sampling). The game PRNG is used only for the bag. Anything cosmetic (sound variants) uses a separate, unseeded random source in `:app`.

**Queue and hold**: 5 upcoming pieces are always generated (the HUD shows 1–5 of them). Hold once per piece; a second hold before the piece locks → `HoldDenied`.

**Gravity**

- Level L gravity in rows per tick: `G(L) = 1 / (60 × (0.8 − (L−1) × 0.007)^(L−1))`, capped at 20 rows/tick (20G). The formula already passes 20 at level 19, so levels ≥ 19 are 20G.
- `G(L)` is stored as a precomputed Q16.16 fixed-point table (no floating point at runtime); each tick adds `G(L)` to a fixed-point fall accumulator and moves the piece down one row per whole unit while it fits.
- Soft drop: 20 × `G(L)` by default (setting: soft-drop speed, part of `RunConfig`), still capped at 20G; +1 point per row actually moved.
- Hard drop: drop to the lowest fitting row and lock in the same tick; +2 points per row.

**Lock delay**

- 30 ticks (500 ms). The timer counts down only on ticks where the piece is grounded (cannot move down). While the piece is in the air (it slid off a ledge or was kicked up) the timer is paused, not reset.
- A **successful** move or rotation while grounded restarts the timer at 30 and uses one reset. Failed moves and rotations do nothing. The timer does not count down on the tick it is restarted. O-piece rotation does nothing (no event, no reset).
- Reset cap: **15 per lowest-row interval**. Reaching a row **lower** than any it has reached before restarts the lock timer and refills the 15 resets; lifting the piece with a kick never refills it.
- With all 15 resets used, moves and rotations no longer restart the timer, and the piece locks on the first tick it is grounded.
- No entry delay: the next piece spawns at the start of the tick after the lock (see Order inside one tick).

**Levels and goal (Marathon)**

- Starting level S = 1–15 (Settings → Gameplay). Level = `max(S, 1 + floor(lines / 10))`.
- Goal: 150 lines → `GoalReached`, game ends. With Endless on, the game continues past 150 lines; level keeps rising by the same formula; gravity stays capped at 20G.

**Scoring** (points × the level **before** the placement's lines are counted, except drops)

| Placement | Points |
|-----------|--------|
| Single / Double / Triple / Quad | 100 / 300 / 500 / 800 |
| T-spin mini: no lines / single / double | 100 / 200 / 400 |
| T-spin: no lines / single / double / triple | 400 / 800 / 1200 / 1600 |
| Back-to-back | × 1.5 (rounded down) on the placement points when this clear and the previous clear are both "difficult" (a quad, or any T-spin with ≥ 1 line). Placements that clear no lines (including zero-line T-spins) do not break the chain; an easy clear (single/double/triple without T-spin) breaks it. |
| Combo | counter starts at −1; +1 for every placement that clears ≥ 1 line; reset to −1 by a placement that clears none. Bonus `50 × combo × level` when combo ≥ 1. |
| Perfect clear (board empty after the clear) | **added** to the clear points: single 800, double 1200, triple 1800, quad 2000, back-to-back quad 3200 (× level) |
| Soft / hard drop | 1 / 2 per row (not × level) |

**T-spin detection** (piece T, and its last successful **movement** was a rotation). A successful left/right move or a fall of ≥ 1 row (gravity, soft or hard drop) clears the rotation flag. Failed moves and a hard drop of 0 rows keep it.

- Look at the 4 diagonal corners of the T's 3×3 box; walls and floor count as occupied. Fewer than 3 occupied → no T-spin.
- ≥ 3 occupied and **both front corners** (the two on the side the T points to) occupied → T-spin.
- ≥ 3 occupied but only one front corner → T-spin mini, **unless** the rotation used the 5th kick test, which always counts as a full T-spin.

**Top out**: block out = the new piece's spawn cells overlap the stack. Lock out = the locking piece has all 4 cells in hidden rows (y ≥ 20), checked **before** line removal. Either one → `GameOver(reason)`.

**Order inside one tick** (each stage runs only while the run is live):

1. **Spawn** if there is no active piece (one locked on the previous tick); block-out check → `GameOver`.
2. **Input:** hold → rotate → horizontal moves → soft-drop flag → hard drop (a hard drop locks at once and skips to 4).
3. **Gravity**, then the lock timer.
4. **If a piece locked:** lock-out check (before any line is removed) → `GameOver`; otherwise line clear, scoring, level, then the 150-line goal check → `GoalReached`. No piece spawns in this tick.

**Events** (`:core` → `:app`): `PieceSpawned`, `Moved(dx, byGravity, soft)`, `MoveBlocked`, `Rotated(dir, kickIndex)`, `RotateBlocked`, `Held`, `HoldDenied`, `HardDropped(rows)`, `Placed(outcome)`, `LevelUp(level)`, `DangerChanged(inDanger)`, `GameOver(reason)`, `GoalReached`. `Placed.outcome` holds everything about one lock: cells, hard-drop rows (0 = no hard drop), cleared row indices and their cells (for the fade overlay), lines, T-spin kind, back-to-back, combo, perfect clear, points, level before and after. Many events are silent on purpose.

**Determinism and replays**: a replay header holds `formatVersion`, `rulesVersion`, the 64-bit seed and the full `RunConfig` (mode, starting level, endless, and movement tuning: auto-repeat delay, repeat speed, soft-drop speed). `RunConfig` is fixed when a run starts, so changes to movement settings apply from the next game. Commands are stored per tick in the order above. `GameState` has a canonical serialization; its SHA-256 is the state hash used by golden tests. Display-only settings (ghost, next-count, skin) are not part of the run.

## 4. Game modes — *Phase 2 except Marathon*

Core product ships **Marathon only** (150 lines, endless toggle in Settings). Everything below except Marathon is deferred.

| Mode | Goal / end | Ranked by | Release |
|------|-----------|-----------|---------|
| Marathon | 150 lines or endless toggle | score | **core** |
| Sprint 40L | clear 40 lines | time | Phase 2 |
| Ultra | 2 minutes | score | Phase 2 |
| Zen | no top-out (bottom rows vanish), no timer, chill music | — (lines stat only) | Phase 2 |
| Daily Challenge | seeded ruleset of the day (Sprint/Ultra/Dig + modifier: no hold, 3 previews, high gravity…); 1 ranked attempt, unlimited practice | per mode | Phase 2 |
| Dig (cheese) | clear 10/100 garbage rows | time | v1.1 |
| Puzzles | authored boards + goal (perfect clear in N, T-spin triple, ≤N pieces) | stars 1–3 | v1.1 |
| Master | instant (20G) gravity from start, short lock delay | lines/grade | v1.1 |

Daily seed = hash(date in `America/Los_Angeles`) so it rolls over with PGS daily leaderboards (they reset at PT midnight).

## 5. Things that keep players coming back — *Phase 2*

Core product keeps only what is part of the game itself: **game feel** (item 8) and a **local best score** on Home and Game over. The rest is deferred.

1. **Daily challenge + streak** — one new seeded run per day; streak counter with 1 free "freeze" per week; same board for everyone → daily leaderboard.
2. **Weekly missions** — 3 seeded per week ("5 T-spins", "Sprint < 1:30", "reach level 12 in Marathon"); reward XP.
3. **Player level (XP)** — XP from lines, specials, missions. Every level unlocks a cosmetic: block skin, board theme, music track, sound pack. Cosmetic only, never gameplay.
4. **Mode mastery medals** — bronze/silver/gold/platinum thresholds per mode (Sprint 2:00 / 1:30 / 1:00 / 0:45; Ultra 30k/60k/100k/150k; Marathon level 5/10/15/150 lines without hold).
5. **Personal-best ghost & pace** — Sprint shows live ± split vs PB; PB replay saved and watchable.
6. **Achievements** (Section 6) — local + PGS.
7. **Stats** — pieces/sec, keys/piece, finesse faults, clear-type breakdown, history chart per mode.
8. **Feel** — calm feedback per Section 8 Feedback (subtle visuals + haptics + sound); no banners, shake or escalating spectacle.
9. **Leaderboards** (PGS) — per mode + daily; friends view comes free with PGS.
10. **Training** — interactive tutorial (moving, rotating, hold, T-spin setup), finesse hints toggle.

## 6. Achievements — *Phase 2* (PGS needs ≥ 5 to publish; total points ≤ 1000)

| Id | Name | Condition | Type |
|----|------|-----------|------|
| first_game | First Steps | finish any game | standard |
| lines_100 / 1k / 10k | Line Worker / Demolition / Ten Thousand | total lines | incremental |
| quad_1 / quad_100 | Quad / Quad Squad | 4-line clears | standard / incremental |
| tspin_1 | Twist | any T-spin clear | standard |
| tspin_triple | Triple Twist | T-spin triple | standard |
| combo_5 / combo_10 | Chain Reaction / Overdrive | combo reached | standard |
| b2b_5 | Unbroken | 5 back-to-back chain | standard |
| perfect_clear | Clean Slate | perfect clear | standard |
| pps_3 | Speed Demon | ≥ 3.0 pieces/sec over a full Sprint | standard |
| marathon_10 / marathon_150 | Marathon Runner / Finisher | level 10 / 150 lines | standard |
| sprint_120 / sprint_60 | Sprinter / Lightning | Sprint under 2:00 / 1:00 | standard |
| ultra_50k | Ultra Scorer | 50,000 in Ultra | standard |
| daily_1 / streak_7 / streak_30 | Daily Driver / Week Warrior / Month of Dailies | dailies | standard / incremental |
| no_hold_sprint | No Hold Barred | finish Sprint without hold | hidden |
| close_call | Close Call | clear lines with stack in top 2 rows and survive 10 more pieces | hidden |
| zen_30 | Zen Master | 30 min in one Zen session | hidden |

Evaluated in `:app/meta` from `GameEvent`s + end-of-game summary; unlocked locally first, queued to PGS when signed in (retry on next launch).

## 7. Controls

- **Gestures only, every orientation.** No on-screen control buttons. Only the first finger on the screen counts, and one stroke is one gesture, decided by whichever threshold it crosses first:
  - **Tap** (moves < 8 dp, lifted within 200 ms): rotates clockwise, anywhere on the game area. A tap on the Hold label or Hold piece holds instead.
  - **Double tap in the bottom third** of the game area: hard drop. A tap in the bottom third waits 220 ms for a second tap; if none comes, it rotates.
  - **Horizontal swipe** (first crosses 24 dp sideways, the sensitivity step): moves one cell per step; the stroke stays a horizontal drag until the finger lifts and never becomes a drop.
  - **Slow downward drag** (first crosses 16 dp downward): pushes down one row per sensitivity step while the finger moves, +1 point per row. It never locks the piece by itself and stops when a new piece spawns.
  - **Fast downward swipe = hard drop**, only when the release speed is ≥ 1500 dp/s, travel ≥ 48 dp, direction within 30° of vertical, and the stroke started on the current piece. Otherwise it is a slow drag.
  - **Upward flick** (first crosses 16 dp upward, lifted faster than 1200 dp/s): hold. A slow upward stroke does nothing.
  - `ACTION_CANCEL` ends the stroke with no action.
- **Landscape uses the same gestures.** The side zones beside the board hold only the Hold and Next columns; no buttons appear there.
- **Controllers + keyboard:** see below; all inputs feed the same command queue.
- Haptics: see Section 8 **Feedback** (haptic vocabulary per event); controller rumble only for the few big moments.

### Controllers (Retroid Pocket 6 and others)

Reference device: **Retroid Pocket 6**: 5.5" AMOLED 1080p @ 120 Hz (16:9, landscape), Android 13, Snapdragon 8 Gen 2, D-pad, 2 hall sticks, analog L2/R2; sold in "D-pad on top" and "stick on top" variants. Android 13 is fine for minSdk 26. 120 Hz is handled by the fixed-tick loop.

| Input | Gameplay | Menus |
|-------|----------|-------|
| D-pad ◀ ▶ (or left stick) | move; auto-repeat by the game | move focus |
| D-pad ▼ | soft drop | move focus |
| D-pad ▲ | hard drop (default binding; the **Hard drop on D-pad up** setting, on by default, removes only this default binding; off avoids accidental drops) | move focus |
| North button | hard drop (always, so turning D-pad ▲ off never loses hard drop) | — |
| East button | rotate clockwise | **Confirm** if OK = Right, otherwise **Back** |
| South button | rotate counter-clockwise | **Confirm** if OK = Bottom (default), otherwise **Back** |
| West button, L1 / R1 | hold | L1 / R1: previous / next section |
| Start | pause / resume | — |
| Select | restart (hold 1 s) | — |
| System Back (gesture or button) | pause | back |

Gameplay buttons are bound by **position**, so the game feels the same whatever the labels say; Confirm and Back are two separate actions derived from the OK-button setting, and the first-game hint and the charts are drawn from that mapping. Rotate 180° (v1.1) has no default button.

**Keyboard** (defaults; remappable in Button mapping › Keyboard):

| Key | Gameplay | Menus |
|-----|----------|-------|
| ← / → | move | move focus |
| ↓ | soft drop | move focus |
| Space | hard drop | confirm |
| ↑ or X | rotate clockwise | move focus (↑) |
| Z or Ctrl | rotate counter-clockwise | — |
| C or Shift | hold | — |
| Esc or P | pause | back (Esc) |
| Enter | — | confirm |

**Input rules** (all sources):

- Rotate, hold, hard drop, pause and restart fire **once per press** (edge-triggered); OS key repeats (`repeatCount > 0`) are ignored.
- Direction repeat (auto-repeat delay and speed) is owned by the game, counted in ticks.
- A direction is held while **any** source holds it (D-pad keys, hat axis, stick); pads that report one press as both a key and an axis count once. The most recently pressed of left/right wins.
- All held input is cleared on pause, window focus loss, `ACTION_CANCEL`, controller disconnect and backgrounding, so nothing stays stuck.
- **Reading input:** `onKeyDown/onKeyUp` for buttons; `onGenericMotionEvent` for `AXIS_HAT_X/Y` (pads that report the D-pad as an axis), left stick `AXIS_X/Y` turned into digital directions (press at 0.5, release at 0.35 to avoid jitter), triggers `AXIS_LTRIGGER/RTRIGGER` as buttons (> 0.5). **System Back** goes through `OnBackPressedDispatcher` (Compose `BackHandler`), never key callbacks: with target SDK 36 on Android 16, `KEYCODE_BACK` is no longer delivered to the app's key handlers.
- **Layout swap:** Retroid has a system "Controller Style" (Xbox vs Nintendo) that changes which keycode the face buttons report. So: Settings → Controls → Button mapping → "OK button: Bottom / Right" (sets Confirm and Back together) + full remap + per-device profile keyed by `InputDevice.descriptor`.
- **Per-orientation maps:** every controller profile and the keyboard keep a portrait map and a landscape map; the landscape map starts as a copy of the portrait overrides. Maps store **overrides only**: an action whose keys equal its full default set stores nothing, so defaults are never copied into storage. Remapping covers controller and keyboard buttons only, never touch. The Button mapping page has Controller / Keyboard and Portrait / Landscape selectors, plus a "Same as portrait" switch.
- **Bindable sticks:** L3, R3 and the eight stick directions (left and right stick, each ←, →, ↑, ↓) can be bound to any action. Press threshold 0.5, release 0.35. Defaults: left stick ← / → moves the piece, left stick ↓ soft-drops; left stick ↑ and the whole right stick are unbound. Capture prompt: "Press a button or move a stick…".
- **Hot-plug and auto-switch:** `InputDeviceListener` picks up connects/disconnects without a restart. The last-used input decides the UI: controller input switches the first-game hint to button glyphs; touching the screen brings the touch hint back. Disconnect during play → auto-pause.
- **Menus without touch:** every screen sets initial focus (`FocusRequester`); visible focus ring in every skin (skin accent color); dialogs closable with Back; gameplay input blocked while a menu is open.
- **Button glyphs:** generic glyphs drawn in code (face-button position + letter, L/R, Start), used by the first-game hint and the charts; no Xbox/PlayStation/Nintendo logos.
- **Charts and labels:** the Button mapping and How to play charts list the active binding of each action, read from the current map; an action with no key or button reads "Not set". Rotate clockwise is labelled "Rotate right" and rotate counter-clockwise "Rotate left". Menus and dialogs show no button-hint rows and no hint bar.
- **Manifest:** `<uses-feature android:name="android.hardware.gamepad" android:required="false"/>` (Play "controller supported" tag); `keyboard|keyboardHidden|navigation` in `configChanges` so plugging a pad in doesn't recreate the Activity.
- **Tests:** instrumentation tests inject `KeyEvent`s/`MotionEvent`s for mapping, OK/Back swap, dedupe of key + axis, stuck-input clearing and focus order (Section 12); manual pass on a Retroid Pocket 6 and one Bluetooth pad.

## 8. UI & visual direction

Mockups: `design/directions/*.png` (game screen, portrait/landscape × light/dark), generated by `python3 design/directions/gen.py`.

| # | Direction | Feel | Block style |
|---|-----------|------|-------------|
| 1 | Matte Slate (default) | calm, matte, borderless | flat cells with gaps; surfaces by tone only, zero strokes; cool slate, one accent |
| 2 | Neon Minimal | focused, crisp | flat cells, 1.5dp outline on pieces only; no glow; dark cool background, one cyan accent |
| 3 | Pocket LCD | retro, colour-free | neutral grey surfaces, no green; one ink for all pieces; light: background `#b5b8af`, board `#aeb1a8`, ink `#2a2c29`; dark: background `#191b19`; cells are old brick-game LCD pixels: thin square frame + solid inner square, no marks; no scanlines or texture |
| 4 | Aurora Glass | soft, premium | frosted panels over one static two-stop gradient (light: pale lavender-to-mint gradient with frosted white panels); opaque board; no blobs or moving light |
| 5 | High Contrast | accessibility | near-black surfaces, light-grey text (never pure white), pieces at the chroma cap, plain flat cells |
| 6 | Mono | quiet, single-colour | all pieces one neutral grey (light + dark); flat cells, no marks; one accent |

Core product: all 6 skins are selectable from the start; Matte Slate (dark) is the default. Phase 2 turns the other five into **unlockable skins** (player-level rewards, Section 5.3).

**Colour is binding per `design/COLOR_RESEARCH.md`.** Every palette, surface and ghost value follows that file: near-black surfaces (never `#000`), no pure white text, piece chroma ≤ 0.105 OKLCH, no glow, bloom or blur halos on cells or text, flat cells separated by gaps, surfaces told apart by tone and spacing, strokes limited to the board's tinted frame colour (board frame and menu panels) and focus rings, and one accent per skin. If this plan and that file disagree on a colour value, that file wins.

**Cells are plain.** Flat colour, no patterns, textures or marks; cells stay square in every skin (Pocket LCD's thin frame is its only cell detail). Soft radii apply to buttons (10 dp) and panels (12 dp) only.

### Theming model

The game is themed end to end: game board, menus, sounds and music all come from the active skin. The mockup generator already works this way: one layout, 6 skins × light/dark, differing only in data plus one block-drawing function each.

```kotlin
data class Palette(
    val bg: Color, val board: Color, val grid: Color, val panel: Color,
    val text: Color, val muted: Color, val accent: Color,
    val pieces: Map<Piece, Color>,          // 7 colors, checked for distinguishability
)
enum class BlockStyle { Flat, Neon, Lcd, Glass }      // one renderer each
enum class GridStyle { None, Dots, Lines }
enum class Backdrop { Solid, Gradient }                      // all static
data class Skin(
    val id: String, val light: Palette, val dark: Palette,
    val block: BlockStyle, val grid: GridStyle, val backdrop: Backdrop,
    val cornerRadius: Dp, val font: FontId, val sounds: SoundPackId, val music: List<TrackId>,
)
val LocalSkin = staticCompositionLocalOf<Skin> { error("no skin") }
```

- **Skins are data**: `assets/skins/*.json`. A new skin that reuses an existing block style needs no code; a new block style is one new renderer.
- **Menus follow the skin**: the palette maps onto a Material 3 `ColorScheme` + typography, so Home/Settings/Results change with the board.
- **Light/dark**: `Palette` per mode; mode from System/Light/Dark setting.
- **Mix and match** (Phase 2; becomes the cosmetic unlock categories): block style, palette, backdrop, sound pack and music equipped separately; a "skin" is a preset of all five. Core product: pick a skin + sound pack.
- **Live switch**: changing skin rebuilds only the block sprite cache (7 pieces × a few sizes; expected to take milliseconds, unmeasured), so it works from Settings → Graphics, including when opened from Pause.
- *Phase 2:* **Wallpaper skin** (Android 12+): palette from Material You dynamic color; piece colors generated as 7 hues around the wallpaper accent, then the distinguishability check runs.
- *Phase 2:* **Seasonal skins**: shipped in the APK, unlocked by date window (Halloween, Winter, Lunar New Year).
- **Guards** (unit-tested for every skin × mode): text/background contrast ≥ 4.5:1; every pair of piece colors differs by ΔE ≥ 18 (CIEDE2000) in normal vision and ≥ 6.5 under simulated protan/deutan/tritan, except Pocket LCD and Mono, which use one ink for all pieces (the seven shapes carry the difference); piece chroma ≤ 0.105 OKLCH; ghost visible on board. Colour-blind help is the same palette rule plus shapes that differ; there is no pattern overlay.

### Feedback (visual, haptic, sound)

Principle (D11): **calm, in the right place, at the right moment.** Bigger moments get a slightly stronger version of the same thing, not a different kind of spectacle. Feedback is cosmetic: it never delays or alters the game (input stays instant, replays stay deterministic).

**Rendering contract.** The renderer always draws the **current** logical board and active piece. Cleared rows are drawn as a translucent overlay at their old position (cells taken from `Placed.outcome`), fading out on top of the already-updated board; they have no collision meaning. A new clear replaces any overlay still fading.

**One placement, one response.** All feedback for a lock is chosen once from `Placed.outcome` by `FeedbackSelector`:

- **Haptic:** exactly one event, the highest of: perfect clear > quad > T-spin with lines > clear 3/2/1 > hard drop (`hardDropRows > 0`) > lock. Clears play the line-clear pattern (see Haptics). A zero-line T-spin uses the hard-drop or lock haptic.
- **Main sound:** exactly one, the highest of: `perfect_clear` > `clear_4` > `clear_3/2/1` (a T-spin with lines uses the clear sound for its line count) > `twist` (zero-line T-spin) > `hard_drop` > `lock`.
- **Accent sound:** at most one, in this priority: level-up > back-to-back > twist (T-spin with lines). Combo has no accent of its own; combo steps pitch the clear sound instead (see Audio).
- **Label:** at most one beside the board. "All clear" wins outright. Otherwise "Quad" or "Twist"; during a back-to-back chain it reads "Quad · B2B ×n" or "Twist · B2B ×n" (n counts the chain including the opener); otherwise "n combo".
- Level up in the same placement only changes the HUD level number.
- These lists are the only authority; the SFX table in Section 9 lists the assets and does not decide priority.

| Event | Visual (on the board / HUD only) | Haptic | Sound |
|-------|----------------------------------|--------|-------|
| Move, rotate | none (the move itself is the feedback) | none | quiet `move` / `rotate` |
| Hard drop | 120 ms faint trail, at most 4 rows, in the piece's own columns and colour (≤ 30 % opacity); landing settle: the stack sinks 1 dp and springs back over 80 ms | `CLICK` 0.5 | `hard_drop` |
| Lock | locked cells brighten for 60 ms, using each cell's own shape and the skin's tones | `LOW_TICK` 0.4 | `lock` |
| Hold | piece fades into the Hold box (150 ms); a swap cross-fades the held piece; the Next queue slides in 100 ms, 8 dp as a piece is taken | `TICK` 0.3 | `hold` |
| Clear 1–3 lines | cleared rows fade out from the centre outward as an overlay (150 ms); rows above a clear slide down over 120 ms (stack drop); the logic board is already final | line-clear pattern: 1 line `TICK`, 2 `CLICK`, 3 `HEAVY_CLICK` + `TICK` | `clear_n` |
| Clear 4 lines | row sweep: cleared rows fade out from the centre outward over 250 ms; stack drop as above; small "Quad" label beside the board, fades after 1 s | line-clear pattern: `THUD` + `CLICK` + `TICK` | `clear_4` |
| T-spin | small "Twist" label beside the board, 1 s | `TICK` ×2, 0.6 | `twist` |
| Back-to-back, combo | back-to-back count joins the label beside the board ("Quad · B2B ×n"); combo shows as "n combo"; no motion | none (combo heard as rising pitch) | `b2b`; combo steps pitch the clear sound |
| Perfect clear | empty board takes a soft board-tone tint for 400 ms; "All clear" label | `SLOW_RISE` → `CLICK` | warm chord |
| Level up | level number in the HUD fades to the accent color and back; the board border blends to the accent colour and back over 600 ms (danger wins over it) | `LOW_TICK` 0.6 | soft chime |
| Danger (stack within 4 rows of top) | static soft tint on the board edge while in danger; no pulsing | optional heartbeat (Settings → Effects → Vibration group, off by default, hidden when Vibration is Off): soft double tick (scale 0.35, then 0.25 after 120 ms) every 2 s while in danger; resets on pause, game over and when danger ends | none in core (Phase 2: muffled music) |
| Game over | stack fades to grey (600 ms) using each cell's own shape and the skin's grey tones; framed result sheet fades in and ignores input (incl. Back) for ~650 ms | `QUICK_FALL` 0.6 | `game_over` |
| New best | "New best" label on the result card; nothing else | `SLOW_RISE` 0.5 | short gentle motif |
| Menus | standard transitions ≤ 200 ms (fade / slide); no idle animation | system touch haptic on menu taps (follows the system Touch feedback setting; off when Vibration is Off) | `ui_*` (quiet) |

Not used anywhere: confetti, particle bursts, screen shake, slow-motion, flashing, pulsing glows, full-screen banners, idle background animation. Skins differ by block style and palette, not by extra motion.

**Haptics**

| Layer | API | Notes |
|-------|-----|-------|
| Menus / buttons | `View.performHapticFeedback(HapticFeedbackConstants.*)` | respects the system "touch feedback" setting |
| Gameplay, API 30+ compositions | `VibrationEffect.startComposition()` with the primitives chosen at start: a primitive counts only if `Vibrator.arePrimitivesSupported()` is true and, on API 31+, its `getPrimitiveDurations()` value is > 0. Missing primitives are substituted (see below) | crisp on devices with good actuators (LRA); Retroid Pocket 6 reports TICK as 0 ms |
| Gameplay, fallback | when the event has no usable composition: amplitude waveform (`VibrationEffect.createWaveform`, API 26+) if `hasAmplitudeControl()`; otherwise predefined `createPredefined(EFFECT_TICK / EFFECT_CLICK / EFFECT_HEAVY_CLICK)` (API 29+). Order: compositions, then amplitude waveforms, then predefined effects | below API 26 or no vibrator: no gameplay haptics |
| Controller rumble | `InputDevice.vibratorManager` (API 31) | only 3+ line clears (mirroring the line-clear pattern), perfect clear, game over; ≤ 120 ms, ≤ 50 % amplitude; offered only when the pad reports `hasAmplitudeControl()`, otherwise hidden |

- Manifest: `<uses-permission android:name="android.permission.VIBRATE"/>` (normal permission, no prompt).
- Gameplay vibrations use `VibrationAttributes.USAGE_MEDIA` on API 33+ and `AudioAttributes.USAGE_GAME` on API 26–32, not touch usage: handhelds such as the Retroid ship with system Touch feedback intensity set to OFF, which would silence touch-usage haptics.
- **Primitive substitution** (missing, or 0 ms): TICK → LOW_TICK, then CLICK ×0.6; LOW_TICK → TICK, then CLICK ×0.5; THUD → CLICK; CLICK → THUD ×0.8. `HEAVY_CLICK`, `QUICK_FALL` and `SLOW_RISE` have no row: when unsupported, the event falls to the waveform or predefined fallback.
- One haptic event per placement (see above), and at most one event per 60 ms overall; a line-clear pattern is one event and its parts are not subject to that gap; auto-repeat movement never vibrates.
- Settings → Effects: **Vibration: Off / Light / Normal**, **Vibrate on line clear** (on), **Streaks vibrate stronger** (on) and **Controller rumble**. Normal = the table above; Light = scale × 0.6 on compositions and waveforms (amplitude × 0.6), or on the predefined path one step weaker (heavy click → click → tick).
- **Line-clear pattern** (Vibrate on line clear on; off = clears use the hard-drop or lock haptic): 1 line `TICK`; 2 lines `CLICK`; 3 lines `HEAVY_CLICK` then `TICK`; 4 lines `THUD`, `CLICK`, `TICK`; perfect clear = the 4-line pattern at full scale, led by the `SLOW_RISE` of its table row, the strongest haptic in the game.
- **Streak boost** (Streaks vibrate stronger on): every combo step and every back-to-back step raises the clear pattern's primitive scale by 15 % (capped at 1.0). From streak 2 on, one extra `TICK` per further step follows the pattern. The whole pattern, extra ticks included, stays ≤ 250 ms; extra ticks are dropped first when it would exceed that.
- On the predefined path (API 29–30 or unsupported primitives) the same pattern uses `EFFECT_TICK` / `EFFECT_CLICK` / `EFFECT_HEAVY_CLICK`; 4 lines = heavy click, click, tick.
- **Controller rumble** mirrors 3+ line clears with the same caps as its table row (≤ 120 ms, ≤ 50 % amplitude).
- Tested by feel on a Pixel-class phone, a Samsung, the Retroid Pocket 6 (motor type unknown) and a low-end phone; any device where it feels buzzy gets the predefined fallback or off.

**Settings → Effects → Animations: Standard / Reduced.** Reduced (also forced by the system "Remove animations" setting) keeps only state changes: no trails, fades become instant. Every calm effect in Section 8 (landing settle, row sweep, stack drop, Next slide-in, Hold cross-fade, level-up border) is instant or skipped. Photosensitivity: nothing flashes; light changes stay under 3 per second (WCAG 2.3.1).

Layout rules:

- **Portrait** (≈ 360×780 dp): top bar (pause · score · level/lines) → Hold + Next row → board fills the rest (≈ 24 dp/cell). Hold is left-aligned to the board's left edge and Next right-aligned to its right edge; both are flat (no tile background). Status bar visible, edge-to-edge.
- **Landscape / square** (≈ 780×360 dp phone, Retroid Pocket 6, 1:1 and 4:3 foldables, tablets): board centered at full height; Hold column left of the board, Next column right of it, tops aligned with the board's top, both flat; score/level/lines left of it; no on-screen controls; immersive (system bars hidden) while playing, bars return on pause.
- Layout choice by aspect ratio of the **current window** (Jetpack WindowManager `WindowMetricsCalculator`, minus system-bar and cutout insets), not the physical display or device type: height/width ≥ 1.4 → portrait layout, otherwise side layout. Cell size capped at 36 dp, content centered. On a separating hinge (`WindowInfoTracker`), the board stays entirely on one side.
- Rotation, fold/unfold, density change and multi-window resize keep the run: the `Game` lives in `GameViewModel` (survives any Activity recreation); the Activity declares `configChanges="orientation|screenSize|screenLayout|smallestScreenSize|density|keyboard|keyboardHidden|navigation"` to avoid a recreate hitch. Layout, sprite cache and touch coordinates are recomputed from the new window bounds on every change.
- Edge-to-edge with window insets (enforced for targetSdk ≥ 35); controls kept out of gesture-nav and cutout areas.
- Theme mode: System / Light / Dark in Settings; each skin defines both palettes.
- Next queue shows **1** piece by default (Settings: 1–5). Hold and Next are flat (no tile background), not boxes, aligned to the board's edges. No other HUD elements; T-spin, quad, back-to-back and combo appear as one short label beside the board (see Feedback).
- **Board frame:** no fill; a thin 1.25 dp border in the skin accent at ~32% alpha (Pocket LCD: mid tone; High Contrast: solid line). This frame colour is also the stroke colour for menu panels (see Menus).
- Menus: see **Menus** and **Screen map** below.

### Menus

Menus are game-like: they use the game's own language (cells, gaps, piece pictograms and the board's tinted frame). No decoration beyond that.

- **Panels** are framed with the board's tinted frame colour and have no fill, except Aurora Glass, where frosted panels are the fill. Frames and focus rings are the only strokes. Corner radius 12 dp.
- **Settings home** is a grid of framed tiles, each with a piece pictogram: Graphics O, Effects T, Sound I, Gameplay L, Controls S, How to play J, About Z. Two columns in portrait, three in the side layout.
- **Controls on a page**: two-cell switches; 10-cell sliders (tap, drag or arrow keys; filled cells show the value); cell steppers (- value +); segments for three-way choices (Off / Light / Normal).
- **Buttons** are chunky: 64 dp tall (56 dp in the side layout), text label only. The primary button is filled with the accent; others are framed. Corner radius 10 dp.
- **Pause and Game over** are framed sheets over the board. Game over shows its stats in framed stat slots (score, level, lines).
- **Home** is described under **Screen map** below: cell logo, best-score badge, static cell stack.
- No idle motion; transitions ≤ 200 ms.

### Screen map

```mermaid
flowchart LR
  Launch[App start<br/>system splash: icon only] --> Home
  Home -->|Play / Continue| Game
  Home --> Settings
  Game -->|pause| Pause
  Pause -->|Resume| Game
  Pause --> Settings
  Pause -->|Restart| Game
  Pause -->|Save & exit| Home
  Game -->|top out / 150 lines| Over[Game over]
  Over -->|Play again| Game
  Over --> Home
  Settings --> Graphics & Effects & Sound & Gameplay & Controls & Help[How to play] & About
  Controls --> Mapping[Button mapping]
```

**Start.** No custom splash or onboarding (D12). AndroidX `core-splashscreen` shows the app icon on a static light/dark background (day/night resources, independent of the skin) only while the app loads; the selected skin is applied once Home is ready.

**Pause.** Resume, Settings, Restart, Save & exit, in that order, as buttons on a framed sheet (see Menus). No quick toggles on this screen (skin, ghost, sound and the rest live in Settings). Restart is never placed directly next to Resume. The sheet ignores input for 350 ms after it appears.

**Confirm keys (Pause and Game over).** Space, Enter, gamepad A and D-pad centre activate the focused button, only on a key-down that arrives after the sheet's input guard (350 ms on Pause, ~650 ms on Game over). Keys carried over from play are ignored. With a key or pad, focus starts on the first button.

**Home** has two things:

- **Play** (big, primary). When a run is saved it becomes **Continue** with "Level 7 · 12,480" under it, and a quiet **New game** text button appears below.
- **Settings**.
- The **big cell logo** and ExtraBold title, plus a framed **best-score badge**. A static decorative cell stack sits at the bottom (no animation). Nothing else.

**No countdown.** Play, Continue, New game, Restart, Resume and Play again start the game immediately; the first piece appears on the first tick. There is no "Get ready" screen.

**First game hints.** During the very first game, a small hint sits under the board, matching the active controls: gestures ("Drag to move · Tap to rotate · Flick to drop") or controller (button glyphs). It fades out after the player has moved, rotated and dropped once each. It never covers the board and never comes back. Full instructions are in Settings → How to play.

**Settings** (home is a grid of framed tiles, each opening a page; every page has defaults good enough that most players never open it):

| Page | Contents |
|------|----------|
| **Graphics** | Skin (Matte Slate, Neon Minimal, Pocket LCD, Aurora Glass, High Contrast, Mono; live previews) · Appearance: System / Light / Dark · Grid lines |
| **Effects** | Animations: Standard / Reduced · Hard-drop trail · Clear labels ("Quad", "Twist", "All clear") · Danger warning (edge tint) · Vibration: Off / Light / Normal · Vibrate on line clear (on) · Streaks vibrate stronger (on) · Controller rumble · Danger heartbeat (off; in the Vibration group, hidden when Vibration is Off) |
| **Sound** | Music switch (off by default) · Music volume and Keep my music playing (shown only when Music is on) · Sound effects volume · Sound style: Auto (follows skin, default) / Soft / Retro, with a "Listen" sample |
| **Gameplay** | Live preview (a small board at the top showing the current ghost and next-pieces settings as they change) · Ghost piece · Next pieces: 1–5 (default 1) · Starting level: 1–15 · Endless Marathon (keep going after 150 lines) |
| **Controls** | Touch: Swipe sensitivity (gestures only, no buttons) · Button mapping › (Controller / Keyboard and Portrait / Landscape selectors, "Same as portrait" switch, OK button: Bottom / Right, remap, reset) · Hard drop on D-pad up (off removes only the default D-pad ▲ binding) · Fine-tune movement (collapsed, "for experienced players": hold-before-sliding delay, sliding speed, soft-drop speed; these apply from the next game) |
| **How to play** | 3 short illustrated steps (touch) or the chart of active bindings (controller); opened only from here |
| **About** | Version · Credits · Open-source licenses · Privacy · "No ads · No tracking" |

This table is the single source for what each settings page contains; Section 10 stores exactly these values. Rules for every menu screen: one primary action per screen, at most ~7 rows visible without scrolling, plain words (no "DAS/ARR"), **buttons with a text label have no icon**. Only two kinds of standard controls are a symbol without text: pause and the back arrow in the top bar. Each has a screen-reader label. Touch targets are 48 dp+, the first item is focused for controllers, and Back always goes back one level.

## 9. Assets

| Asset | Source | Notes |
|-------|--------|-------|
| Blocks, board, effects | procedural (code) | themes = palette + cell gap/radius params; no bitmaps |
| Skins v1 | the 4 directions above + **High Contrast** and **Mono** (6 selectable skins; High Contrast: near-black surfaces, light-grey text, pieces at the chroma cap, plain flat cells), each light + dark | colour-blind help: shapes differ + palette rules (Section 8); no pattern overlay |
| SFX + music | see **Audio** below | |
| Font | Poppins (OFL), monospace for Pocket LCD, bundled in `res/font` | |
| App icon | adaptive (fg/bg/monochrome) | must not depict tetromino-on-grid in brand-like style (R1) |
| Store | 512 icon, 1024×500 feature graphic, ≥ 4 phone screenshots, short video optional | |
| Licenses | `ASSETS.md` listing every third-party asset + license; in-app Credits and Open-source licenses screens | |

### Audio

Goal: every action has a short, satisfying, non-fatiguing sound; the player can play for an hour without the audio getting annoying. Audio is part of skins (`Skin.sounds`, `Skin.music`).

**Packs (core):** 2 SFX packs, 1 music set shared by all skins. Settings → Sound → Sound style: **Auto** (default: follows the skin) / **Soft** / **Retro**.

| Pack | Character | Auto picks it for |
|------|-----------|-------------------|
| Soft | organic: wood blocks, marimba/kalimba, soft pops, cloth swishes | Matte Slate, Neon Minimal, Aurora Glass, High Contrast |
| Retro | 8-bit square/pulse waves, short noise bursts | Pocket LCD |

**Sound effects** (each pack provides every id; one placement plays one main sound + at most one accent, chosen by `FeedbackSelector`, Section 8):

| Id | Trigger | Length | Notes |
|----|---------|--------|-------|
| `move` | `Moved` (not by gravity) | 20–40 ms | very quiet; 3 variants picked at random; throttled when auto-repeat is fast (play first step + every 3rd) |
| `move_blocked` | `MoveBlocked` | 40–60 ms | soft dull thud; off by default |
| `rotate` | `Rotated` | 40–70 ms | 2 variants |
| `rotate_kick` | `Rotated` with kickIndex > 0 | 60–90 ms | same family, brighter |
| `soft_drop` | `Moved` with soft = true | 15–30 ms | off by default |
| `hard_drop` | main sound: hard drop, no lines | 120–200 ms | soft impact; volume scales slightly with `hardDropRows` |
| `lock` | main sound: lock, no lines, no hard drop | 60–100 ms | soft click |
| `hold` / `hold_denied` | `Held` / `HoldDenied` | 100 ms / 80 ms | swish / muted blip |
| `clear_1` … `clear_4` | main sound: 1–4 lines | 200–900 ms | ascending; `clear_4` is the biggest |
| `twist` | main sound for a zero-line T-spin; accent for a T-spin with lines | 150–300 ms | |
| `b2b` | `Placed` continuing back-to-back | 200 ms | accent layer |
| *(no `combo` id)* | combo steps | — | the clear sound plays one semitone higher per combo step: rate `2^(combo/12)`, capped at 12 steps; no separate accent sound |
| `perfect_clear` | `Placed` with perfect clear | 0.8–1.2 s | warm chord, not a fanfare; music ducks −6 dB |
| `level_up` | accent: `LevelUp` | 500–800 ms | chime |
| `ui_move` / `ui_select` / `ui_back` / `ui_toggle` / `ui_error` | menus (focus move for controllers, confirm, back, switch, invalid) | 20–120 ms | quiet; shared by both packs |
| `game_over` | `GameOver` | 1.2–2 s | descending, not harsh |
| `new_best` | game over with new best | 1–1.5 s | short gentle motif; replaces `game_over` |

Silent on purpose: `PieceSpawned`, gravity moves, `RotateBlocked`, `DangerChanged`, `GoalReached` (the result card's sound covers it).

**Music** (shared, core):

| Track | Use | Length | Character |
|-------|-----|--------|-----------|
| `mus_menu` | Home, Settings | 60–90 s loop | calm, mid tempo |
| `mus_play_a` | gameplay, levels 1–9 | 90–150 s loop | upbeat, melodic, unobtrusive |
| `mus_play_b` | gameplay, levels 10+ | 90–150 s loop | faster, more drive |
| `mus_gameover` | Game over screen | 5–8 s sting, then menu track | |

- Track change at level 10: the current track fades out over 1 s (volume ramp we drive ourselves) and `mus_play_b` starts. Beat-synced crossfades are Phase 2.
- Danger: no music change in core (Phase 2: muffled music).
- No Korobeiniki or anything resembling it (Section 14).
- Pause → music −12 dB (not stopped); app in background → paused.

**Technical spec**

| Item | Spec |
|------|------|
| Format | OGG Vorbis. SFX: mono, 48 kHz, quality ~5. Music: stereo, 48 kHz, ~128–160 kbps |
| Loudness | music −16 LUFS integrated; SFX peak-normalized so the loudest (`clear_4`, `hard_drop`) sit ~3 dB under music peaks; everything ≤ −1 dBTP true peak |
| Size budget | SFX ≤ 1 MB per pack; music ≤ 8 MB total |
| Loops | music cut on bar boundaries, no fade at loop point; seamless loop checked on device with ExoPlayer `REPEAT_MODE_ONE` |
| Playback | `SoundPool` (max 8 streams, priorities: clears > drop/lock > rotate > move), samples preloaded when Home opens; music via Media3 ExoPlayer, `AudioAttributes(USAGE_GAME)`; SFX use `USAGE_GAME` + `CONTENT_TYPE_SONIFICATION` |
| Settings | as Section 8 Settings table: Music switch (off by default), Music volume and Keep my music playing (only when Music is on), Sound effects volume, Sound style (Auto / Soft / Retro). Vibration and rumble live under Effects. |
| Files | `app/src/main/assets/audio/sfx/<pack>/<id>[_vN].ogg`, `app/src/main/assets/audio/music/<track>.ogg` |

**Audio focus policy** (`AudioFocusPolicy`, one place for music and effects):

| Situation | Music | Sound effects |
|-----------|-------|---------------|
| Foreground entry (`ON_START`), another app's music playing (`AudioManager.isMusicActive()`) and "Keep my music" on | stays off; **no** focus request, so the other music keeps playing | mixed on top, no focus request; muted while a call is active (`AudioManager.getMode() != MODE_NORMAL`, checked before each play) |
| Foreground entry, no other music | request `AUDIOFOCUS_GAIN`; play | play |
| Focus denied | stays off | as in the first row (mixed, muted during calls) |
| Transient loss while holding focus (call, assistant, navigation prompt) | pause; resume when focus returns | muted until focus returns |
| Transient loss with ducking allowed | lower to −12 dB | lowered too |
| Permanent loss (another app starts music) | stop for this session; re-checked on next foreground entry | as in the first row (mixed, muted during calls) |
| Headphones unplugged (`ACTION_AUDIO_BECOMING_NOISY`) | pause | — ; the game auto-pauses |
| Background (`ON_STOP`) | pause and abandon focus | stop |

The check for other music runs on **every** foreground entry, not only at launch.

With Music off, no music player runs and no audio focus is taken; the rules above then apply to sound effects only.

**Sourcing** (pick per pack; record every file in `ASSETS.md`: file, source URL, author, license, edits):

| Option | For | License notes |
|--------|-----|---------------|
| Make it: jsfxr / ChipTone | Retro pack | you own the output |
| Record + edit (Audacity / Reaper): wood blocks, kalimba, bubble wrap, cloth | Soft pack | you own it |
| Kenney.nl audio packs (Interface, Impact, Digital) | either pack, UI sounds | CC0 |
| Freesound.org | fill gaps | **CC0 only**; skip CC-BY-NC / ND / Sampling+ |
| Compose: BeepBox / Bosca Ceoil / LMMS | music | you own the output |
| Commission a composer | music | written contract: full commercial license or buyout, stems + loop-ready masters |

**Checks**

- Unit test (JVM): every `SfxId` the `FeedbackSelector` / UI can request exists in every pack (missing file → test fails); silent events are allowed and listed explicitly.
- `scripts/audio-lint.sh` (ffmpeg `ebur128`/`astats`): loudness, true peak, sample rate, channels, size budget per file; runs in CI.
- On device (Retroid Pocket 6 + a low-end phone): tap-to-sound latency feels instant; 60-second spam test (fast auto-repeat + rotations) for clipping/fatigue; loop seams of every track.
- Accessibility: every audio cue that matters (danger, level up, game over) also has a visual and/or haptic cue.

## 10. Persistence & settings

- **Settings** (DataStore): exactly the values in the Section 8 Settings table, plus the button maps: one controller profile per `InputDevice.descriptor` and one keyboard profile, each with OK button, portrait and landscape maps (overrides only, see Section 7) and stick bindings. Unknown or missing values fall back to defaults.
- **Profile** (DataStore, kotlinx.serialization JSON): best score, "first-game hints done", `schemaVersion`. Phase 2 adds stats, XP, unlocks, achievements, streak, missions. Profile schema changes always ship a migration.
- **Saved run** (separate DataStore file): `runId` + the full `GameState` (board, active piece, hold, queue, bag + PRNG state, lock/gravity counters, combo/B2B, score/level/lines, tick count, play time, `RunConfig`) + `rulesVersion` + `schemaVersion`.
  - **Checkpoints:** taken after every lock, on Pause and on `ON_STOP`. One writer coroutine saves immutable snapshots in order; a newer snapshot replaces one still waiting, and snapshots of a run that has ended are dropped. DataStore writes are atomic (temp file + rename), so a crash leaves the previous checkpoint intact. Recovery promise: the run comes back as of the **last checkpoint that finished writing**, normally the previous lock.
  - **Save & exit** waits for the latest snapshot to finish writing. If the write fails, a dialog says "Couldn't save" with **Try again** and **Exit without saving**.
  - **Continue** on Home starts the run live at once (no countdown). When the app restores a run by itself (process death, reopening from recents), the run opens **paused**, without a fade.
  - **Game end** (top out or 150 lines): one atomic `Profile` update writes the best score and `endedRunId`. A saved run whose `runId` is `endedRunId` is treated as gone and its file is deleted afterwards; the same check runs on every restore. **New game / Restart** gives the new run a new `runId` and deletes the old file.
  - **Unreadable file, unknown `schemaVersion` or different `rulesVersion`:** the saved run is discarded quietly (Home shows Play); best score and settings are untouched.
- **Replays:** core keeps only golden replays for tests; Phase 2 stores PB + daily replays in `filesDir/replays`.
- Android Auto Backup on → settings and best score restore on a new phone; the saved run is excluded from backup.

## 11. Accessibility

- **Visual:** colour-blind help = shapes differ + palette rules (Section 8), High Contrast skin, light/dark, Reduced animations (instant fades, no trails), works in both orientations.
- **Text:** all menus usable at system font scale 200 % (no clipping; screenshot-tested at font scale 2.0); scalable HUD text.
- **Motor:** tunable movement and swipe sensitivity; controller and keyboard play.
- **Screen reader (TalkBack):** every menu, setting and dialog fully labelled with roles and states. In the game: Pause and Hold box have labels and semantic actions; score, level and lines are announced on change of level, on pause and at game over. The falling-piece gameplay itself is **not** playable by screen reader alone; the plan does not claim it is.

## 12. Testing

Current decision: no automated unit/UI tests in the core build; verification is live testing on the emulator through the dta MCP plus code review.

| Tier | What | Gate |
|------|------|------|
| `:core` unit (JVM) | SRS kick vectors incl. I-piece and wall/floor kicks; T-spin / mini / 5th-kick promotion fixtures, and the rotation flag (cleared by a real move or fall, kept by failed moves and 0-row hard drops); full scoring table incl. mini double, B2B chain rules, combo start/reset, perfect-clear addition; gravity table values and 20G cap; lock delay (timer paused in the air, failed moves don't count, 15 per lowest-row interval, exhausted → locks on grounding); tick-order fixtures (spawn next tick, lock-out before clear, block out on spawn); level formula with starting level; 7-bag property (each bag = permutation); PRNG known-answer vectors; top-out cases | gating |
| `:core` determinism | golden replays → identical final state hash; save → load → continue gives the same hash as an uninterrupted run | gating |
| Mode rules | Marathon goal at 150 lines + endless (each Phase 2 mode adds its own row) | gating |
| `:app` unit (JVM) | `FeedbackSelector` haptic / main / accent / label tables; every requested `SfxId` exists; gesture classifier (thresholds, slow-then-fast downward stroke, diagonals, cancel); input router (edge triggers, repeat filtering, key + axis dedupe, OK/Back swap, clearing on pause/disconnect); game-loop excess-time discard and reset on resume; checkpoint writer ordering and ended-run rejection; saved-run schema/rules mismatch → discard | gating |
| UI screenshot | Roborazzi: every screen × skin × light/dark × orientation, plus font scale 2.0 | gating |
| Instrumented (Gradle Managed Devices, API 36 and API 30 emulators) | controller `KeyEvent`/`MotionEvent` injection and focus order; System Back pauses the game on API 36; recreation (rotation, density change) keeps the run; process death → run reopens paused at last checkpoint; audio focus loss/regain; controller disconnect → auto-pause; TalkBack labels present; API 30: predefined-haptic fallback and compat splash | gating |
| Audio assets | `scripts/audio-lint.sh` (loudness, true peak, format, size budget) | gating |
| Release build | install the signed, minified release AAB on a phone and the Retroid (bundletool), smoke test: play, pause, save & exit, continue, settings | gating for M5 exit |
| Performance | Macrobenchmark frame timing on game screen; Baseline Profile | evidence |
| Feel | play-test vertical slice on a low-end + a 120 Hz phone + Retroid Pocket 6; haptics feel test on 4 devices; audio loop seams | gating for M2 / M3 exit (manual, recorded in the milestone issue) |

CI (GitHub Actions), each line a required job: `./gradlew :core:test :app:testDebugUnitTest verifyRoborazziDebug lint` · `./gradlew ciGroupDebugAndroidTest` (managed-device group: API 36 + API 30) · `scripts/audio-lint.sh` · `./gradlew bundleRelease` (signed with the upload key from CI secrets). Versioning: `versionCode` = CI build number (monotonic), `versionName` = semver; Play App Signing holds the app key, we keep only the upload key.

## 13. Milestones

**Core product**

```mermaid
flowchart LR
  M0[M0 Skeleton] --> M1[M1 Core rules] --> M2[M2 Playable slice] --> M3[M3 Feel: feedback, audio, haptics]
  M2 --> M4[M4 Skins, settings, controller menus, a11y]
  M3 --> M5[M5 Core release candidate]
  M4 --> M5
  M5 -.-> P2[Phase 2: modes, achievements, retention, PGS]
```

| M | Scope | Exit criterion |
|---|-------|----------------|
| M0 | Gradle (version catalog), `:core` + `:app`, CI jobs from Section 12 (empty), R8 config, upload key + signing in CI | CI green on empty app; signed release AAB builds |
| M1 | Section 3 rules contract: board, SRS, bag + PRNG, gravity table, lock delay, scoring, T-spin, events, replay recording | all `:core` tests green |
| M2 | Loop, renderer, portrait + side layouts, gestures, keyboard + controller gameplay input (input rules, System Back), Marathon, Pause / Game over, saved run (checkpoint writer, Continue, paused recovery), rotation/fold keeps the run | feels right on 2 real phones + Retroid Pocket 6, both orientations; save/resume and recreation tests green |
| M3 | Feedback per Section 8 (rendering contract, `FeedbackSelector`, haptic vocabulary, Animations setting); both SFX packs, 3 music tracks + sting, audio focus policy, audio settings; vibration levels + controller rumble | 60 fps on low-end device; haptics feel-tested on 4 devices; audio checks pass |
| M4 | 6 skins (incl. High Contrast and Mono), light + dark; Settings (Graphics, Effects, Sound, Gameplay, Controls + mapping, How to play, About), first-game hints, controller button glyphs for the first-game hint and charts + focus navigation, accessibility (Section 11) | every skin × light/dark × orientation screenshot-tested; every screen usable with controller only; font scale 2.0 passes |
| M5 | Name, icon, store listing, privacy policy, release smoke test, closed test | signed minified AAB smoke-tested on phone + Retroid; core build in closed testing; production launch = user decision |

**Phase 2 (deferred)**

| P | Scope |
|---|-------|
| P1 | Mode select; Sprint, Ultra, Zen, Daily; results per mode; PBs |
| P2 | Local achievements, XP/unlocks (skins become unlocks), missions, streak, mastery medals, stats |
| P3 | Play Games Services v2: achievements + leaderboards sync |
| P4 | v1.1: Dig, Puzzles, Master, 180° rotation, replay viewer |

## 14. Legal & release

Not legal advice; if the game goes public on Play, a one-hour review with an IP lawyer before launch is cheap insurance.

### Intellectual property

| Topic | Fact | What we do |
|-------|------|-----------|
| Game rules | Not protected by copyright (*Tetris Holding v. Xio*, D.N.J. 2012). | Free to use: falling pieces, line clears, SRS, 7-bag, scoring. |
| Look and feel | The same case found the visual expression protected (piece look, 10×20 field, ghost/next display, overall appearance) and the clone infringing. | Own visual identity (Section 8 skins), own layout and effects; no copy of any official Tetris game's screens. |
| Trademarks | "TETRIS" is a registered US mark (e.g. Reg. No. 1,657,499) and enforced: The Tetris Company sued sellers of infringing goods en masse in 2022 (N.D. Ill. 1:22-cv-00719). | Never use "Tetris", "Tetrimino" or confusingly similar names in app name, icon, listing, keywords, or UI. Call T-spins "Twists" in UI (low cost, avoids the question). |
| Music | Korobeiniki melody is a 19th-century folk song, but it's the signature Tetris theme. | Not used; original or properly licensed music only. |
| Store listing | Play's Intellectual Property and Metadata policies prohibit unauthorized use of others' trademarks and misleading or irrelevant keywords. | Project policy (stricter than required): no "Tetris", no "Tetris-like" or similar phrasing anywhere in the listing; generic genre words only. |
| Our name | Must not collide with an existing mark in class 9/28/41. | Search USPTO Trademark Search, EUIPO eSearch, WIPO Global Brand Database, and Play Store before picking; buy the domain. |
| Controller brands | Xbox/PlayStation/Nintendo/Retroid logos are trademarks. | Generic button glyphs; listing says "controller support", no console logos. |
| Third-party assets & code | OFL fonts and Apache/MIT libraries require their license (and NOTICE where present) to ship with the app; CC-BY audio requires attribution; CC0 requires nothing. | `ASSETS.md` + in-app Open-source licenses (AboutLibraries) for what's required; Credits also thank CC0 authors voluntarily. |

### Privacy & audience

- **No data collected by the app** (D6): all stats stay on device; Android Auto Backup goes to the user's own Google account. No consent banner needed without ads/analytics.
- **Privacy policy URL**: required for every Play app, even with no collection — a static page saying exactly that, plus what PGS does.
- **Data safety form**: declare "no data collected"; if PGS ships, declare per Google's PGS Data safety guidance in Play Console.
- **Target audience**: picking any under-13 age group puts the app under Play's **Families Policy**: a compliance review of the store listing and content, ads and third-party SDKs, and data handling. No ads and no data collection make it easier, not automatic. It's Open question 4.
- **Content rating**: comes from the IARC questionnaire answers and regional rating authorities; "Everyone" / PEGI 3 is expected for this game but not guaranteed until the questionnaire is done.

### Accounts & distribution

- Play developer account (one-time fee, ID verification). New *personal* accounts must run a closed test (12 testers, 14 days) before production — plan the time. [verify numbers in Play Console]
- EU: declare trader / non-trader status in Play Console (EU Digital Services Act); a non-monetized hobby game is likely non-trader [verify with the Console's questionnaire].
- **Android developer verification**: from January 2027 Google rolls out, country by country, protections on certified Android devices that block installing apps from unregistered developers, for all install sources including sideloading. Experienced users can still install unregistered apps through Android's advanced install flow, accepting the risk. To keep installs smooth: verify identity and **check that the package is registered** in Play Console / Android Developer Console (a Play account doesn't make every package registered automatically). For sideloading onto your own Retroid/phones without Play: a free *limited distribution* account covers up to 50 authorized devices.
- **Large-screen rules for games** (announced Nov 2026): from **April 2027** new games/updates need ≥ 3 foldable screenshots (1:1 and 4:3 inner displays + outer screen); from **August 2027** games must meet the large-screen **Tier 3 "Ready"** guidelines (full screen in supported orientations, no letterboxing glitches, state kept across fold/rotate/resize). Our side layout + configChanges handling targets this from M2.

### Release checklist

- targetSdk 36; AAB; R8 + resource shrinking; Baseline Profile.
- Privacy policy URL, Data safety, target audience, content rating, trader status.
- Store assets: phone screenshots (portrait + landscape), foldable screenshots (1:1, 4:3, outer), feature graphic, icon.
- `android.hardware.gamepad` feature declared (not required).
- *Phase 2:* PGS: create game in Play Console, link OAuth client for release + debug SHA-1, add ≥ 5 achievements, leaderboards per mode + daily.
- Trademark search done for the chosen name; `ASSETS.md` complete; credits + licenses screens present.

## 15. Risks

| # | Risk | Mitigation |
|---|------|-----------|
| R1 | **IP / takedown.** *Tetris Holding v. Xio* (D.N.J. 2012): rules are not protected, but the court found the 10×20 field, piece look, ghost/next display, and overall look & feel protectable expression; The Tetris Company enforces its marks actively. | Section 14 IP table. Residual risk accepted only if user confirms (Open question 2). Private use on own devices lowers exposure a lot but is not legally zero-risk. |
| R2 | Touch controls feel bad → players quit | M2 vertical slice + play-tests before modes; tunable movement and sensitivity. |
| R3 | Frame hitches from GC in Compose draw | No allocations in the draw path: cached sprites/paths, preallocated feedback state; Macrobenchmark gate. |
| R4 | Non-determinism breaks replays/daily fairness | Own PRNG, integer tick time, no `System.currentTimeMillis` in `:core`, golden-replay tests, `rulesVersion` in replays. |
| R5 | PGS setup friction (SHA-1, OAuth, testers) | Phase 2 (P3) only; the core game never depends on it. |
| R6 | Controller face buttons swapped (Retroid "Controller Style", Nintendo vs Xbox pads) → wrong rotate/confirm | OK-button setting, remap screen, per-device profiles; on first connect a non-blocking toast "Controller connected · OK is the bottom button · Change" (no setup dialog, D12). |

## 16. Open questions

1. Name / brand direction (needed before icon + store work).
2. Accept R1 residual risk for public Play release, or change board/visual identity further (e.g. different field size), or keep it personal/sideload?
3. Music: commission original, use CC-licensed tracks, or generate chiptune yourself?
4. Target audience: 13+ only (simplest), or include children (Families Policy review)?
