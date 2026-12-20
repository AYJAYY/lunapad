# Lunapad

A fast, simple notes app for Android and the web, dressed in the Windows XP "Luna" look.

<p align="center">
  <img src="docs/screenshots/list-blue.png" width="180" alt="Note list in Blue, over the Coastline wallpaper">
  <img src="docs/screenshots/list-olive.png" width="180" alt="Note list in Olive Green, over the Harvest wallpaper">
  <img src="docs/screenshots/list-silver.png" width="180" alt="Note list in Silver, over the Still Water wallpaper">
  <img src="docs/screenshots/list-noir.png" width="180" alt="Note list in Royale Noir, over the Midnight wallpaper">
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
- **Four XP colour schemes**: Blue, Olive Green, Silver and Royale Noir, each with its own desktop wallpaper behind your notes (original paintings, in portrait and landscape), picked in a *Display Properties* dialog
- **The whole XP kit**: a Start-menu style main menu, XP buttons, scrollbars, message boxes, an About box and a brief start-up screen (can be turned off)
- Quick Settings tile and launcher shortcut for a new note
- **Optional sync and a web app**: sign in with Google to keep notes the same on every device and edit them in a browser, on a server you run yourself (see below). Without signing in, nothing leaves the phone.

## Sync and the web app

The `server/` folder is a small Node.js program: it stores notes for the Google accounts you allow, and serves the web version of Lunapad (`web/`) with the same editor, schemes and wallpapers. Sync is per note and never loses an edit: if a note changed in two places at once, both versions are kept, the second as a *conflicted copy*.

Notes are stored on the server as plain text (protected by HTTPS and Google sign-in), so the server's owner can read them. Run it yourself: [docs/self-hosting.md](docs/self-hosting.md).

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

Sync settings go in `local.properties`: `lunapad.googleClientId=…` (your OAuth web client ID), and optionally `lunapad.syncUrl=https://your.server` (default `https://luna.bullserv.dev`) or, for debug builds against a local server, `lunapad.debugSyncUrl=http://10.0.2.2:8787`.

The server: `cd server && npm install && npm test`, and `DEV_LOGIN=1 npm start` for a local test server with a test sign-in.

## Code map

- `data/`: Room database, full-text search, backup format
- `ui/list/`: note list, search, swipe actions
- `doc/`: the document model (`Doc.kt`), the editing engine (`RichEdit.kt`) and Markdown load/save (`MarkdownCodec.kt`), plain Kotlin with unit tests
- `ui/editor/`: the editor screen, the styled text field with list markers in the margin, and tables
- `ui/theme/`: the four colour schemes, wallpapers, the logo, and the XP controls (buttons, title bar, dialogs, tabs, scrollbars, balloons, toolbar)
- `ui/`: the Start menu, Display Properties, About box and start-up screen
- `sync/`: the sync protocol, Google sign-in and the sync manager; `ui/SyncDialog.kt` is *Synchronize…*
- `server/`: the sync server (Express + SQLite), with tests
- `web/`: the web app (no build step); `web/js/codec.js` is a port of the Markdown codec, checked against the Kotlin one with the shared cases in `shared/codec-cases.json`
- `deploy/`: systemd units, an nginx site and a deploy script
- `tools/wallpapers/`: `import.py` swaps in your own wallpaper pictures; `render.py` painted the earlier ones (running it overwrites the current set) (`python tools/wallpapers/import.py hill picture.png`), needs Pillow

Windows XP is a trademark of Microsoft. Lunapad is an independent project inspired by its look; it contains no Microsoft code or assets.
