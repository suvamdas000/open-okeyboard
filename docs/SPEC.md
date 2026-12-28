# Clean-Room Specification: Open O-Keyboard

> **Clean-Room Notice:** This specification documents observable architecture, data formats, protocols, and feature contracts inferred from static analysis of **Multiling O Keyboard + Emoji** (`kl.ime.oh` v2.0.1, `versionCode: 224`, `minSdk: 21`, `targetSdk: 34`) using **REA** (`rea-agents` v7.2.0 + `jadx-headless-mcp` v0.8.0), `aapt2`, `readelf`, and `dexdump`. No proprietary source code, binaries, or copyrighted assets are included or reproduced here. Any open-source implementation must be written from scratch under an OSI-approved license (e.g., Apache-2.0 or GPL-3.0).

---

## 1. High-Level Profile

| Property | Observed Value |
| :--- | :--- |
| Package | `kl.ime.oh` |
| Version | `2.0.1` (`versionCode: 224`) |
| SDK range | `minSdk: 21`, `targetSdk: 34`, `compileSdk: 34` |
| Base APK size | ~759 KB (41 files, single `classes.dex` of 632 KB) |
| Splits | 4 ABI (`arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`) + 7 locale (`ar`, `de`, `pl`, `ru`, `tr`, `uk`, `zh`) |
| Permissions | `VIBRATE`, `READ_USER_DICTIONARY`, `WRITE_USER_DICTIONARY` *(no `INTERNET` permission — 100% offline)* |
| Native library | `libjni_ime.so` (~26 KB on `arm64-v8a`), 4 JNI exports on `BinaryDictionary` |
| Class count | 52 top-level classes total |
| Assets | `assets/S.ttf` (22 KB symbol glyph font) |

---

## 2. Subsystem Architecture (Class Role Map)

The original app is structured into compact, single-responsibility modules. The table below maps each analyzed class to its architectural role so the clean-room Kotlin implementation can organize equivalent packages cleanly.

