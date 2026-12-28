# Open O-Keyboard

A **clean-room, open-source** Android Input Method Editor inspired by **Multiling O Keyboard + Emoji**, written from scratch in Kotlin with **zero `INTERNET` permission** so everyone can inspect, customize, and contribute.

## Why Open O-Keyboard?
**Multiling O Keyboard + Emoji** (`kl.ime.oh`) was last updated in **February 2025** and is no longer actively maintained. On modern Android versions (Android 14/15+), the original closed-source app has started breaking down—suffering from **keyboard layout/sizing glitches, edge-to-edge inset overlaps, and unpatched bugs** with no source code available for the community to fix.

Open O-Keyboard rebuilds the experience cleanly from scratch in Kotlin so it remains fast, 100% offline, and maintainable for current and future Android releases.

## Features Implemented (v0.3.2-alpha.1)

| Subsystem | Capabilities |
| :--- | :--- |
| **Core Keyboard & Styles** | Custom hardware-accelerated `Canvas` IME, **6 visual styles** (Minimal/Borderless default, Flat, Outlined, Raised 3D, Pill, High Contrast), **19-slot ARGB theme engine**, 7 curated presets (**O-Slate default**, O-Dark Teal, O-Light Clean, AMOLED Black, Material Slate, Ocean Blue, Retro Amber), **compact Theme Picker dialog** with live mini-keyboard previews, custom wallpaper with dim slider, vector Canvas icons (zero missing glyphs!), smart `Enter` icon (`Search`/`Send`/`Go`/`Next`/`Done`/`Return`), edge-to-edge `WindowInsets` bottom padding. |
| **Size, Float & Split** | Live interactive **Move & Resize overlay** (`⤢ Size|Pos`), **Floating mode** (width 55–100%, offset, bottom margin), **Split keyboard mode** (adjustable center gap), row height, horizontal/vertical key gaps, outer padding, corner radius, font/sub-label sizes, bold, all-caps, long spacebar, shift-at-bottom. |
| **Gestures & Input** | Multi-touch pointer tracking, **Spacebar slide** (move cursor OR switch language/layout), **Backspace swipe** (delete word / cursor slide) + accelerating repeat, **slidable modifiers** (`Shift`/`Sym`/`AltGr`/`Ctrl`/`Fn`), long-press alternate character popup strip (clamped cleanly to screen width!), long-press to lock modifiers, **4D/8D directional swipe keys** (`[4D:abcdefghi]` incl. embedded tokens like `[COPY]`/`[UP]`), **glide/swipe typing** with live trail, 2-finger swipe shortcuts, key preview popup, configurable haptics (`0–100%`) & click sounds (`0–100%`). |
| **Tool Grid (`⚙`)** | Iconic **4×5 (20-tile) Tool Menu** inside the keyboard: Settings, Themes, Size\|Pos, Float, Split, Languages, Layouts, Emoji, Clipboard, Text Tricks, Edit Mode, 123 Numpad, Fn/Termux, Predict, AutoCorrect, Swipe, Voice, IME Switcher, Hide, Back. |
| **Prediction & Smart Typing** | Offline English dictionary (`res/raw/words_en.txt`), prefix completion, Damerau-Levenshtein typo correction, **vowel-optional matching** (`fbls → fabulous`), **guess missing letters** (`nsary → necessary`), **glide/swipe path matching**, **next-word bigrams** + auto-learning + long-press suggestion to save/remove, auto-capitalization, double-space substitution (`. `), punctuation formatting, backspace-to-undo-autocorrect, email/URL domain chips, password privacy, auto-Numpad on number/phone fields. |
| **Inline Calc & Units** | Live suggestion chip for arithmetic (`(1+2)*3=` → `9`, proper precedence/parens/powers/%) and unit conversions (`lb↔kg`, `m/cm→ft'in"`, `℃↔℉`, `km↔mi`). |
| **Emoji, Clipboard & Tricks** | **11-category Emoji panel** (Recents, Smileys, People, Nature, Food, Travel, Activity, Objects, Symbols, Flags, Kaomoji, Math/Currency/Greek) + **custom `S.emj0–59` slots**; **Clipboard history** (0–16 bounded buffer, 800 ms debounce, pin/delete/clear); **20 Text Transforms** (`εχ๑тïς`, `ｗｉｄｅ`, `ⓐⓑⓒ`, `ã→a`, `CAPS`, `lower`, `Title`, `🇧🇮🇬`, `uʍop`, `S̶t̶r̶i̶k̶e̶`, `U͟n͟d͟e͟r͟`, `Sᴍᴀʟʟ`, `𝐁𝐨𝐥𝐝`, `𝐼𝑡𝑎𝑙𝑖𝑐`, `a|b|c`, `a.b.c`, `a~b~c`, `a_b_c`, `Dͦoͮb`) for selection, last word, OR live typing mode. |
| **22 Built-in Layouts + DIY** | English (QWERTY, QWERTY+123, Dvorak, Colemak, Workman, 4D Compact, 2ABC/T9, Developer/Termux Fn), Hindi (Devanagari), Bengali, Spanish, French (AZERTY), German (QWERTZ), Portuguese, Turkish, Polish, Russian, Ukrainian, Arabic (RTL), Greek, Vietnamese (**Telex & VNI** live composer), plus full **DIY JSON** & **legacy `OK_Layout_Begin`** editor! |
| **Physical Keys & Backup** | Volume-key cursor, `Shift+Space` toggle OSK, `Shift+Backspace` switch language, Dvorak/Colemak/QWERTZ hardware remap, `OK_Settings_Begin/End` full & theme-only import/export, deep-link handlers (`okeyboard://`, `okbdtheme.appspot.com`, `ok-layout.appspot.com`, `content://` `text/*`). |

## Project Layout
- `app/` — Kotlin Android IME app & unit tests
- `layouts/` — Community-contributed JSON layouts ([PRs welcome!](layouts/))
- `themes/` — Community `.oktheme` files ([PRs welcome!](themes/))
- `docs/SPEC.md` — Clean-room architectural & format specification

## Download Test APK
Every push to `main` builds and uploads **`open-okeyboard-debug-apk`** under **GitHub Actions → Artifacts**.

## Building Locally
```bash
./gradlew testDebugUnitTest assembleDebug
```

## Clean-Room Policy
All source code and assets in this repository are original or OSI-licensed. Do **not** commit proprietary code, binaries, or copyrighted assets from closed-source APKs.
