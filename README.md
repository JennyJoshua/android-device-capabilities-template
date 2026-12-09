# Android Device Capabilities Template

Turn a website into an installable Android app (APK) using GitHub and GitHub Actions, with optional native Android device capabilities. No Android Studio needed.

This repository extends [android-webview-app-template](https://github.com/JennyJoshua/android-webview-app-template).

## Three app modes

| Mode | What it does | Configuration |
|---|---|---|
| REMOTE | Loads a live HTTPS website | `LOAD_MODE=REMOTE`, `START_URL=https://...` |
| BUNDLED | Website files live inside the APK and can work offline | `LOAD_MODE=BUNDLED`, files in `app/src/main/assets/www/` |
| HYBRID | Bundled frontend calls an online backend/API | `LOAD_MODE=HYBRID`, backend hosts in `ALLOWED_HOSTS` |

Bundling a frontend does not bundle its backend. HYBRID apps need internet.

## Native Android capabilities

- Camera preview and microphone/audio recording through WebView media APIs (including Android audio-routing permission).
- GPS through browser geolocation.
- Camera/gallery and document selection through HTML file inputs.
- Telephone, SMS, email and maps links through Android system apps.
- Android Sharesheet, contact picker and local notifications.
- HTTPS downloads through Android Download Manager, including its completion notification.

Native camera, microphone and location runtime permissions are requested only when a trusted in-app page requests the capability. The requesting origin is checked against the app's HTTPS allow-list; external/untrusted origins are denied. Android's `MODIFY_AUDIO_SETTINGS` permission supports WebView microphone routing and does not trigger a runtime prompt. Contact selection uses Android's system picker instead of broad contacts access. No unrestricted JavaScript bridge is exposed.

Open `device-capabilities.html` in BUNDLED/HYBRID mode to test the features. See [docs/DEVICE_CAPABILITIES.md](docs/DEVICE_CAPABILITIES.md).

## Quick start

1. Edit `app-config.properties` (app name, application ID, mode, URL and brand colours). Replace the launcher foreground artwork if required.
2. Commit to GitHub. The **Android CI** workflow runs.
3. Open the run on the **Actions** tab and download the **debug-apk** artifact.
4. Unzip it and install `app-debug.apk` on your Android phone (allow installation from that source).

Or use **Actions → Android CI → Run workflow** to enter optional app identity, start-page and brand-colour settings without editing the properties file.

Full instructions: [docs/SETUP.md](docs/SETUP.md).

## Documentation

- [docs/SETUP.md](docs/SETUP.md) — build, download and install
- [docs/DEVICE_CAPABILITIES.md](docs/DEVICE_CAPABILITIES.md) — native features, permissions, security and testing
- [docs/WEBVIEW_CONFIGURATION.md](docs/WEBVIEW_CONFIGURATION.md) — configuration and WebView security
- [docs/WEBSITE_IMPORT_GUIDE.md](docs/WEBSITE_IMPORT_GUIDE.md) — packaging a website or public GitHub project
- [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md)
- [PROJECT_REQUIREMENTS.md](PROJECT_REQUIREMENTS.md), [DECISIONS.md](DECISIONS.md), [CHANGELOG.md](CHANGELOG.md), [REVIEW.md](REVIEW.md)

## Important configuration notes

- Use HTTPS for remote websites.
- In HYBRID mode, list only required trusted HTTPS hosts in `ALLOWED_HOSTS`.
- Change `APPLICATION_ID` before building a distinct app.
- Replace the sample links and phone number in the demo before publishing.
- Keep signing keys and secrets out of the repository.

## Limitations

- Debug APK only; release signing is not configured.
- Minimum Android version is 8.0 (API 26); target SDK is 34.
- Camera, microphone, location and notifications depend on device support and user permission.
- Local notifications are user-triggered via the native action; web push notifications and background notification services are not included.
- Some websites block embedded WebViews or require popup/payment flows that WebView does not support.
- Review third-party website and asset licences before packaging them.