| Original Class | Clean-Room Module | Responsibility |
| :--- | :--- | :--- |
| `A` | `App` | `Application` entry point |
| `I` | `ime/KeyboardService` | `InputMethodService` lifecycle, composing/commit logic, unit/math calc, selection, actions, editor flags |
| `K` | `input/KeyboardController` | Key grid geometry, touch state machine, multi-touch, gestures/swipes, T9/2ABC, popups, shift/lock state |
| `V` | `ui/KeyboardCanvasView` | Custom Canvas renderer, dark/light theme colors, floating/docked/split geometry, wallpaper backdrop |
| `C` | `ui/CandidateBarView` | Suggestion strip renderer, drag handle, punctuation suggestions, transform bar |
| `L`, `L$JSON` | `layout/LayoutEngine` | Built-in layouts, JSON & legacy text DIY layout parser, special-key tokenization, layer switching |
| `LC` | `lang/LanguageCatalog` | Language metadata, script flags (`isCJ`, RTL, `nsp`), default layout bindings |
| `E` | `emoji/EmojiRegistry` | Emoji grid/tab parsing (`S.emj0`–`S.emj59`), UTF-16/UTF-32 surrogate handling, flag/keycap lookup |
| `S` | `prefs/SettingsStore` | `SharedPreferences` facade, wallpaper URI handling, haptic/sound settings |
| `Th`, `SP` | `theme/ThemeEngine` | 19-slot ARGB theme palettes, sliders (height, width, padding, radius, font sizes, margins) |
| `IESet`, `IE`, `IEAT`, `IEUD`, `IENW` | `io/ImportExportManager` | Import/export of settings, themes, user dictionary, autotext, next-word data, deep links |
| `CM` | `clipboard/ClipboardHistoryManager` | Bounded clipboard history (0–16 entries) with 800 ms deduplication debounce |
| `MT` | `input/ModifierTracker` | Multi-touch / sticky Shift, Alt, AltGr, Ctrl tracking |
| `Mdr` | `input/KeyModifierRules` | Rule-based key modifying (`MDFR` preference) |
| `TE` | `input/TouchEngine` | Press/long-press/repeat timers (`TE.to`, `TE.rt`) |
| `W` | `input/ComposingWord` | Active composing buffer, typed codepoints, capitalization flags, auto-correct state |
| `UD` | `ime/UndoRedoBuffer` | Editing helpers (commit/delete/undo/redo/paste) |
| `UR` | `unicode/UnicodeRules` | Script detectors, RTL/word-separator checks, PUA keycode base constants |
| `TF` | `text/TextTransforms` | Exotic/wide/circled/accent-stripping text transforms |
| `TT` | `text/TransliterationEngine` | Script/encoding/transliteration helpers |
| `BinaryDictionary`, `Dictionary`, `ExpandableDictionary`, `Suggest`, `UserDictionary` | `dict/PredictionEngine` | AOSP LatinIME-style trie dictionary, unigram/bigram scoring, user dictionary integration |
| `NW` | `dict/NextWordStore` | Bigram/next-word persistence (`Notes.CONTENT_URI`), prunes entries with frequency `< 15` |
| `UText` | `dict/UserTextProvider` | Queries optional `klye.usertext` `ContentProvider` (`TITLE like '<prefix>%'`) |
| `CC`, `Old` | `plugin/ExternalDictBridge` | Legacy ContentProvider/plugin dictionary bridge & scoring multipliers |
| `Zh`, `Ja`, `Ko`, `HK`, `HKM`, `AP`, `H` | `ime/cjk/*` | Chinese (Pinyin/Zhuyin/Cangjie/Wubi/Simp-Trad/fuzzy/Vietnamese Telex & VNI), Japanese (Romaji→Kana), Korean (Hangul Jamo), handwriting canvas (`H`) |
| `M`, `SA`, `BQS`, `VO`, `BQ`, `D`, `X` | `ui/settings/*` | Launcher/setup wizard, settings activity, quick-start/theme/size dialogs, voice trigger |
| `kl.ime.voice.*` | `voice/VoiceTrigger` | Voice IME handoff |

---

## 3. Android Manifest & Entry Points

- **IME Service:** `android.permission.BIND_INPUT_METHOD`, action `android.view.InputMethod`, metadata `android.view.im` pointing to `ime_method.xml` (`isDefault="true"`, `settingsActivity`).
- **Deep links & intents (on import/export handler):**
  - Custom URI scheme: `okeyboard://...`
  - Web share URLs: `http(s)://ok-layout.appspot.com/...`, `http(s)://okbdtheme.appspot.com/e.html?...` (when substring after `?` has `'S'` at index 3, treat as Settings/Theme; otherwise treat as DIY Layout).
  - File/content import (`ACTION_EDIT` / `ACTION_VIEW`): `content://` with `text/*` MIME imports settings; `content://` with non-text MIME sets keyboard wallpaper (intent flags bit `0` = `V.WP`, bit `1` = `V.WP.L`). `.mok.txt` files open in the import editor (Android 6+ / API 23+).
- **External package visibility (`<queries>`):** 346 `klye.plugin.*` language/dictionary packages plus `klye.usertext` and `klye.hanwriting`.

---

## 4. DIY Layout Format Specification

Modern DIY layouts are UTF-8 **JSON objects** (legacy line-delimited text format is superseded, though documented below for migration).

### 4.1 Top-Level JSON Schema

