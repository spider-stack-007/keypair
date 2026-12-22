# KeyPair

**Make the OPPO Snap Key yours.** An independent Android utility by Spiderstack.

[Website](https://spider-stack-beige.vercel.app/) · [KeyPair](https://spider-stack-beige.vercel.app/keypair) · [Privacy policy](https://spider-stack-beige.vercel.app/keypair/privacy-policy) · [Terms and conditions](https://spider-stack-beige.vercel.app/keypair/terms-and-conditions) · [Downloads](../../releases/latest)

## Features

- Single press, double press and long press with independent assignments.
- Launch an installed app, toggle the torch or open a QR scanner.
- Searchable app picker with cached icons.
- Customizable hold duration and double-press interval.
- Light, dark and system themes.
- Live helper connection check.
- No account, advertising, analytics or internet permission.

## Compatibility

Tested on OPPO Find X9 (CPH2797). Other OPPO and Android models are unverified.
Version 1.8 is a debug-signed test release. KeyPair needs an unlocked phone and a USB-started helper. Restart the helper after every phone reboot. Root and Accessibility permissions are unnecessary.

## Installation

### 1. Prepare the phone

1. Open Android Settings → Snap Key and choose **Nothing** to prevent the original action from running alongside KeyPair.
2. Enable Developer options (Settings → About device → Version, then tap the build/version number seven times).
3. Enable USB debugging in Developer options.
4. Connect one unlocked phone using a USB data cable. Approve debugging only for a trusted computer.

### 2. Download the matching package

Download your platform's ZIP from [GitHub Releases](../../releases/latest) or the [KeyPair downloads page](https://spider-stack-beige.vercel.app/keypair#downloads). Extract the entire archive.

| Computer | Package | Start | Stop |
|---|---|---|---|
| Windows | KeyPair-Windows.zip | Start KeyPair.cmd | Stop KeyPair.cmd |
| macOS | KeyPair-Mac.zip | Start KeyPair.command | Stop KeyPair.command |
| Linux | KeyPair-Linux.zip | sh start-keypair.sh | sh stop-keypair.sh |

The packages include the APK and Android helper. Install the official [Android SDK Platform Tools](https://developer.android.com/tools/releases/platform-tools) for your operating system if ADB is missing. Place the extracted platform-tools folder beside the scripts. Existing Android Studio SDK installations and ADB on PATH are also supported.

On Windows, double-click the Start CMD file. On macOS, double-click the Start command file or execute the following from Terminal in the extracted directory.

```sh
sh "Start KeyPair.command"
```

On Linux, open a terminal in the extracted directory and run:

```sh
sh start-keypair.sh
```

The scripts install or update KeyPair, start the helper and verify that it is running. Approve any installation prompt on the phone.

### 3. Configure your gestures

1. Open KeyPair and choose an action for each gesture.
2. For the torch, approve Android's camera permission when prompted. KeyPair uses this permission to switch the flash.
3. Open Settings → Service status. Tap the row to refresh. **Listening** means the helper responded.
4. Test the physical key while the phone is unlocked. Disconnect the USB cable after successful setup.

## Daily use

The helper runs on the phone after disconnection. If you reboot your phone or the helper stops, reconnect and run your platform's Start script again. Your assignments are retained.

Double press uses a 220 ms default recognition window. You can adjust it in Settings. Clear double press to remove the single-tap wait. Long press fires once the configured hold duration is reached.

Run the matching Stop script to stop monitoring. The in-app Enable Snap Key switch pauses launching actions. Disable USB debugging and revoke authorizations when debugging is no longer needed.

## Troubleshooting

| Symptom | What to check |
|---|---|
| ADB cannot find the phone | Use a data cable, unlock the phone, check USB debugging and accept the authorization prompt. |
| No reply in Service status | Run the Start script again and refresh the status. |
| Original ColorOS action also runs | Select Nothing in the native Snap Key settings. |
| Single press feels delayed | Reduce the double-press interval or clear its assignment. |
| Torch unavailable | Grant camera permission and close other camera apps. |
| QR scanner unavailable | A compatible external QR scanner must be installed. |
| Mac script will not open | Use the Terminal command above. |
| Linux USB permission error | Follow the USB device instructions for your distribution. Ubuntu users can check plugdev membership and udev rules. See [Android device setup](https://developer.android.com/studio/run/device). |
| Installation fails | Check the phone for the install prompt. An existing installation signed with a different key cannot be updated in place. |

Mac and Linux setup scripts passed simulated ADB tests. Native macOS and Linux device testing is still pending.

## Privacy

KeyPair keeps shortcut settings, timing preferences and the latest gesture locally. The helper reads the dedicated Snap Key input device and exchanges timing/status information with the app. The app has no Internet permission and does not capture photos, video or QR contents. External apps and QR scanners apply their own policies.

Read the [privacy policy](https://spider-stack-beige.vercel.app/keypair/privacy-policy) and [terms and conditions](https://spider-stack-beige.vercel.app/keypair/terms-and-conditions).

## Source and development

KeyPair is written in Kotlin. The USB helper is in snap.sh. The [KeyPair-Source](KeyPair-Source/) directory contains the Android manifest, Kotlin files, resources, Gradle configuration, and the Windows build script. GitHub automatically includes this directory in its source archives for commits and release tags containing the source. Extract the entire archive and open `KeyPair-Source` in Android Studio to edit or build the app. The project uses Android SDK Platform 36 and Android Gradle Plugin 9.0.1.

For the standalone Windows build, install Android Studio, Android SDK Platform 36 and Build Tools 36.0.0, then run from the repository root:

```powershell
.\KeyPair-Source\build.ps1
```

The script builds and verifies a debug-signed APK at `KeyPair-Source/build/manual/KeyPair.apk`. Generated files and the local signing key are excluded from Git.

The source is available for inspection. Redistribution and modification rights depend on the license selected by the project maintainer.

## Feedback

Open an issue with the phone model, ColorOS version, app version, gesture and reproduction steps. Avoid including private device logs or USB authorization information.

KeyPair is an independent Spiderstack project and is unaffiliated with OPPO or Google.
