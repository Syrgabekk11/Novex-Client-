# NOVEX CLIENT 0.9.0

Updated from the user's uploaded NexoraClient Android Studio project.

## Implemented in this build
- Brand/app ID changed to `NOVEX CLIENT` / `com.novex.client`.
- Original Minecraft Bedrock launcher screen with a prominent button that opens the installed Minecraft app and a custom lightning-shaped N launcher icon. The app name remains `NOVEX CLIENT`.
- Auction Assistant: accepts manually entered comparable auction prices, calculates their average and median, allows a -30% to +30% adjustment, and copies `/ah sell <recommended-price>` only when confirmation is enabled.
- Command Hotkeys: add, remove and persist named command shortcuts; tapping Copy puts the command on the clipboard.
- Map Markers: add/remove named X,Y,Z waypoints and persist them locally.
- Settings: Russian/Kyrgyz/English throughout the interface; preferences persist locally.
- Resource Pack Manager: import `.mcpack`, `.mcaddon`, or ZIP archives, read pack manifests and icons, manage a local enable queue and priority, and share an archive with Minecraft.
- Compatibility: detect the installed Minecraft package/version when visible to Android and explain Off-hand Parity and integration limits.
- Optional draggable floating N button with an expandable companion menu over Minecraft. The menu provides shortcuts to NOVEX screens, manual coordinates, and controls for button size, background blur (Android 12+), opacity, and accent color. It requires Android's display-over-other-apps permission.
- Auction calculator inside the floating menu: enter the item and comparison prices, adjust the recommended price, and copy `/ah sell <price>` to the clipboard. It does not send commands to Minecraft.
- Device file picker for user-selected documents and a 64×64 pixel skin editor with PNG import/export, available from the launcher before starting Minecraft.
- Shared angular N logo with a red-magenta-blue gradient in the launcher and floating N button.
- Standalone Aim Trainer with a timed round, target-hit scoring, accuracy, target size, and sensitivity settings.
- Crosshair editor and hit/swing animation previews with adjustable size, gap, thickness, color, and speed. These previews are rendered only by NOVEX.
- Optional short hit sound for successful Aim Trainer targets; it does not play in Minecraft.
- Visual Lab with adjustable color, scale, and opacity, and local preview toggles for ESP-style boxes, containers, tracers, particles, fog, brightness, hats, jump rings, and target lines.
- HUD layout editor with per-widget enablement and individual position, size, opacity, and color preferences. It intentionally shows labeled previews rather than fabricated Minecraft telemetry.
- Controls reference with an Offhand guide, local hand/view-model preferences, and a persisted nine-slot inventory label list; no Minecraft input or inventory is changed.
- Server tools with persistent user notes/commands, an adjustable local TNT countdown, and a snowball distance estimate from user-entered speed and time.
- Particle Studio with an animated local preview and adjustable color, density, speed, direction, and reduced-effects mode.
- Performance Center displaying NOVEX's own rendered-frame estimate, Android battery/thermal status where available, and real local reduced-motion/particle/background-monitor preferences.
- Settings profiles and validated JSON import/export for NOVEX preferences, plus a reset action that preserves resource packs, files, hotkeys, markers, and saved profiles.
- Theme settings persist a selected accent color for the NOVEX app.

## Important limitations
NOVEX is a launcher that opens the separately installed Minecraft Bedrock app; it is not embedded into the game. The floating menu requires Android's display-over-other-apps permission and does not read or control the Minecraft world. It can display coordinates entered by the user; it does not track the player or show terrain. Android provides no official Bedrock API for changing resource packs in an active world, detecting the current world, reading game telemetry, or injecting game input. Pack switches and priorities are NOVEX's saved queue only; Minecraft application is unverified and usually requires applying packs in Minecraft and reloading/rejoining. A server may enforce its own packs. No fake OFF-HAND or auto-mining control is shown: use Minecraft's own inventory/touch controls if the world supports Off-hand Parity. NOVEX cannot verify that experiment or swap items. The auction calculator only prepares a clipboard command. Visual and HUD options are NOVEX-local previews and preferences; ESP labels do not detect players, blocks, containers, or any world state. The Performance Center does not measure another process's FPS or ping, and Android temperature can be unavailable on some devices. The installed version can be displayed, but Bedrock 26.71 has not been device-tested.

Auction prices are entered manually and commands are copied, not sent to Minecraft. Map markers are stored locally but are not drawn in the world. The minimap, underground view, Event HUD, and Fast Drop remain preferences only. Movement and inventory presets do not affect Minecraft controls. Server notes, TNT timing, and distance calculations are local utilities and do not receive server telemetry.

No anti-cheat bypass, process injection, or hidden game-memory access is included.
## Build
Open in Android Studio using JDK 17, Android SDK Platform 35 and Gradle 8.9. Run `:app:assembleDebug`. The debug APK is unsigned for release distribution; create and protect your own signing key for a release build.

## Feature inventory for AI coding assistants
See [`FEATURE_SPEC.md`](FEATURE_SPEC.md) for the complete feature inventory, remaining backlog, integration limitations, and development instructions. Read that file before making changes. Planned features must not be described as already implemented.

## Cloud build with GitHub Actions (phone-friendly)
1. Open the repository's **Actions** tab.
2. Select **Build NOVEX CLIENT APK** and choose **Run workflow**.
3. When the run finishes successfully, open it and download `NOVEX-CLIENT-debug` from **Artifacts**.
4. Extract the artifact and install `app-debug.apk` on your Android device.

The workflow installs JDK 17, Android SDK Platform 35 and Build Tools 35.0.0, uses Gradle 8.9, builds the debug APK, and uploads it as an artifact.