```jsonc
{
  "title": "My Layout",          // Required, non-empty trimmed string
  "topBar": [ "[TOOL]", "[EMOJI]" ], // Optional toolbar row tokens
  "hardKeyboard": { },           // Optional physical keyboard section (stubbed in v2.0.1)
  "option": { },                 // Reserved option key
  "onScreen": {                  // Required
    "prediction": {              // Optional per-layout overrides
      "swipe": true,             // Boolean: gesture/swipe prediction
      "type": true,              // Boolean: tap typing prediction
      "T9": false,               // Boolean: 2ABC/T9 mode
      "NRG": false,              // Boolean: Korean/special option
      "MT": false,               // Boolean: multi-tap mode
      "symbol": "a"              // "a" (show+alt), "b" (show only), "n" (hide)
    },
    "main": [ "...row..." ],          // Base layers (LOI)
    "sym": [ "...row..." ],
    "altGr": [ "...row..." ],
    "num": [ "...row..." ],
    "edit": [ "...row..." ],
    "fn": [ "...row..." ],
    "shifted": [ "...row..." ],       // Shifted layers (LOIS)
    "symShifted": [ "...row..." ],
    "altGrShifted": [ "...row..." ],
    "numShifted": [ "...row..." ],
    "editShifted": [ "...row..." ],
    "fnShifted": [ "...row..." ],
    "shiftedAuto": "main" // Optional: layer name string OR array of row strings
  }
}
```

### 4.2 Row Syntax & Width Modifiers

- Each row is a string of single characters and/or bracketed tokens.
- **Consecutive `[]` spacers** immediately after a key expand that key's width (1 to 9 extra units; internally encoded as control chars `\u0001`–`\u0009`).
- **Default bottom rows:**
  - `BR1`: `[TOOL][ALTGR:,][Space][][][SYM:.][Enter]`
  - `BR2`: `[TOOL][SHIFT][ALTGR:,][Space][][SYM:.][DEL][Enter]`
  - `BR3`: `[TOOL][ALTGR:,][Space][][][][][SYM:.][Enter]`
- **On the last row of `main`**, literal `,` and `.` may be substituted with the active locale's configured `altch` and `symch`.
- **Escaping tokens:** `[Sep:]` (empty separator), escaped colon/left-bracket/right-bracket tokens.

### 4.3 Parameterized Dynamic Tokens

Internally mapped to Unicode Private Use Area (PUA) base offsets (`UR.c*`):

| Token Prefix | PUA Base (dec / hex) | Purpose |
| :--- | :--- | :--- |
| `[APP:...]` | `61184` / `0xEF00` | Launch app / shortcut |
| `[LAYOUT:...]` | `61440` / `0xF000` | Switch to specific layout |
| `[LANG:...]` | `61696` / `0xF100` | Switch to specific language (e.g. `LANG:en`, `LANG:00`) |
| `[1+4:...]` | `61952` / `0xF200` | 1+4 directional key cluster |
| `[3+2:...]` | `62208` / `0xF300` | 3+2 directional key cluster |
| `[MC:...]` | `62464` / `0xF400` | Macro (e.g. `MC:h:mm:time`, `MC:MMM/d/yyyy:date`) |
| `[ALTGR:...]` | `62720` / `0xF500` | AltGr key with custom label/char (e.g. `[ALTGR:,]`) |
| `[SYM:...]` | `62976` / `0xF600` | Symbol layer key with custom label/char (e.g. `[SYM:.]`) |
| `[123:...]` | `63232` / `0xF700` | Number layer key |
| `[TR:...]` | `58112` / `0xE300` | Text transform / translation trigger |
| `[FN:...]` | `58368` / `0xE400` | Fn layer key |
| `[MT:...]` | `58624` / `0xE500` | Multi-tap key group |
| `[XK:...]` | `58880` / `0xE600` | Extended key |
| `[EDIT:...]` | `59136` / `0xE700` | Edit/arrow layer key |
| `[EMJ:...]` | `59648` / `0xE900` | Emoji group/key (`[EMJ:00]`–`[EMJ:59]`) |
| `[4D:...]` | `64000` / `0xFA00` | 4D/8D directional swipe key (up to 9 positions: tap, L, U, R, D, UL, UR, DL, DR; may embed tokens like `[COPY]`, `[UP]`, `[LB]`) |

*(Note: For a clean-room implementation, represent parsed keys as a typed Kotlin sealed class `KeySpec` rather than overloading PUA `Char` values, while keeping an import/export converter for legacy JSON tokens.)*

