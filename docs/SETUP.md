# Setup

## What you need

A GitHub account and an Android phone. Builds run on GitHub Actions; Android Studio is not required.

## 1. Create your own repository

After this repository is enabled as a GitHub template:

1. Open the template repository.
2. Choose **Use this template → Create a new repository**.
3. Select your personal account or organization, enter a new repository name, and create it.

This creates an independent repository. Future changes to this template do not automatically overwrite your app repository.

If you are copying the project manually instead, preserve the complete folder structure, including the hidden `.github/` directory and `gradle/wrapper/gradle-wrapper.jar`. Phone uploads can omit hidden folders, so run the validation workflow after copying.

## 2. Configure your app

Edit `app-config.properties` in your new repository. Set at least:

- `APP_NAME` — the label shown under the Android app icon.
- `APPLICATION_ID` — a unique lowercase package name, such as `org.example.myapp`.
- `THEME_COLOR`, `SPLASH_COLOR`, and `ICON_BACKGROUND_COLOR` — your brand colours (`#RRGGBB`). Leave the optional splash/icon colours blank to inherit `THEME_COLOR`.
- `BUNDLED_ENTRY` — the first page opened in BUNDLED/HYBRID mode.

To use your own launcher/splash artwork, replace `app/src/main/res/drawable/ic_launcher_foreground.xml` with your vector or a transparent `ic_launcher_foreground.png` (108×108 dp; keep the artwork inside the central 66×66 safe zone).
- `LOAD_MODE` — `REMOTE`, `BUNDLED`, or `HYBRID`.
- `START_URL` — your HTTPS website when using REMOTE mode.
- `ALLOWED_HOSTS` — only the additional HTTPS hosts your app genuinely needs.

For BUNDLED/HYBRID mode, put your website files under `app/src/main/assets/www/` and set `BUNDLED_ENTRY`. See [WEBVIEW_CONFIGURATION.md](WEBVIEW_CONFIGURATION.md).

## 3. Build the APK

Every push to `main` starts **Android CI** automatically. To build with temporary settings:

1. Open the repository's **Actions** tab.
2. Select **Android CI → Run workflow**.
3. Enter any optional app name, application ID, load mode, start URL, or allowed hosts. Empty fields use `app-config.properties`.
4. Run the workflow. Optional inputs include app name, application ID, mode, URL, allowed hosts, bundled entry page and brand colours. Empty values use `app-config.properties`.

The workflow validates project files, runs unit tests, and builds a debug APK.

## 4. Download and install

1. Open the completed workflow run with a green check.
2. Scroll to **Artifacts** and download `debug-apk`. You must be signed in to GitHub.
3. Extract the ZIP using your phone's Files app.
4. Open `app-debug.apk`. If Android asks, allow your browser or Files app to install unknown apps.

If a job fails, open it and inspect the failing step. See [TROUBLESHOOTING.md](TROUBLESHOOTING.md).

## Optional: release signing

Release signing is intentionally not configured in the public template. If you later need a signed release, store the keystore securely as a GitHub Actions secret and never commit it to the repository. Configure release signing as a separate, reviewed step.
