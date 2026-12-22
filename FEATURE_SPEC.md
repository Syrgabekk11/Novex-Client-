# NOVEX CLIENT — Feature Inventory and Development Specification

**Project:** NOVEX CLIENT
**Android application ID:** `com.novex.client`
**Current source version:** 0.9.0
**Platform:** Android launcher for the separately installed Minecraft Bedrock app

> IMPORTANT FOR DEVELOPERS: This document distinguishes NOVEX-local tools from unavailable Minecraft integrations. NOVEX opens the separately installed game; it does not embed into or modify Minecraft. No process injection, hidden memory reading, anti-cheat bypass, or unauthorized game control is included.

## A. Implemented in source version 0.9.0

### 1. Auction Assistant — partially implemented
- Text field for item name.
- Manual entry of comparable auction prices.
- Median calculation from the entered positive numeric prices.
- Price adjustment slider from -30% to +30%.
- Recommended price calculation.
- Confirmation-preference checkbox in the UI.
- Calculates both mean and median from manually entered positive numeric prices.
- Copies `/ah sell <recommended-price>` to the Android clipboard after the confirmation preference is enabled.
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
- Explains the requested Bedrock 26.71 target and makes clear that this source has not been device-tested against that version.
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

### 10. Training, visual and HUD tool center — implemented as NOVEX-only features
- Aim Trainer runs a timed tap-target round with hit count, accuracy, target-size and sensitivity settings.
- Crosshair editor renders an adjustable local preview (color, size, gap and thickness).
- Hit and sword-swing controls trigger local animated previews with an adjustable speed and a reduced-motion option.
- Optional hit sound plays a short Android tone after a successful Aim Trainer target hit.
- Visual Lab renders a standalone preview scene. Toggles for Player ESP, Chest/Container ESP, Tracers, Hit Particles, Fog, Full Bright, Hat Visual, Jump Ring and Target Line change elements in this preview; color, scale and opacity are adjustable.
- HUD editor allows per-widget enable/disable, position, size, opacity and color for FPS, CPS, Armor, Effects, Coordinates, Keystrokes, Ping, Clock and Events. It shows a label/layout preview only; it does not fabricate game values.

**Limitations:** These are app-side training scenes, previews and saved preferences. There is no Bedrock API connection; ESP-style controls do not detect players, containers, blocks or hits and none of these settings changes Minecraft.

### 11. Controls and inventory helpers — implemented as local references
- Offhand guide explains how to use supported Minecraft Bedrock experiments and native controls; NOVEX does not show a fake item-swap button.
- Left/right-hand profile preferences, sensitivity/ViewModel reference sliders, and a nine-slot user-labeled quickbar are saved locally.
- Hold Inventory and Inventory Helper preferences are locally saved and described as reminders only.

**Limitations:** Android does not expose a supported way for NOVEX to inject touch input or alter player movement, hand selection or inventory. Auto Sprint, Toggle Sprint and other gameplay effects are not claimed.

### 12. Server tools and Particle Studio — implemented as local utilities
- Server helper cards retain user-provided notes and commands for Hive, Lifeboat, Funtime and Loot; a command can be copied explicitly.
- TNT Timer is an adjustable local countdown. Snowball Distance is calculated from user-entered speed and flight time.
- Auction Helper directs users to the manual-price calculator described above.
- Particle Studio animates a NOVEX-only preview with adjustable color, speed, density and direction and a persisted disable/reduced-effects option.

**Limitations:** No server APIs, live market/event feeds, in-world TNT detection or projectile telemetry are connected. Calculations use only values the user enters.

### 13. Performance Center and settings profiles — implemented
- Performance Center estimates NOVEX's own rendered frames, refreshes Android battery level and battery temperature when exposed, and reads system power-save/thermal status where supported.
- Performance/Balanced/Battery Saver preferences affect NOVEX's own animation/particle previews. Low-effects and frame-monitor pause options reduce NOVEX-side work.
- Profiles save/load up to 20 named NOVEX settings snapshots. Versioned JSON config import/export validates the schema, setting names, field types and file size.
- Reset clears app/menu/feature preferences while preserving imported packs, user files, hotkeys, markers and saved profiles.
- Theme settings persist a selected accent palette and apply it to the launcher UI.
- Main screens and tool controls provide Russian, Kyrgyz and English labels.

**Limitations:** Metrics are not Minecraft FPS or ping, and no Minecraft performance increase is promised. Battery temperature may be unavailable. No background service runs for the local FPS estimate.

## B. Integration limits and remaining work