### 4.4 Built-In Special Key Tokens (93 Tokens)

Case-insensitive (original and uppercase matched); internally mapped to `0xF800` + index (`0`..`92`):

| Range | Tokens |
| :--- | :--- |
| `0–11` | `F10`, `F11`, `F12`, `F1`, `F2`, `F3`, `F4`, `F5`, `F6`, `F7`, `F8`, `F9` |
| `12–25` | `Ctrl`, `Alt`, `Esc`, `Tab`, `Home`, `End`, `PgUp`, `PgDn`, `Insert`, `Break`, `Fn`, `ScrLck`, `NumLck`, `FDel` |
| `26–37` | `Copy`, `Paste`, `Cut`, `All`, `Shift`, `Enter`, `WDel`, `SysRq`, `Space`, `Caps`, `Voice`, `Del` |
| `38–47` | `εχ๑тïς`, `ｗｉｄｅ`, `ⓐⓑⓒ`, `ã→a`, `Translate`, `Lock`, `Undo`, `Redo`, `Clipboard`, `Tool` |
| `48–58` | `Search`, `Left`, `Right`, `Up`, `Down`, `Hide`, `123`, `Sym`, `AltGr`, `Edit`, `Emoji` |
| `59–70` | `LB`, `RB`, `Info`, `Shift-X`, `Sym-X`, `IME`, `Langs`, `Layouts`, `Lang`, `Correct`, `Predict`, `ACap` |
| `71–85` | `Punct`, `InSp`, `W.Right`, `W.Left`, `S.Color`, `Q.Import`, `S.Word`, `CO:0`, `CO:1`, `CO:2`, `CO:3`, `CO:4`, `CO:5`, `CO:6`, `Q.Export` |
| `86–92` | `Pause`, `Save`, `Cursor`, `Colon`, `MT`, `T9`, `SIZE` |

*(Additional replacement array `f9` maps multi-char tokens to `0xF900+`.)*

### 4.5 Legacy Text DIY Format

Plain-text layouts starting with something other than `{`:
- Wrapped in `OK_Layout..._Begin\n...OK_Layout...` (optional `NAME:...` header).
- Optional directives: `BigKey`, `Type:BigKey`, `Type:123`, `Sub:shift`, `Sub:ZY2`, `Type:Multi-letter`, `BottomRow:...`.
- Remaining lines represent rows across layers (4 rows per layer, auto-uppercased when shifted rows are empty).

---

## 5. Theme & Settings Import/Export Format

### 5.1 Wire / File Format

```text
OK_Settings_Begin
__<key>::<escaped_value>::<type>
...
OK_Settings_End
```

- **Delimiter 1:** `__` (line prefix)
- **Delimiter 2:** `::` (field separator)
- **Escaping (encode order / reverse on decode):**
  - `' '` ↔ `%20`
  - `'\n'` ↔ `%0A`
  - `'__'` ↔ `%5F%5F`
  - `'::'` ↔ `%3A%3A`
- **Type tags:**
  - `B`: Boolean (`t`/`f` prefix)
  - `F`: Float
  - `I`: Int
  - `L`: Long
  - `S`: String
  - `X`: Unsigned 32-bit ARGB hex integer (used for all `V.co*` color keys)
- **Theme-only export filter:** Includes only keys containing `V.co`, `K.ra`, `V.FB`, `K.fs`, `K.rx`, `K.gh`, or `K.gw` (and always excludes `Sy1` and `kmj` keys).

### 5.2 The 19 Theme Color Slots (`V.co0`–`V.co18`)

