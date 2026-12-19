# Lunapad

A fast, simple notes app for Android, dressed in the Windows XP "Luna" look.

<p align="center">
  <img src="docs/screenshots/list-light.png" width="200" alt="Note list, light theme">
  <img src="docs/screenshots/editor-light.png" width="200" alt="Editor with headings, bullets and checklist, light theme">
  <img src="docs/screenshots/list-dark.png" width="200" alt="Note list, dark theme">
  <img src="docs/screenshots/editor-dark.png" width="200" alt="Checklist in the editor, dark theme">
</p>

<p align="center"><a href="https://github.com/AYJAYY/lunapad/releases/latest"><b>Download the latest APK</b></a></p>

- **Instant search** over every note (SQLite full-text search)
- **Pinned + recent**, no folders to manage
- **The first line is the title**, shown large
- **Formatting that looks like formatting**: bold, italic, strikethrough, code, headings, bullets, quotes and tappable checklists. Notes are stored as plain Markdown; tick *Markdown* in the editor to see the source.
- **Undo / redo**, autosave, swipe to pin or delete (with undo)
- **Export / import** a JSON backup
- Light (Luna Blue) and dark (Royale Noir) themes
- Quick Settings tile and launcher shortcut for a new note

## Build

Requires JDK 17 and the Android SDK (API 35).

```
./gradlew assembleDebug          # debug APK
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleRelease        # release APK (see signing below)
```

Release signing reads `keystore.properties` in the project root (not committed):

```
storeFile=/path/to/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Without it, `assembleRelease` produces an unsigned APK.

## Code map

- `data/`: Room database, full-text search, backup format
- `ui/list/`: note list, search, swipe actions
- `ui/editor/`: editor, Markdown parsing (`Markup.kt`), live styling, formatting logic
- `ui/theme/`: Luna palette and the XP controls (buttons, title bar, balloons, toolbar)

Windows XP is a trademark of Microsoft. Lunapad is an independent project inspired by its look; it contains no Microsoft code or assets.
