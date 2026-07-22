# Voice Navigation for Meta Ray-Ban Display

An Android app based on Meta's DisplayAccess sample. It connects to display-capable Meta AI glasses and is being extended with voice place search, phone-based location and heading, navigation indicators, and a low-frequency static map.

## Prerequisites

- Android Studio Narwhal (2025.1.1) or newer
- JDK 17 or newer
- Android SDK 36 or newer
- Meta Wearables Device Access Toolkit
- Display-capable Meta AI glasses for end-to-end testing
- GitHub package token with `read:packages`
- OpenAI API key for development
- A Google Maps Platform key with Places API (New) and Maps Static API enabled

## Local configuration

Create `local.properties` in the project root. This file is ignored by Git.

```properties
sdk.dir=YOUR_ANDROID_SDK_PATH
github_token=YOUR_GITHUB_TOKEN
mwdat_application_id=0
mwdat_client_token=0
OPENAI_API_KEY=YOUR_OPENAI_API_KEY
google_maps_api_key=YOUR_GOOGLE_MAPS_API_KEY
```

Never place real credentials in README files, source code, logs, screenshots, commits, or bug reports. If a credential has appeared in any of those locations, revoke and replace it rather than merely deleting the text.

The app reports the names of missing OpenAI and Google settings without printing their values. DAT credentials continue to follow the Meta developer setup. See [Security policy](docs/SECURITY.md) before implementing or releasing network calls.

## Build

```bash
./gradlew assembleDebug
```

On Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
```

## Run the current DisplayAccess flow

1. Launch the app on an Android device.
2. Grant the requested permissions.
3. Complete Meta AI registration.
4. Select a connected, display-capable device.
5. Wait until the Display capability is ready before sending content.
6. Use the offered update action if firmware or the DAT app on the glasses must be updated.

## Architecture

- `app/src/main/java/.../MainActivity.kt`: entry point, runtime permissions, and local configuration warning
- `app/src/main/java/.../config/`: safe local configuration access
- `app/src/main/java/.../network/`: HTTP client policy without sensitive logging
- `app/src/main/java/.../wearables/`: registration and device observation
- `app/src/main/java/.../display/`: DAT session lifecycle and display content
- `app/src/main/java/.../ui/`: phone Compose UI
- `docs/PLAN.md`: full implementation plan
- `docs/tasks/`: implementation tasks
- `docs/checklist/`: task verification checklists

## Permissions

- `BLUETOOTH` and `BLUETOOTH_CONNECT`: communicate with paired wearable devices
- `INTERNET`: DAT and external API communication
- `RECORD_AUDIO`: speech recognition
- `ACCESS_COARSE_LOCATION` and `ACCESS_FINE_LOCATION`: destination distance and direction

Background location and microphone services are intentionally out of scope for the initial foreground-only implementation.

## Debug testing without glasses

Debug builds include MockDeviceKit. After the Android permissions are granted, the app automatically enables MockDeviceKit, pairs the display-capable `META_GLASSES` model, and simulates power-on, unfold, and donning. The paired mock device should appear in the Devices list and enable the Display session flow.

MockDeviceKit simulates the DAT device/session behavior; it does not create a physical glasses screen. Verify connection and `DisplayState.STARTED` in the phone UI, then use `Try it` to exercise `sendContent()` and inspect the resulting state/logs.

## Verification

```bash
./gradlew test
./gradlew lint
./gradlew assembleDebug
```

For DAT issues, see the [Meta Wearables developer documentation](https://wearables.developer.meta.com/docs/develop/dat/) and [developer discussions](https://github.com/facebook/meta-wearables-dat-android/discussions).

## License

This source code is licensed under the license found in the LICENSE file in the root directory of this source tree.