| Slot | Name | Dark Preset (`co0`) | Light Preset (`co1`) |
| :--- | :--- | :--- | :--- |
| 0 / `co=1` | Background | `#E00A191E` | `#F4E8EADD` |
| 1 / `co=2` | Key1 | `#00000000` | `#FF000000` |
| 2 / `co=3` | Text1 | `#FFFFFFFF` | `#FFFFFFFF` |
| 3 / `co=4` | Key2 | `#00FFFFFF` | `#FFFFFFFF` |
| 4 / `co=5` | Text2 | `#FF63757C` | `#FF595B59` |
| 5 / `co=6` | Highlight | `#FF99D6D1` | `#FFFF7500` |
| 6 / `co=7` | Key1 Shadow | `#00000000` | `#00000000` |
| 7 / `co=8` | Text1 Shadow | `#02000000` | `#00000000` |
| 8 / `co=9` | Key2 Shadow | `#00000000` | `#FF000000` |
| 9 / `co=10` | Text2 Shadow | `#00000000` | `#00000000` |
| 10 / `co=11` | Popup | `#77000000` | `#FFFF7500` |
| 11 / `co=12` | Popup Text | `#FFFFFFFF` | `#FFFFFFFF` |
| 12 / `co=13` | Suggestion Bar | `#3D000000` | `#000A0000` |
| 13 / `co=14` | Suggestion Bar Text | `#FFBFBFBC` | `#00000000` |
| 14 / `co=15` | Sub-text1 | `#AAADC4D3` | `#00000000` |
| 15 / `co=16` | Sub-text2 | `#00000000` | `#00000000` |
| 16 / `co=17` | Space Bar | `#3F96B7C4` | `#00000000` |
| 17 / `co=18` | Space Bar Text | `#00000000` | `#00000000` |
| 18 / `co=19` | Suggestion Highlight | `#00000000` | `#00000000` |

### 5.3 Key Geometry & Appearance Settings

- `K.gh` (key height), `K.gw` (key width), `K.pd` (padding), `K.th1` (row/keyboard spacing), `K.rx` (corner radius, scaled 0–30)
- `K.fs` (main label size, offset 50), `K.fs2` (sub-label size, offset 50)
- `V.bh` (bottom height), `V.bm` (bottom margin), `V.tm` (top margin), `V.brh` (suggestion bar height)
- `V.dt` (dark theme toggle), `V.fd` (floating keyboard), `V.fb` (frame/border), `V.wp` (wallpaper enabled)
- `K.sal1` / `K.sh` (show alt/sub labels), `K.auc` (auto-uppercase display), `K.skb` (shift at bottom), `K.ls` (long space bar)

---

## 6. Emoji Subsystem

- **Custom/tabbed emoji structure:** `E.p(data)` splits built-in data on `\n__NEXTROW__\n` (rows) and `\n__NEXT__\n` (tabs/pages). Each group index `0..59` can be overridden via preference `S.emj0`..`S.emj59` (newline-delimited glyphs; `S.emj0` = recents/favorites).
- **Optional iOS/image emoji mapping (`EMJ.ios`):**
  - Surrogate pairs decoded to UTF-32 codepoint via `((hi - 0xD800) << 10) | (lo - 0xDC00) | 0x10000`.
  - Regional indicator flag pairs (`U+1F1E6`..`U+1F1FA`, i.e., `127462`..`127482`) map to `e/<3-digit>.png`; other supplementary emoji map to `o/<codepoint>.png`; keycap digits `0–9`/`#` map to `e/<3-digit>.png`.
- **Clean-room recommendation:** Use Android's standard `EmojiCompat` / system emoji font + Unicode Emoji JSON catalog (CLDR) instead of shipping proprietary PNGs, while still supporting custom `S.emj0`–`S.emj59` import/export.

---

## 7. Prediction, Dictionary & Plugin Ecosystem

### 7.1 Native Trie Engine (`libjni_ime.so`)

Unstripped symbols confirm an **AOSP LatinIME `Dictionary` C++ trie** engine with 4 JNI methods on `BinaryDictionary`:
- `getFreq`, `getSuggestionsNative`, `isValidWordNative`, `toAccentLess`
- Extensions over stock AOSP LatinIME:
  - `vo` — **Vowel-optional matching** (`I.vo`, e.g., `fbls` → `fabulous`)
  - `gml` — **Guess missing letters** (`I.gml`, e.g., `nsary` → `necessary`)
  - `mCJ` — CJK dictionary mode
  - `snrC` — swipe/gesture scoring parameter
  - `gwr(...)` — recursive/gesture word lookup
  - `toAccentLess(uint16_t)` — diacritic folding

