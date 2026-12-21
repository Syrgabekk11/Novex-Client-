# NOVEX CLIENT — Feature Inventory and Development Specification

**Project:** NOVEX CLIENT
**Android application ID:** `com.novex.client`
**Current source version:** 0.2.0
**Platform:** Android companion app for Minecraft Bedrock

> IMPORTANT FOR DEVELOPERS (including Claude): This document describes both what is implemented in source version 0.2.0 and the agreed feature backlog. Do not represent planned items as implemented. The current project is a companion app; no Minecraft process injection, hidden memory reading, anti-cheat bypass, or unauthorized game control is included.

## A. Implemented in source version 0.2.0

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
- Settings persistence exists for language, Fast Drop, delay and performance mode.

**Limitations:** Fast Drop does not change Minecraft touch handling. Event HUD has no event feed. Minimap and Underground View are preference controls only; no world or chunk data is read.

### 5. Resource Packs — file picker implemented
- Open Android document picker for a user-selected file.
- Retain read permission for the selected URI.
- Display the selected file name.

**Limitation:** The selected pack is not installed into Minecraft or modified by this app.

### 6. App shell and UI — implemented
- Dark Compose Material 3 interface.
- NOVEX CLIENT title and gradient N mark.
- Navigation tabs: Home, Auction, Hotkeys, Markers, Settings.
- Introductory status cards.
- Android application ID `com.novex.client`.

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
2. Preserve the existing working 0.2.0 features unless a change is required to fix a bug.
3. Implement backlog items in small, testable increments.
4. For every feature, distinguish UI mockup, locally working feature, and real Minecraft/server integration.
5. Do not add fake live data, fake status indicators, or controls that imply an integration that does not exist.
6. Update this document after each implementation: move a feature from backlog to implemented only after its code exists and has been tested.
7. Keep the app a legitimate companion app; do not add process injection, hidden memory access, anti-cheat evasion, or unauthorized automation.

## D. Current build status
- Source version: 0.2.0.
- The project source has not been confirmed as successfully compiled or device-tested in the current environment.
- This ZIP is an Android Studio source project, not an APK.
