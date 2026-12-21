# NOVEX CLIENT — Feature Inventory and Development Specification

**Project:** NOVEX CLIENT
**Android application ID:** `com.novex.client`
**Current source version:** 0.8.0
**Platform:** Android launcher for the separately installed Minecraft Bedrock app

> IMPORTANT FOR DEVELOPERS: This document describes what is implemented in source version 0.8.0 and the remaining backlog. Do not represent planned items or unavailable Minecraft integrations as implemented. NOVEX opens the separately installed game; it does not embed into or modify Minecraft. No process injection, hidden memory reading, anti-cheat bypass, or unauthorized game control is included.

## A. Implemented in source version 0.8.0

### 1. Auction Assistant — partially implemented
- Text field for item name.
- Manual entry of comparable auction prices.
- Median calculation from the entered positive numeric prices.
- Price adjustment slider from -30% to +30%.
- Recommended price calculation.
- Confirmation-preference checkbox in the UI.
- Copies `/ah sell <recommended-price>` to the Android clipboard.
- Clear item name and entered prices.

**Limitations:** Item identification is manual. Auction prices are not fetched from a server or website. The app does not execute the command in Minecraft. The confirmation checkbox is currently a UI preference and does not perform an in-game sale workflow.

### 2. Command Hotkeys — implemented
- Add a named command shortcut.
- Validate that the command starts with `/`.
- Display saved shortcuts.
- Copy a shortcut command to the clipboard.
- Delete a shortcut.
- Persist shortcuts locally using Android SharedPreferences.

**Limitation:** Commands are copied, not injected or sent to Minecraft.

### 3. Map Markers — implemented as a local list
- Add a marker with a name.
- Enter X, Y, Z coordinates.
- Validate three numeric coordinate values.
- Display and delete saved markers.
- Persist markers locally using SharedPreferences.

**Limitation:** Markers are not rendered over the Minecraft world and do not track player position.

### 4. Settings — partially implemented
- Language selector: Russian, Kyrgyz, English.
- Fast Drop toggle.
- Drop Delay slider (0.2–1.5 seconds).
- Performance mode selector: Performance, Balanced, Battery Saver.
- Event HUD toggle.
- Advanced Minimap toggle.
- Underground View toggle.
- Language and settings preferences persist locally.

**Limitations:** All three languages cover app UI, but Fast Drop does not change Minecraft touch handling. Event HUD has no event feed. Minimap and Underground View are preference controls only; no world or chunk data is read.

### 5. Resource Pack Manager — local catalog and handoff
- Imports ZIP-based `.mcpack`, `.mcaddon`, and `.zip` archives selected through Android's document picker.
- Reads `manifest.json` name/version and `pack_icon.png` when present.
- Lists imported packs with enable/disable preferences and NOVEX-local priority ordering.
- Persists pack metadata and user selections.
- Shares the selected archive with Android apps so the user can choose Minecraft.

**Limitations:** Switches and ordering only define NOVEX's desired queue; they do not activate/deactivate packs in Minecraft. Import handoff is not treated as successful installation, and the game state is not read back. There is no public Android/Bedrock API to change an active world's pack stack or identify the current world. Applying packs must be completed in Minecraft and commonly requires reloading/rejoining; multiplayer servers may enforce their own packs.

### 6. Minecraft compatibility and Off-hand guidance
- Checks whether the Minecraft Bedrock package is installed and displays its version when Android exposes it.
- Explains the requested Bedrock 26.70 target and makes clear that this source has not been device-tested against that version.
- Documents that Off-hand Parity is a per-world Minecraft experiment which NOVEX cannot inspect or verify.
- Provides guidance to use Minecraft's own inventory and touch controls for supported off-hand items.

**Limitations:** Android exposes no official Bedrock API for checking world experiments, injecting touch/gamepad input, or swapping the main/off hand. The app intentionally does not display a nonfunctional OFF-HAND overlay button. It also cannot detect a server/world session or claim that a swap occurred.

### 7. NOVEX launcher and app shell — implemented
- Dark Compose Material 3 interface.
- App display name remains NOVEX CLIENT.
- Custom adaptive launcher icon with an angular, lightning-styled red-magenta-blue N mark shared with the floating button.
- Launcher home screen with Minecraft installation/version status.
- Launch button opens the installed Minecraft Bedrock app as a separate Android application.
- Shortcuts from the launcher home screen to Resource Packs and Settings.
- Navigation tabs: Home, Auction, Hotkeys, Markers, Resource Packs, Compatibility, Settings, Files, Skin.
- Introductory status cards.
- Android application ID `com.novex.client`.

**Limitations:** NOVEX starts Minecraft; Android does not allow this app to embed Minecraft or change its in-game settings. NOVEX setting toggles only persist NOVEX preferences.

### 8. File picker and skin editor — implemented
- The Files tab lets the user pick individual documents through Android's system picker and open them in a compatible installed app. NOVEX does not scan shared storage.
- The Skin tab imports PNG artwork, creates a 64×64 canvas, supports touch/drag pixel painting with a small color palette, and exports PNG.

**Limitations:** File access is limited to user-selected documents. The skin editor paints the raw 64×64 texture; it does not preview a 3D player model or automatically install the skin into Minecraft.