### 7.2 Scoring Multipliers (`Old.dicParam`)

| Mode | `TYPED_LETTER_MULTIPLIER` | `FULL_WORD_FREQ_MULTIPLIER` |
| :--- | :---: | :---: |
| Default | `2` | `15` |
| T9 / BigKey / Multi-letter | `1` | `50` |
| Script mode `66` | `1` | `30` |
| Script mode `67` | `4` | `30` |
| Script mode `90` | `6` | `51` |
| Other special scripts | `3` | `10` |

### 7.3 Language Plugin Loading Protocol

1. Resolve installed plugin APK `klye.plugin.<lang>` via `createPackageContext`.
2. Look up raw dictionary resource in order: `res/raw/m2` → `res/raw/t` (traditional) → `res/raw/main`.
3. Use `pluginPkg.substring(12)` (the `<lang>` suffix) as the `UserDictionary` locale key.
4. For optional `klye.usertext` autotext/snippets: query `Notes.CONTENT_URI` with `TITLE LIKE '<prefix>%'` and score `3_888_888 / (max(0, title.length - typed.length) + 50)`.
5. For **Next-Word Prediction** (`I.nwp`): persist bigram counts locally (Room/SQLite in the clean-room app) and prune entries with count `< 15`.

*(Clean-room recommendation: For open-source contributors, support standard **AOSP binary `.dict`** / **Fcitx/Rime** / plain word-frequency lists downloaded on demand or bundled via modular Gradle packs, plus optional read-only compatibility with existing installed `klye.plugin.*` packs if users already have them.)*

---

## 8. Input Features Checklist (Complete Parity Target)

- **Core IME:** Full `InputMethodService`, composing span, cursor movement, Undo/Redo, Cut/Copy/Paste/Select All, Enter action override (`I.es`), password field handling (`I.pw`, `I.pwlm`).
- **Gestures & Swipes:** Single-touch 4-way shortcuts (`K.sc1` / `K.gs00–03`), multi-touch 4-way shortcuts (`K.sc2` / `K.gs10–13`), slide-and-hold (`K.sc3` / `K.gs20–23`), gesture/swipe typing (`I.gs`, `K.gs2`), space-bar slide cursor/language (`K.scm`), slidable modifier keys (`K.sa`), long-press delay (`TE.to`) and repeat (`TE.rt`).
- **T9 / 2ABC:** Optional 9-key layout (`K.2abc`) with auto-select (`I.t9a`) and trim-to-length (`I.t9t`).
- **Inline Calculator & Unit Converter:** Triggered by `=` / `⇟` (`(1+2)*3=?`), plus inline conversions: `lb`↔`kg` (`2.20462`), `m`/`cm`→`ft'in"` (`3.28084`), `℃`↔`℉` (`×1.8 + 32`).
- **Clipboard History:** Bounded ring buffer (`CM.sz` 0–16), 800 ms duplicate-event debounce, popup picker (`CM.pp`).
- **Physical Keyboard:** Volume-key cursor (`PK.vk`), sticky modifiers (`PK.stk`), `Shift+Space` toggle OSK (`PK.tk`), `Shift+Backspace` toggle language (`PK.tl`), `Alt+Space/Enter/Backspace` custom bindings, key remapping (`PK.rk`), AltGr (`PK.agk`), key-modifying rules (`MDFR`).
- **Text & Domain Helpers:** Auto-capitalization (`I.aA`), double-space substitution (`I.sp2`), punctuation formatting (`I.AP`), email/domain suggestions (`S.dm`, `S.at`), shake actions (`I.shk`, `I.shs`), exotic/wide/circled/strip-accents transforms.
- **CJK / Indic / RTL Plugins:** Chinese Pinyin/Zhuyin/Cangjie/Wubi + fuzzy Pinyin (`Ch/Zh/Sh→C/Z/S`, `N→L`, `Hu→F`, `ng→n`) + fuzzy Zhuyin (`ㄓㄔㄕ→ㄗㄘㄙ`, `ㄋ→ㄌ`, `ㄏㄨ→ㄈ`, nasal finals); Japanese Romaji→Hiragana/Katakana; Korean Hangul Jamo composition; Vietnamese Telex/VNI; handwriting pad integration.

