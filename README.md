# Open O-Keyboard

A clean-room, open-source Android Input Method Editor (`InputMethodService`) inspired by **Multiling O Keyboard + Emoji**, built from scratch in Kotlin so anyone can inspect, customize, and contribute.

## Highlights
- **100% Offline & Private:** Intentionally declares **no `INTERNET` permission** (only `VIBRATE`).
- **DIY JSON Layouts:** Compatible with Multiling O's JSON layout format (`onScreen.main`, `sym`, `altGr`, `num`, `edit`, `fn`, `*Shifted`, `[]` width spacers, `[4D:...]` 4-way swipe keys, `[LANG:...]`, `[EMJ:...]`, etc.).
- **19-Slot Theme Engine:** Supports Dark/Light presets and `OK_Settings_Begin` / `OK_Settings_End` theme import/export.
- **Automated Test APKs:** Every push to `main` builds a downloadable `open-okeyboard-debug-apk` via GitHub Actions.

## Documentation
- Clean-room architecture & format specification: [`docs/SPEC.md`](docs/SPEC.md)

## Building Locally
```bash
./gradlew testDebugUnitTest assembleDebug
```
The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Clean-Room Contribution Policy
All code and assets in this repository must be original or compatibly licensed open-source work. Do **not** submit decompiled code, proprietary binaries, or copyrighted assets from closed-source APKs.