### 9. Floating N menu — implemented
- The launcher can start the separately installed Minecraft app and show an optional floating, draggable N button after the user grants Android's display-over-other-apps permission.
- Tapping N opens a scrollable panel with an auction price calculator, shortcuts to NOVEX screens, and the user's manually entered coordinates.
- The user can customize button size, panel opacity, accent color, and background blur on Android 12+; preferences are saved locally.
- The menu can be collapsed from its panel or disabled in NOVEX Settings; a persistent notification is shown while its foreground service is active.
- The auction calculator accepts manually entered prices, computes a median with an optional adjustment, and copies `/ah sell <price>` to the clipboard.

**Limitations:** This is a standard Android overlay, not an embedded Minecraft menu, and it requires the Android display-over-other-apps permission. It does not read or alter Minecraft state, inject game input, track player position, or render terrain. Coordinates and auction data are manual; commands are not sent to Minecraft. Android/device support determines whether blur is visible; opacity remains configurable independently.

## B. Agreed feature backlog — NOT IMPLEMENTED unless explicitly listed in section A

The following is the requested roadmap. These entries are specifications for future development, not claims about the current APK or source code.

### Combat
- Aim Trainer (standalone practice/training UI only).
- Aim Settings (training sensitivity/configuration).
- Crosshair Editor.
- Pixel Crosshair.
- Hit Animation (app-side visual preview only).
- Sword Swing Animation (app-side visual preview only).

### Visuals
- Player ESP — only if implemented through an authorized, server-provided or user-provided data feed; no hidden player detection.
- Chest ESP — only from authorized exposed data; no hidden-world scanning.
- Container ESP — only from authorized exposed data.
- Tracers — only for permitted markers/data; no unauthorized game overlay.
- Hit Particles — app-side preview/customization only unless a supported game API exists.
- Fog Customizer — preview/configuration only unless a supported game API exists.
- Full Bright — visual preview/settings only; no bypass of game rendering restrictions.
- Hat Visual — app-side cosmetic preview.
- Jump Ring — app-side visual preview.
- Target Line — training/preview UI only.

### HUD
- FPS Counter.
- CPS Counter.
- Armor HUD.
- Potion HUD.
- Coordinates HUD.
- Keystrokes.
- Ping Display.
- Clock HUD.
- Event HUD, backed by a verified server/event data source.

### Movement
- Auto Sprint.
- Toggle Sprint.
- ViewModel settings.
- Left Hand Settings.
- Right Hand Settings.

These require supported Minecraft/Bedrock integration to affect gameplay. Without it, provide configuration or educational UI only; do not claim they control the game.

### Inventory
- Hold Inventory.
- Inventory Helper.
- Quick Inventory.
- Fast Drop settings.

These require a supported integration to manipulate in-game inventory. A companion-only implementation must not claim to change Minecraft inventory behavior.

### Server Helpers
- Hive Helper.
- Lifeboat Helper.
- Funtime Helper.
- Auction Helper.
- Loot Helper.
- TNT Timer.
- Snowball Distance.

Use documented server APIs or user-entered data. Do not fabricate live server information. Auction Helper may use manual price entry and prepare a command for user confirmation.

### Particles
- Star Particles.
- Fog Particles.
- Particle Color.
- Particle Speed.
- Particle Density.
- Particle Direction.

These can be implemented as NOVEX app previews/settings unless a legitimate game API is available.

### Performance
- Performance Mode.
- Balanced Mode.
- Battery Saver.
- Low Graphics preferences.
- Reduce Particles.
- Reduce Animations.
- Background Optimization.
- FPS Monitor (only where measurable/available).
- Device Temperature Monitor (only when Android exposes a reliable value).
- Power Saving Settings.

**Performance requirement:** Optimize NOVEX's own UI, overlay and background workload. Offer practical Minecraft graphics/refresh-rate guidance where appropriate. Do not promise guaranteed Minecraft FPS increases or override Android thermal limits.

### Settings and profiles
- Menu Settings.
- Theme Settings.
- Animation Settings.
- Sound Settings.
- Profile Manager.
- Save Config.
- Load Config.
- Reset Settings.

### Additional agreed ideas / integration constraints
- Language support: Kyrgyz, Russian, English.
- Command Hotkeys: copy commands for user confirmation; do not send them directly into Minecraft without an authorized integration.
- Map Marker: named local X,Y,Z markers; in-world rendering requires a supported integration.
- Auction Assistant: detect held item and retrieve average market prices only if a legitimate supported integration/data source is available. Otherwise use manual item/price entry and prepare `/ah sell <price>` for explicit user confirmation.
- Event HUD: show events only from a verified source.
- Advanced Minimap / Underground View: do not claim to detect hidden blocks, ores, or structures without authorized world/chunk data.

## C. Implementation instructions
1. Read this file and `README.md` before changing the project.
2. Preserve the existing working features unless a change is required to fix a bug.
3. Implement backlog items in small, testable increments.
4. For every feature, distinguish UI mockup, locally working feature, and real Minecraft/server integration.
5. Do not add fake live data, fake status indicators, or controls that imply an integration that does not exist.
6. Update this document after each implementation: move a feature from backlog to implemented only after its code exists and has been tested.
7. Keep the app a legitimate companion app; do not add process injection, hidden memory access, anti-cheat evasion, or unauthorized automation.

## D. Current build status
- Source version: 0.8.0.
- GitHub Actions run `50817337666` completed successfully; its debug APK was verified as a valid APK archive.
- The APK has not been installed or tested on a physical Android/Minecraft device.
- The original uploaded ZIP is an Android Studio source project, not an APK.