Direct in-game effects remain unavailable and are not represented by NOVEX preview toggles. These entries require an authorized Minecraft/Bedrock or server integration before they can be claimed as gameplay features:

### Combat integration
- Pixel crosshair export format and exact Bedrock-compatible installation workflow remain unverified. Local crosshair preview is implemented.

### In-game visuals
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

### In-game HUD data
- FPS Counter.
- CPS Counter.
- Armor HUD.
- Potion HUD.
- Coordinates HUD.
- Keystrokes.
- Ping Display.
- Clock HUD.
- Event HUD, backed by a verified server/event data source.

### In-game movement and hand controls
- Auto Sprint.
- Toggle Sprint.
- ViewModel settings.
- Left Hand Settings.
- Right Hand Settings.

These require supported Minecraft/Bedrock integration to affect gameplay. Without it, provide configuration or educational UI only; do not claim they control the game.

### In-game inventory
- Hold Inventory.
- Inventory Helper.
- Quick Inventory.
- Fast Drop settings.

These require a supported integration to manipulate in-game inventory. A companion-only implementation must not claim to change Minecraft inventory behavior.

### Live server helpers
- Hive Helper.
- Lifeboat Helper.
- Funtime Helper.
- Auction Helper.
- Loot Helper.
- TNT Timer.
- Snowball Distance.

Use documented server APIs or user-entered data. Do not fabricate live server information. Auction Helper may use manual price entry and prepare a command for user confirmation.

### In-game particles
- Star Particles.
- Fog Particles.
- Particle Color.
- Particle Speed.
- Particle Density.
- Particle Direction.

These can be implemented as NOVEX app previews/settings unless a legitimate game API is available.

### Minecraft performance controls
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

### Additional settings
- Sound is limited to the optional Aim Trainer hit tone. Existing menu styling, preview colors, animation controls and local profiles are implemented as described above.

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
3. Implement remaining integration work in small, testable increments.
4. For every feature, distinguish NOVEX-local behavior from real Minecraft/server integration.
5. Do not add fake live data, fake status indicators, or controls that imply an integration that does not exist.
6. Update this document after each implementation and validation pass.
7. Keep the app a legitimate companion app; do not add process injection, hidden memory access, anti-cheat evasion, or unauthorized automation.

## D. Current build status
- Source version: 0.9.0.
- Android Gradle Plugin 8.7.3, Gradle 8.9, JDK 17, compile/target SDK 35, min SDK 26.
- GitHub Actions run `50933837763` succeeded: `:app:assembleDebug`, APK existence check and artifact upload all passed.
- The uploaded `NOVEX-CLIENT-debug` artifact was downloaded and its APK ZIP structure verified.
- No emulator or physical Android/Minecraft device was available; interactive UI, permission flows, audio, thermal reporting and Minecraft handoff remain device-unverified.

## E. Feature and permission validation matrix

| Feature group | Local behavior/build status | Android permission | Minecraft integration |
|---|---|---|---|
| Launcher and compatibility | Opens installed Minecraft; reads visible package/version; CI APK build passed | Package visibility query only | Does not embed or control gameplay |
| Floating N menu | Draggable overlay and local controls; compiled in CI | Display over other apps; foreground service notification while enabled | No game state or input access |
| Auction, hotkeys and markers | Manual values, calculations, saved lists and clipboard actions; compiled in CI | None | No data feed or command injection |
| Resource packs, files and skins | User-picked archive metadata, document handoff, file opening and PNG editor; compiled in CI | System document picker grants access to chosen files only | Pack application and skin installation are not verified or performed in-game |
| Aim trainer, crosshair and animations | Interactive local target round, score and editable previews; compiled in CI | None | Independent NOVEX practice only |
| Visual Lab and HUD | Saved options and sample previews; compiled in CI | None | No player/block detection or live Minecraft HUD data |
| Movement and inventory | Local reference preferences, slot labels and offhand guidance; compiled in CI | None | Native Minecraft controls remain necessary |
| Server tools and particles | User notes, clipboard, countdown, input-based estimate and local animation; compiled in CI | None | No server APIs or live telemetry |
| Performance and profiles | NOVEX frame estimate, Android power/thermal readings where exposed, JSON profiles; compiled in CI | System APIs and user-selected config files | No Minecraft FPS/ping or graphics control |

CI verifies compilation and APK packaging, not feature interaction on a device. All gameplay-dependent features are explicitly limited to NOVEX-local previews, user-provided data, or guidance until an authorized integration exists.
