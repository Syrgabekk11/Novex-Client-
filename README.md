# NOVEX CLIENT 0.2.0

Updated from the user's uploaded NexoraClient Android Studio project.

## Implemented in this build
- Brand/app ID changed to `NOVEX CLIENT` / `com.novex.client`.
- Auction Assistant: accepts manually entered comparable auction prices, calculates their median, allows a -30% to +30% adjustment, and copies `/ah sell <recommended-price>`.
- Command Hotkeys: add, remove and persist named command shortcuts; tapping Copy puts the command on the clipboard.
- Map Markers: add/remove named X,Y,Z waypoints and persist them locally.
- Settings: language selector (Russian/Kyrgyz/English), Fast Drop preference and delay, Performance mode, Event HUD and minimap toggles.
- Resource-pack file picker retained.

## Important limitations
This is a companion app. It cannot intercept `/ah sell auto` typed inside Minecraft, inspect the held item, query Funtime/Holy World auction listings, or send commands into Minecraft. The Auction Assistant currently calculates a median only from prices the user enters and copies a normal numeric sell command. Command Hotkeys copy commands rather than executing them in-game. Map markers are stored as coordinates but are not drawn in the 3D world. The minimap, underground scanner, Event HUD, and Fast Drop settings are preference/UI controls only until a supported Bedrock/server integration exists.

No anti-cheat bypass, process injection, or hidden game-memory access is included. The project has not been compiled or device-tested in this environment.
## Build
Open in Android Studio using JDK 17, Android SDK Platform 35 and Gradle 8.9. Run `:app:assembleDebug`.

## Feature inventory for AI coding assistants
See [`FEATURE_SPEC.md`](FEATURE_SPEC.md) for the complete feature inventory: what is implemented in 0.2.0, what remains planned, integration limitations, and development instructions. Read that file before making changes. Planned features must not be described as already implemented.

## Cloud build with GitHub Actions (phone-friendly)
1. Create a GitHub repository and upload the contents of this folder (the files inside `novex_update`, not the parent folder).
2. Open the repository's **Actions** tab.
3. Select **Build NOVEX CLIENT APK** and tap **Run workflow** (or push to `main`).
4. When the run finishes successfully, open the run, scroll to **Artifacts**, and download `NOVEX-CLIENT-debug`.
5. Extract the downloaded artifact; install `app-debug.apk` on your Android device.

The workflow installs JDK 17, Android SDK Platform 35 and Build Tools 35.0.0, uses Gradle 8.9, builds the debug APK and uploads it as an artifact. The workflow is configured but has not been run until the project is pushed to a GitHub repository.
