# Lunapad

A fast, simple notes app for Android, dressed in the Windows XP "Luna" look.

<p align="center">
  <img src="docs/screenshots/list-blue.png" width="180" alt="Note list in Blue, over the Green Hill wallpaper">
  <img src="docs/screenshots/list-olive.png" width="180" alt="Note list in Olive Green, over the Harvest wallpaper">
  <img src="docs/screenshots/list-silver.png" width="180" alt="Note list in Silver, over the Azure wallpaper">
  <img src="docs/screenshots/list-noir.png" width="180" alt="Note list in Royale Noir, over the Moonrise wallpaper">
</p>
<p align="center">
  <img src="docs/screenshots/editor-blue.png" width="180" alt="Editor with headings, bullets and a checklist">
  <img src="docs/screenshots/start-menu.png" width="180" alt="The Start-menu style main menu">
  <img src="docs/screenshots/display-properties.png" width="180" alt="Display Properties, choosing a wallpaper">
  <img src="docs/screenshots/boot.png" width="180" alt="The start-up screen">
</p>

<p align="center"><a href="https://github.com/AYJAYY/lunapad/releases/latest"><b>Download the latest APK</b></a></p>

- **Instant search** over every note (SQLite full-text search)
- **Pinned + recent**, no folders to manage
- **The first line is the title**, shown large
- **A real rich-text editor**, like modern Notepad: bold, italic, underline, strikethrough, code, three heading sizes, bullets, numbered lists, tappable checklists, quotes, tables and clickable links. You never see a formatting symbol, and backspace can't break anything.
- **Plain Markdown under the hood**: notes are saved as Markdown, so search, backups and *Share as Markdown* stay portable. *Share as text* sends a clean copy.
- **Undo / redo**, autosave, swipe to pin or delete (with undo)
- **Export / import** a JSON backup
- **Four XP colour schemes**: Blue, Olive Green, Silver and Royale Noir, each with its own desktop wallpaper behind your notes (original paintings, rendered by `tools/wallpapers/render.py`), picked in a *Display Properties* dialog
- **The whole XP kit**: a Start-menu style main menu, XP buttons, scrollbars, message boxes, an About box and a brief start-up screen (can be turned off)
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
- `doc/`: the document model (`Doc.kt`), the editing engine (`RichEdit.kt`) and Markdown load/save (`MarkdownCodec.kt`), plain Kotlin with unit tests
- `ui/editor/`: the editor screen, the styled text field with list markers in the margin, and tables
- `ui/theme/`: the four colour schemes, wallpapers, the logo, and the XP controls (buttons, title bar, dialogs, tabs, scrollbars, balloons, toolbar)
- `ui/`: the Start menu, Display Properties, About box and start-up screen
- `tools/wallpapers/`: the script that renders the wallpapers (`python tools/wallpapers/render.py`, needs numpy and Pillow)

Windows XP is a trademark of Microsoft. Lunapad is an independent project inspired by its look; it contains no Microsoft code or assets.
