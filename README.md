# NOVEX CLIENT 0.8.0

Updated from the user's uploaded NexoraClient Android Studio project.

## Implemented in this build
- Brand/app ID changed to `NOVEX CLIENT` / `com.novex.client`.
- Original Minecraft Bedrock launcher screen with a prominent button that opens the installed Minecraft app and a custom lightning-shaped N launcher icon. The app name remains `NOVEX CLIENT`.
- Auction Assistant: accepts manually entered comparable auction prices, calculates their median, allows a -30% to +30% adjustment, and copies `/ah sell <recommended-price>`.
- Command Hotkeys: add, remove and persist named command shortcuts; tapping Copy puts the command on the clipboard.
- Map Markers: add/remove named X,Y,Z waypoints and persist them locally.
- Settings: Russian/Kyrgyz/English throughout the interface; preferences persist locally.
- Resource Pack Manager: import `.mcpack`, `.mcaddon`, or ZIP archives, read pack manifests and icons, manage a local enable queue and priority, and share an archive with Minecraft.
- Compatibility: detect the installed Minecraft package/version when visible to Android and explain Off-hand Parity and integration limits.
- Optional draggable floating N button with an expandable companion menu over Minecraft. The menu provides shortcuts to NOVEX screens, manual coordinates, and controls for button size, background blur (Android 12+), opacity, and accent color. It requires Android's display-over-other-apps permission.
- Auction calculator inside the floating menu: enter the item and comparison prices, adjust the recommended price, and copy `/ah sell <price>` to the clipboard. It does not send commands to Minecraft.
- Device file picker for user-selected documents and a 64×64 pixel skin editor with PNG import/export, available from the launcher before starting Minecraft.
- Shared angular N logo with a red-magenta-blue gradient in the launcher and floating N button.

## Important limitations
NOVEX is a launcher that opens the separately installed Minecraft Bedrock app; it is not embedded into the game. The floating menu requires Android's display-over-other-apps permission and does not read or control the Minecraft world. It can display coordinates entered by the user; it does not track the player or show terrain. Android provides no official Bedrock API for changing resource packs in an active world, detecting the current world, or injecting game input. Pack switches and priorities are NOVEX's saved queue only; Minecraft application is unverified and usually requires applying packs in Minecraft and reloading/rejoining. A server may enforce its own packs. No fake OFF-HAND or auto-mining control is shown: use Minecraft's own inventory/touch controls if the world supports Off-hand Parity. NOVEX cannot verify that experiment or swap items. The auction calculator only prepares a clipboard command. The installed version can be displayed, but Bedrock 26.70 and earlier versions have not been device-tested.

Auction prices are entered manually and commands are copied, not sent to Minecraft. Map markers are stored locally but are not drawn in the world. The minimap, underground view, Event HUD, and Fast Drop are preference controls only.

No anti-cheat bypass, process injection, or hidden game-memory access is included.
## Build
Open in Android Studio using JDK 17, Android SDK Platform 35 and Gradle 8.9. Run `:app:assembleDebug`.

## Feature inventory for AI coding assistants
See [`FEATURE_SPEC.md`](FEATURE_SPEC.md) for the complete feature inventory, remaining backlog, integration limitations, and development instructions. Read that file before making changes. Planned features must not be described as already implemented.

## Cloud build with GitHub Actions (phone-friendly)
1. Open the repository's **Actions** tab.
2. Select **Build NOVEX CLIENT APK** and choose **Run workflow**.
3. When the run finishes successfully, open it and download `NOVEX-CLIENT-debug` from **Artifacts**.
4. Extract the artifact and install `app-debug.apk` on your Android device.

The workflow installs JDK 17, Android SDK Platform 35 and Build Tools 35.0.0, uses Gradle 8.9, builds the debug APK, and uploads it as an artifact.