---

## 9. Recommended Open-Source Project Structure

```text
open-okeyboard/
├── app/                      # Android app module (Kotlin + View/Canvas IME, zero internet perm)
│   └── src/main/java/org/openokeyboard/
│       ├── ime/              # OpenOKeyboardService, EditorState, UndoBuffer, InlineCalc
│       ├── layout/           # LayoutModel, JsonLayoutParser, LegacyTextParser, TokenRegistry
│       ├── input/            # TouchController, GestureRouter, ModifierState, PhysicalKeyMapper
│       ├── ui/               # KeyboardCanvasView, CandidateBarView, FloatingWindow, PopupOverlay
│       ├── theme/            # ThemePalette (19 slots), SettingsIo (OK_Settings_Begin/End)
│       ├── emoji/            # EmojiCatalog, EmojiGridController, EmojiCompatRenderer
│       ├── clipboard/        # ClipboardHistoryStore (bounded, debounced)
│       ├── dict/             # TrieDictionary (Kotlin/Rust), SuggestionRanker, NextWordDb, UserDict
│       ├── lang/             # LanguageRegistry, CjkComposers (Zh/Ja/Ko/Vi), RtlHelpers
│       └── settings/         # Modern Compose/Preference UI, DIY Layout Editor, Theme Studio
├── layouts/                  # Community-contributed JSON layouts (Apache-2.0 / CC0)
├── themes/                   # Community-contributed .oktheme files
├── docs/
│   ├── SPEC.md               # This clean-room specification
│   ├── DIY_LAYOUT_GUIDE.md   # Contributor guide for JSON layouts & [4D:] / [MC:] tokens
│   └── CONTRIBUTING.md       # Clean-room rules & PR guidelines
└── tests/                    # JUnit tests for layout parser, settings codec, calc, trie, CJK
```

### Suggested Licensing & Contribution Model
- **Code:** Apache-2.0 or GPL-3.0 (GPL-3.0 if you want copyleft or want to borrow ideas/dictionaries from HeliBoard/FlorisBoard; Apache-2.0 for maximum reuse).
- **Community layouts & themes:** Separate `layouts/` and `themes/` folders with JSON Schema validation in CI so non-Android contributors can submit PRs for new languages, layouts, and themes directly on GitHub.
- **No `INTERNET` permission:** Preserve Multiling O Keyboard's core privacy guarantee by keeping the APK 100% offline.

---

## 10. Evidence & Limitations

- All static observations were collected from `/home/antigravity/rea-work/apkm/base.apk` (SHA-256 `3c7f440162ed13e29df14a1a33ce4169863d99ba5354590fe222a0485c1312a6`) and `split_config.arm64_v8a.apk` (`libjni_ime.so`).
- **Artifacts saved in `/home/antigravity/rea-work/evidence/`:**
  - `package.json`, `classes.json`, `classes_summary.jsonl`, `AndroidManifest.xml`
  - `res_dumps/` (`prefs.xmltree.txt`, `prefs_readable.txt`, `resources.txt`, `strings.txt`)
  - `methods/` (targeted REA decompilations of `IESet`, `L`, `L$JSON`, `Th`, `Old`, `CC`, `E`, `CM`, `NW`, `UText`, `SP`, `I.calc`)
- **Known limitations:** Dynamic runtime behavior, `klye.plugin.*` external APKs, and the exact binary trie byte layout of `m2`/`main` dictionary files (other than matching AOSP LatinIME v1/v2 `Dictionary`) were not executed or tested against live plugin APKs.
