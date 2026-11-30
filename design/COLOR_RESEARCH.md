# Colour & surface research: calm, professional falling-blocks game

Constraint from the user (overrides everything below): **no aggressive colours, no visual noise, one accent per skin, no glow/bloom, no competing gradients, no decorative textures/scanlines, no borders where spacing or a tonal surface works.** Each existing skin becomes a calm version of itself keeping one or two quiet traits.

Evidence labels: **[S]** standard/guideline, **[R]** peer-reviewed or systematic review, **[D]** this doc's own derivation or design heuristic (computed below, not published research), **[O]** observation about shipped products (unsourced). I found no peer-reviewed study of piece-colour choice in falling-block games; those rules are [S]/[D] built on general vision science.

Numbers in Section B were computed with `coloraide` (OKLCH to sRGB, gamut-fit, WCAG 2.x contrast, CIEDE2000, `filter('protan'|'deutan'|'tritan')` for CVD simulation). OLED panels render #000 as off; "dark" below means OKLCH L 0.15-0.25, never #000.

---

## Section A: Rules

### A1. Fatigue and comfort
1. **Dark surfaces are near-black, not black.** Window background L 0.19-0.23 (e.g. `#16191c`), board well L 0.15-0.18 (`#0d1013`); never `#000000`, never `#FFFFFF` text. Why: Material says use dark grey rather than black, and that medium-contrast options exist because high contrast can cause "visual discomfort ... like halation" [S: M3 colour system https://m3.material.io/styles/color/system/how-the-system-works ; M2 dark theme https://material.io/design/color/dark-theme.html]. Polarity itself is not a proven fatigue factor: the legibility penalty of light-on-dark tracks display luminance and pupil size and grows at small text sizes; fatigue trials are mostly null [R: summarised in https://csarko.sh/research/check-your-eyes-before-your-theme, §2, citing Buchner & Baumgartner, Piepenbrock et al.]. The astigmatism "halation" claim is plausible but untested [same source §2.1]. So: keep text large (>= 16sp) and mid-bright, not maximal.
2. **Text contrast on dark: 9-13:1 primary, 4.5-7:1 secondary, >= 3.4:1 for tertiary labels that are non-essential. Never > 14:1.** WCAG sets only minimums (4.5:1 AA, 7:1 AAA) and explicitly sets no maximum, but admits some users need lower contrast [S: https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html ; Xbox XAG 102 https://learn.microsoft.com/en-us/xbox/accessibility/xbox-accessibility-guidelines/102 says strong contrast helps low vision/sunlight yet notes cognitive-disability readers may prefer lower]. The upper bound is a [D] heuristic: pure white on pure black = 21:1; `#d4d8dd` on `#16191c` = 12.4:1 (L 0.88).
3. **Pure black on OLED: avoid for large flat areas next to moving content.** Near-black detail is crushed or smeared on many OLEDs at low brightness [R/S: TFTCentral https://tftcentral.co.uk/articles/does-oled-have-a-black-crush-problem-understanding-and-testing-oled-shadow-detail ; user-reported smear, unsourced: https://nothing.community/en/d/45680-oled-smear-on-3a-is-pretty-bad]. Consequence: don't make the board `#000` with `#000`-adjacent UI steps differing by 1-2 levels; keep tonal steps >= ΔE2000 ~3 (Section B tokens: 2.9-3.3) and L >= 0.15, so steps stay visible instead of crushing. [D]
4. **Chroma cap: OKLCH C <= 0.105 for any piece or accent colour; UI chrome C <= 0.015 (neutral tinted) ; accent C <= 0.075.** "Calm" threshold is a [D] heuristic: sRGB-fit C above ~0.13 at L 0.7 already reads as neon. Related evidence: images with high colour contrast and low luminance contrast are rated uncomfortable [R: Penacchio/Wilkins group via csarko §3, https://csarko.sh/research/check-your-eyes-before-your-theme]; so every piece colour must differ from the board by luminance (rule 8), not hue alone.
5. **No saturated red next to saturated blue on dark (chromostereopsis).** Red/blue are separated ~1.25-1.5 D in the eye's focal planes; blue stimuli induced the largest accommodative lag (0.61 D vs 0.18 D red) [R: https://pmc.ncbi.nlm.nih.gov/articles/PMC12962248]. Rule: the Z/red and J/blue pieces both stay at C <= 0.105 and L 0.68-0.80; never place pure `#ff0000`/`#0000ff` families adjacent; no red text on blue panels.
6. **Blue-light is not a design lever.** Cochrane (17 RCTs): blue-filtering lenses probably make no difference to eye strain or sleep; screens emit ~1/1000 of daylight blue [R: https://www.cochrane.org/about-us/news/blue-light-filtering-spectacles-probably-make-no-difference-eye-strain-eye-health-or-sleep]. One lab study found a 2800 K tint produced the *most* visual fatigue [R via csarko §5.1]. Don't ship a "blue-light filter" skin or health claims. Do keep the *cool, cyan-heavy* parts small and calm for taste, not health: no large cyan fields.
7. **Large bright areas: light skins max background L 0.95 (`#eceff2`), never `#fff` fields.** ISO 9241-303 recommends task-to-surround luminance within 1:10 and display ~100-150 cd/m² in a 500 lux office [S: preview quoted at https://csarko.sh/research/check-your-eyes-before-your-theme §5.2]. Light skins therefore use grey-tinted L 0.92-0.95 surfaces; any in-app brightness cap applies to the Pocket LCD tones.
8. **Glow / bloom / blur halos: none.** `shadowBlur = 0`, no outer glow on cells, text or lines. Allowed: a single 1px-equivalent crisp stroke (Neon) and static tonal elevation. Justification: rule 1/5 (halation, chroma), the user's constraint, and XAG 118 spatial-pattern and flash limits (rule 9). Bloom on a falling stack also creates exactly the high-contrast bright/dark edges that dark-mode halation describes. [D+S]
9. **Flicker / flashing (photosensitivity): WCAG 2.3.1 / XAG 118.** Never > 3 flashes in any 1 s. A "general flash" = luminance change >= 10% of max (darker state < 0.80 relative luminance); red flash = saturated red R/(R+G+B) >= 0.8 with u'v' difference > 0.2; safe if the flashing area <= 25% of any 10° field (341×256 CSS px reference, ~0.006 sr) [S: https://www.w3.org/WAI/WCAG22/Understanding/three-flashes-or-below-threshold.html]. XAG 118 additionally fails alternating high-contrast bands with > 10% luminance difference over ~20% of screen, and says to desaturate red in flashes; test with the Harding FPA tool [S: https://learn.microsoft.com/en-us/xbox/accessibility/xbox-accessibility-guidelines/118]. **Game rule:** line-clear / level-up feedback = a single fade <= 150 ms to <= 8% luminance change over the cleared rows, no repeats, no full-screen flash, no strobing board, no scanline/checker patterns with > 10% luminance difference; offer "reduce motion" that replaces the animation with an instant 1-frame tone change. About 1 in 4,000 people are photosensitive (XAG 118).
10. **Flicker from the display itself is not your fault, but don't add PWM-like effects**: no dithered fade, no flickering ghost. (Phantom array sensitivity peaks at 400-800 Hz in migraineurs [R via csarko §6.1].)

### A2. Game readability and accessibility
11. **Pieces differ by lightness AND hue AND a shape cue.** Game Accessibility Guidelines: don't convey essential information by colour alone; ~8-10% of males are red/green deficient; orange vs blue works for the three common types and adding a lightness difference covers edge cases [S: https://gameaccessibilityguidelines.com/ensure-no-essential-information-is-conveyed-by-a-fixed-colour-alone]. XAG 104 says the same (colour + another means) [S: https://learn.microsoft.com/en-us/xbox/accessibility/xbox-accessibility-guidelines/104]. Because the 7 tetrominoes already differ by shape, the shape is the primary cue; colour is secondary. Offer an optional "cell marks" accessibility setting (tiny inner glyph per piece, §B Pocket LCD).
12. **Palette seed: Okabe-Ito / Wong** (orange, sky blue, bluish green, yellow, blue, vermillion, reddish purple) is the established CVD-safe categorical set [S/R: https://jfly.uni-koeln.de/color/ ; https://www.nature.com/articles/nmeth.1618 ; https://mk.bcgsc.ca/colorblind/palettes.mhtml]. It is too saturated for this brief (C ~0.15-0.19), so keep its *hue layout* (separated hues, varied lightness) at C <= 0.105. Seven colours cannot all stay distinguishable under every CVD with low chroma; target the numbers in rule 15 and rely on shape.
13. **Equal-ish perceived lightness within a narrow band, for calm; vary it slightly for CVD.** Piece lightness band L 0.68-0.80 (dark skins) and 0.52-0.62 (light). Strictly equal L (all 0.74) gave ΔE2000 min < 18 and worse CVD separation in my search, because hue is the only differentiator; a ±0.06 band is the compromise. [D]
14. **Piece/board contrast: cells >= 4.5:1 (dark) / >= 3:1 (light) against the board well, and >= 3:1 non-text minimum** [S: WCAG 1.4.11 https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html]. Stacks separate by a gap, not an outline (rule 20).
15. **Pairwise distinctness (CIEDE2000):** >= 18 between any two of the 7 pieces in normal vision; >= 6.5 under simulated protan/deutan/tritan (palette below: 18.3 / 6.9). Metric: CIEDE2000 [S: CIE 142-2001; implemented in coloraide https://facelessuser.github.io/coloraide/distance/]. Under CVD no 7-colour low-chroma set reaches ΔE >= 15; shape redundancy is mandatory, not optional. [D]
16. **Colour space for authoring: OKLCH.** Perceptually uniform lightness/chroma/hue, designed for exactly this kind of palette work; CSS Color 4 defines `oklch()` [S: https://bottosson.github.io/posts/oklab ; https://www.w3.org/TR/css-color-4]. Author tokens as (L, C, h), fit to sRGB (and Display-P3 only if gamut-mapped to the same L/C caps). Never raise C past the cap to "make it pop" on a wide-gamut AMOLED: P3 panels amplify saturation (Retroid 5.5" AMOLED), so ship sRGB-clipped values.
17. **Fast motion:** during a fall the eye tracks position and shape; colour identity is acquired from the stack/next-piece preview, not the falling piece. Keep the next-piece preview and hold in the *same* colour+shape as on the board, and keep hue assignment constant across skins within a theme. (Cell colour is not time-critical: rule 11.) [D]
18. **Don't use black text on pieces.** No text on cells. Line-clear counts, score and level go in the HUD only.

### A3. Surfaces, borders, blocks
19. **Surfaces use tonal steps, not strokes.** Dark: each elevation step adds ΔL ~0.04 (ΔE2000 ~3) and stays inside one hue (neutral tint C <= 0.012); Material: dark surfaces indicate elevation by lighter tint, "limited color accents" [S: https://material.io/design/color/dark-theme.html ; https://m3.material.io/blog/android-dark-theme-tutorial]. Panel-to-panel contrast is intentionally low (1.08-1.13:1); non-text contrast 3:1 applies to controls you must find (buttons' icons, toggles, focus), not to decorative panels. Where a panel must be found, use spacing + tonal fill, with a 3:1 *label* inside. [S/D]
20. **Cells: flat fill + gap, no outline, no bevel, no inner highlight.** Gap = 6-8% of cell size (min 1.5dp), corner radius 12-18% of cell. The gap shows the board colour, which is the separating edge. Outlines only in Neon (rule §B1) and only on pieces. [D, consistent with how flat-design puzzle games render cells [O]]
21. **Ghost piece: fill at 35% alpha of the piece colour over the board (dark) / 45% (light), no outline, no animation.** Contrast vs board 1.8-2.2:1 (dark), 1.6-1.8:1 (light), visible but quiet; it is a hint, not a control, so it is exempt from 3:1 non-text and stays below the live piece (>= 4.5:1). Never blinking. [D]
22. **One accent per skin, used for: primary button fill, focus/selected state, score delta. Not for piece colours.** Accent C <= 0.075, L 0.78 (dark) / 0.50 (light), contrast vs surface >= 5:1. [D]
23. **Motion over decoration.** Replace visual effects with 120-200 ms ease-out tone/position transitions; no looping background animation. Static gradients only if ΔL <= 0.03 and C <= 0.04 end to end (Aurora). [D]

---

## Section B: Per skin

### Shared piece palette (dark skins, used by Matte Slate, Neon Minimal, Aurora Glass)
Board `#0d1013` = oklch(0.17 0.008 250). Optimised (random search over L 0.68-0.80, C <= 0.105, hue free) for min ΔE2000 + 0.6·min CVD ΔE:

| Piece | OKLCH | Hex | Contrast vs board |
|---|---|---|---|
| I | oklch(0.69 0.093 211) | `#4aabbc` | 7.13 |
| O | oklch(0.79 0.105 104) | `#c6be6c` | 9.99 |
| T | oklch(0.80 0.058 305) | `#c6b5dc` | 10.05 |
| S | oklch(0.76 0.050 159) | `#97bba6` | 9.10 |
| Z | oklch(0.68 0.105 22) | `#d17d7b` | 6.33 |
| J | oklch(0.79 0.102 258) | `#92bcfc` | 9.88 |
| L | oklch(0.79 0.069 59) | `#ddb08f` | 9.74 |

Computed: **min ΔE2000 = 18.3** (all pairs >= 18.3), **worst-case CVD-simulated min ΔE = 6.9**, max chroma 0.105. I vs J are separated mainly by lightness (0.69 vs 0.79) under CVD; O/L and Z/L are the closest pairs under deutan, so the mark/shape cue must not be dropped.

Ghost (35% over board): I `#22464e` (1.87:1), O `#4d4d32` (2.20), T `#4e4a59` (2.22), S `#3d4c46` (2.11), Z `#523637` (1.77), J `#3b4c64` (2.20), L `#56483e` (2.17).

Light-skin piece palette on board `#e2e5e8` (L 0.92), cells L 0.52-0.62, C <= 0.105: I `#007e86` oklch(0.54 0.093 203) 3.83:1; O `#746b0d` oklch(0.52 0.105 103) 4.31; T `#735b95` oklch(0.52 0.093 302) 4.52; S `#488058` oklch(0.55 0.087 152) 3.68; Z `#a4747d` oklch(0.61 0.062 6) 3.09; J `#5280b6` oklch(0.59 0.097 253) 3.24; L `#ae703b` oklch(0.60 0.104 59) 3.21. min ΔE2000 19.7, CVD-sim min 5.5 (shape redundancy essential). Ghost 45% alpha over board: `#7cb7bc` `#b0ae86` `#b0a7c3` `#9cb8a7` `#c6b2b8` `#a1b7d2` `#cab09b` (1.6-1.8:1).

### B1. Matte Slate (NEW borderless skin; **recommended default**)
Identity: flat, matte, tonal; zero strokes anywhere. Surfaces separate by tone and spacing only; cells by gap.
- What it removes: all borders, glow, gradients, shadows (elevation is tone).
- Dark tokens (OKLCH to hex): background `oklch(0.21 0.008 250)` `#16191c`; surface-1 (cards, bottom sheet, HUD) `oklch(0.25 0.008 250)` `#1f2225`; surface-2 (pressed, selected row, dialog) `oklch(0.29 0.008 250)` `#282c2f`; board well `oklch(0.17 0.008 250)` `#0d1013`; text-primary `oklch(0.88 0.008 250)` `#d4d8dd`; text-secondary `oklch(0.72 0.010 250)` `#a0a5ab`; text-tertiary `oklch(0.56 0.010 250)` `#70757a`; accent `oklch(0.78 0.070 205)` `#80c5cd`.
- Contrast: primary/bg 12.35, primary/surface-1 11.15 (L 0.88; at L 0.91 it was 13.56/12.25); secondary/surface-1 6.45; tertiary/surface-1 3.44; accent/surface-1 8.2; accent/bg 9.08. Tonal steps: bg→surface-1 ΔE2000 2.9 (1.11:1), surface-1→surface-2 3.1 (1.13:1), board/bg 1.08:1.
- Light tokens: background `oklch(0.95 0.005 250)` `#eceff2`; surface-1 `oklch(0.98 0.004 250)` `#f6f9fb`; board `oklch(0.92 0.006 250)` `#e2e5e8`; text-primary `oklch(0.25 0.010 250)` `#1e2226` (13.8:1 on bg); text-secondary `oklch(0.45 0.010 250)` `#51565b` (7.0:1 on surface-1); accent `oklch(0.50 0.090 215)` `#006f83` (5.5:1).
- Pieces: shared palette above, flat fill, gap 6-8%, radius 12-18%, no stroke.
- Ghost: 35% alpha fill (rule 21), no outline.
- Why default: fewest decisions, fewest edges, best contrast headroom for accessibility, closest to Material You and iOS system surfaces.

### B2. Neon Minimal, calm version
Quiet traits kept: dark cool background + one cyan accent + crisp thin outline **on pieces only**. Removed: all glow/shadow blur, magenta accent, panel strokes, gradient backgrounds, grid lines.
- Tokens: background `oklch(0.18 0.012 270)` `#0f1117`; board `oklch(0.15 0.012 270)` `#090b10`; text-primary `oklch(0.90 0.010 270)` `#dbdee5` (13.95:1); text-secondary `oklch(0.70 0.012 270)` `#9b9ea6` (7.04:1); accent `oklch(0.80 0.070 205)` `#86cbd3` (10.33:1 on bg). Panels: tonal fill `oklch(0.22 0.012 270)`, no stroke.
- Pieces: outline 1.5dp in piece colour (shared dark palette; outline contrast vs board 6.5-10.4:1) + inner fill = piece colour at 16% over board: I `#14252c` O `#27281f` T `#272631` S `#202728` Z `#291d21` J `#1f2736` L `#2b2525` (fill vs board 1.2-1.3:1). Stroke is 1.5dp inset, anti-aliased, no blur, 8% corner radius.
- Ghost: dashed outline is **not** used (avoids stripe/pattern noise); use the same 1.5dp stroke at 40% alpha with no fill (solid, not dashed), no animation. Stroke contrast vs board is >= 2.5:1 [D, not computed].
- Accent also drives focus; no second accent.

### B3. Pocket LCD, calm version
Quiet traits kept: monochrome green-grey, 4 tonal steps. Removed: scanlines, pixel-grid texture, LCD ghosting, contrasty dark-green on bright-green, drop-shadows.
- Light (day) tones: T0 background `oklch(0.90 0.035 120)` `#dbe2c8`; T1 surface `oklch(0.76 0.045 125)` `#aab798`; T2 mid `oklch(0.52 0.050 135)` `#5d7053`; T3 ink `oklch(0.30 0.040 140)` `#23331f`. Adjacent contrast T0/T1 1.59, T1/T2 2.55, T2/T3 2.49; T0/T3 **10.05:1** (not the real LCD's ~15+); T0/T2 4.04. ΔE2000 T1-T2 25.0, T2-T3 20.4.
- Night tones (dark): T0 `oklch(0.20 0.030 140)` `#0f190c`; T1 `oklch(0.31 0.035 138)` `#283523`; T2 `oklch(0.55 0.045 132)` `#68775c`; T3 `oklch(0.80 0.050 125)` `#b6c4a1`. T0/T3 9.76:1, T0/T2 3.77:1.
- Surfaces: screen = T0, HUD blocks = T1 filled (no stroke), board well = T0 slightly dark (use T0 with 6% T3 overlay).
- Pieces (7 in 2 fill tones + 4 marks): fill T2 or T3 (day) with a 1-cell mark in T0: I T3 none; O T2 none; T T3 dot; S T2 dot; Z T3 bar; L T2 bar; J T3 ring. The marks are the CVD redundancy and the only decoration; marks are 20% cell size, no texture. Gap 1 logical px (square corners 2%).
- Ghost: T1 fill (day) / T1 fill (night), no outline.
- Text: T3 on T0 (10.05:1) primary; T2 on T0 (4.04:1) for secondary captions.
- Accent: none; the skin is monochrome by design; selection is T3 fill with T0 text.

### B4. Aurora Glass, calm version
Quiet traits kept: one very soft static two-stop gradient + frosted translucent panels at low contrast. Removed: moving auroras, colour blobs, specular highlights/edges, thick blur glow, saturated gradient stops.
- Background: linear gradient (static, 160°) from `oklch(0.25 0.040 285)` `#201f34` to `oklch(0.22 0.035 205)` `#021f22` (end-point gamut-clipped; keep C <= 0.04 and ΔL 0.03); text on the whole gradient 12.7-13.6:1 at L 0.92 `oklch(0.92 0.010 250)`.
- Panels: bg + 7% white overlay (no stroke) + backdrop blur 16-24dp: `#2f2e42` / `#222f3a` / `#142f32` across the gradient. Panel/bg contrast 1.13-1.23:1 (quiet). Text-primary on panels 10.4-11.2:1; text-secondary `oklch(0.74 0.015 250)` 5.7-6.2:1; accent `oklch(0.80 0.060 250)` 7.1-7.6:1.
- Board: bg darkened 35% black (`#151422` / `#0b141c` / `#011416`); shared dark piece palette; cell contrast >= 6.03:1 over all three board tints (min cell is Z at 6.03).
- Ghost: 35% alpha, no stroke.
- Blur is allowed only behind HUD/sheets; the board itself is **opaque** (translucent boards vary the contrast under the moving background).
- Low-power fallback: when blur is unavailable use solid panel `#222f3a` (no loss of contrast).

### B5. Recommendation
Default = **Matte Slate (dark)**, light variant for system light mode. Ship Neon Minimal and Aurora Glass as alternates; Pocket LCD as the "retro" alternate. All use the same piece hues (except LCD marks) so the player's colour memory carries over.

---

## Section C: Borders and native-mobile patterns

Why outlined cards read as "web": web UI lacks an elevation model by default, so CSS borders/shadows delimit containers; native toolkits provide tonal surface roles and system spacing/scrim. [O/S]

1. **Use tone, spacing, then (rarely) a divider.** Order of preference: (a) spacing 16-24dp between groups; (b) tonal surface fill (surface-1 on background); (c) a 1px divider inset 16dp **only inside lists** (hairline `onSurface` at 8-12% alpha); (d) a stroke only for focus, selected-radio or input-focus states. Material 3 containers (filled/tonal cards, FAB containers, sheets) use fill and shape, not outline, as the default; outlined variants are the secondary option [S: https://m3.material.io/styles/color/system/how-the-system-works ; Compose M3 https://developer.android.com/develop/ui/compose/designsystems/material3]. Apple HIG likewise uses system grouped backgrounds and materials rather than borders [S: https://developer.apple.com/design/human-interface-guidelines/materials , /color (I did not re-verify specific quotes)].
2. **Menus:** full-bleed list rows on the background, row height 56dp, tonal pressed state (surface-2), one 16dp inset divider at most between sections, section headers in sentence case, 12sp text-secondary. Primary action = accent-filled pill, 48dp high, radius 24dp; secondary = tonal (surface-2) fill; tertiary = text-only. No outlined buttons except as a destructive-confirm secondary.
3. **HUD:** score/level/lines as bare typographic stacks (label 12sp text-tertiary above value 22-28sp text-primary, tabular numerals) on the background; no card, no border. Next-piece and Hold: a surface-1 rounded tile (radius 16dp) without stroke. Portrait: HUD above the board in one row; landscape: HUD left, next/hold right of the board, board centred (system gesture insets 24dp).
4. **Overlays/pause/game over:** scrim `#000` at 55% over the whole screen (not a gradient), centred surface-2 sheet radius 28dp, no stroke, primary pill below. Bottom sheets for settings (Material pattern) instead of nested dialogs.
5. **Settings screens:** grouped lists with the group title as a 12sp text-secondary label, rows at 56-64dp, switches (Material tonal tracks), spacing 24dp between groups; section grouping by spacing not boxes.
6. **Focus for handhelds (Retroid D-pad):** focus = surface-2 fill + 2dp accent underline or 3:1 accent indicator on the row; not a glow. [S: WCAG 1.4.11 / XAG 107 input]
7. **How native games separate UI without borders** [O, observation from the shipped games, not sourced]: Monument Valley uses flat tonal planes and wide spacing (no stroke UI); Alto's Odyssey UI is bare text over art with light/dark scrim; Threes uses flat tiles and colour fills with no borders; Mini Metro draws a thin line language on a flat background and keeps menus as flat typographic lists. Tetris Effect is a reference for feel only (rhythm, restraint in motion), not for visuals.
8. **Stroke budget:** at most 3 stroked elements per screen: focus ring, active input, and (Neon only) piece outlines. If a design review finds a 4th stroke, replace it with a tonal fill or spacing.
9. **Elevation:** dark = lighter tone (rule 19); no drop shadows in Matte Slate/Neon/Pocket LCD; Aurora uses blur, not shadow. Light skin: tonal surface + 0dp shadow, scrim for modals.

---

## Section D: Sources
- WCAG 2.2 SC 2.3.1 (flash thresholds, red-flash definition, 10° field): https://www.w3.org/WAI/WCAG22/Understanding/three-flashes-or-below-threshold.html
- WCAG 2.2 SC 1.4.3 contrast minimum: https://www.w3.org/WAI/WCAG22/Understanding/contrast-minimum.html
- WCAG 2.2 SC 1.4.11 non-text contrast (3:1): https://www.w3.org/WAI/WCAG22/Understanding/non-text-contrast.html
- Xbox Accessibility Guideline 102 (contrast): https://learn.microsoft.com/en-us/xbox/accessibility/xbox-accessibility-guidelines/102
- XAG 104 (colour): https://learn.microsoft.com/en-us/xbox/accessibility/xbox-accessibility-guidelines/104
- XAG 118 (photosensitivity, Harding FPA, spatial pattern >10%/20%): https://learn.microsoft.com/en-us/xbox/accessibility/xbox-accessibility-guidelines/118
- Game Accessibility Guidelines, colour: https://gameaccessibilityguidelines.com/ensure-no-essential-information-is-conveyed-by-a-fixed-colour-alone ; full list https://gameaccessibilityguidelines.com/full-list
- Okabe & Ito, Color Universal Design: https://jfly.uni-koeln.de/color/
- Wong 2011, Points of view: Color blindness, Nature Methods: https://www.nature.com/articles/nmeth.1618
- Krzywinski, colour-blind palettes: https://mk.bcgsc.ca/colorblind/palettes.mhtml
- Ottosson, Oklab: https://bottosson.github.io/posts/oklab ; CSS Color 4 (oklch): https://www.w3.org/TR/css-color-4 ; Evil Martians OKLCH: https://evilmartians.com/chronicles/oklch-in-css-why-quit-rgb-hsl
- coloraide (CIEDE2000, CVD filters, contrast) https://facelessuser.github.io/coloraide/
- Material 3 colour system (tonal roles, contrast levels, halation note): https://m3.material.io/styles/color/system/how-the-system-works
- Material dark theme (M2, dark grey not black, limited accents): https://material.io/design/color/dark-theme.html ; Material dark theme on Android: https://m3.material.io/blog/android-dark-theme-tutorial ; Compose M3: https://developer.android.com/develop/ui/compose/designsystems/material3
- Apple HIG (materials, colour; not re-verified quote-by-quote): https://developer.apple.com/design/human-interface-guidelines/materials
- Cochrane review, blue-light filtering spectacles: https://www.cochrane.org/about-us/news/blue-light-filtering-spectacles-probably-make-no-difference-eye-strain-eye-health-or-sleep
- Chromostereopsis and accommodation (PMC): https://pmc.ncbi.nlm.nih.gov/articles/PMC12962248
- Dark mode, astigmatism, eye strain evidence review (secondary synthesis of Buchner/Baumgartner, Piepenbrock, Wilkins, ISO 9241-303, flicker): https://csarko.sh/research/check-your-eyes-before-your-theme
- Dark-mode/light-mode readability (CHI 2023): https://dl.acm.org/doi/10.1145/3544548.3581552
- OLED near-black / black crush: https://tftcentral.co.uk/articles/does-oled-have-a-black-crush-problem-understanding-and-testing-oled-shadow-detail
- Limits of this research: no peer-reviewed study on falling-block colour choice found; "calm chroma" caps and NEON/LCD/Aurora token values are design derivations [D] verified only for contrast and ΔE in the numbers above, not user-tested.
