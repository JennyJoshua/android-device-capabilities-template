# WebView configuration

All settings are in `app-config.properties`. Any key can be overridden with `-PKEY=value`
(Gradle) or the environment variable `WEBVIEW_KEY` (this is what the workflow form uses).
Wrong values stop the build with a message starting `app-config.properties:`.

| Key | Values | Notes |
|-----|--------|-------|
| `APP_NAME` | 1–50 chars | Not allowed: `< > & " ' @ ? %` and backslash |
| `APPLICATION_ID` | e.g. `com.school.myapp` | Lowercase, dotted, at least two parts. Changing it installs as a different app |
| `VERSION_CODE` / `VERSION_NAME` | integer / text | Increase VERSION_CODE for each update |
| `LOAD_MODE` | `REMOTE`, `BUNDLED`, `HYBRID` | See below |
| `START_URL` | `https://...` | REMOTE only. `http://` is rejected |
| `BUNDLED_ENTRY` | `index.html` | BUNDLED/HYBRID first page, relative to `assets/www/` |
| `ALLOWED_HOSTS` | comma list | `example.com` exact; `*.example.com` subdomains only |
| `EXTERNAL_LINKS` | `BROWSER`, `BLOCK` | What happens to links outside the allow-list |
| `THEME_COLOR` | `#RRGGBB` | Status bar and WebView progress bar |
| `SPLASH_COLOR` | `#RRGGBB` or blank | Splash background; blank inherits `THEME_COLOR` |
| `ICON_BACKGROUND_COLOR` | `#RRGGBB` or blank | Adaptive launcher icon background; blank inherits `THEME_COLOR` |
| `JAVASCRIPT_ENABLED` | true/false | Most sites need true |
| `DOM_STORAGE_ENABLED` | true/false | localStorage; most modern sites need true |
| `COOKIES_ENABLED` / `THIRD_PARTY_COOKIES` | true/false | Third-party off by default |
| `FILE_UPLOADS_ENABLED` / `FILE_DOWNLOADS_ENABLED` | true/false | |

## Modes

**REMOTE** – loads `START_URL`. In-app hosts = `ALLOWED_HOSTS`, or the host of `START_URL` if empty.
Needs internet. For logins that redirect to another host (for example an identity provider),
add that host to `ALLOWED_HOSTS` or login will open in the browser and not return to the app.
Remember to list the site's own host too when you set the list.

**BUNDLED** – serves `app/src/main/assets/www/` through WebViewAssetLoader at
`https://appassets.androidplatform.net/assets/www/`. No file:// access is used. `ALLOWED_HOSTS`
is ignored; every other link goes to `EXTERNAL_LINKS`. Works offline if the site needs no server.
Use relative links (`about.html`), not absolute paths like `/about.html` unless you include the `/assets/www/` prefix.

**HYBRID** – same as BUNDLED, plus `ALLOWED_HOSTS` may open in the app. The page's own
`fetch`/XHR calls are not filtered by this app. Your backend must:
- serve over HTTPS,
- allow CORS from origin `https://appassets.androidplatform.net`,
- set cookies with `SameSite=None; Secure` if the app relies on third-party cookies
  (and then set `THIRD_PARTY_COOKIES=true`).
The app needs internet for backend features. Bundling the frontend does not bundle the backend.

## Navigation rules (UrlPolicy)

- https + allowed host → opens in the app. https + other host → browser or blocked.
- http → never in the app (browser or blocked). mailto/tel/sms/geo → external app or blocked.
- javascript:, file:, content:, data:, blob:, intent: → always blocked.
- URLs with `user@` credentials, `%` in the host, control characters, or a malformed host → blocked.
- Applies to top-level page navigations, including redirects.

## Branding and app identity

Set `APP_NAME` and `APPLICATION_ID` in `app-config.properties`. The application ID is the installed Android package identity; choose a unique value before distributing a separate app. The internal Java/Gradle namespace remains stable so changing the application ID does not require moving source files.

The adaptive launcher icon uses `ICON_BACKGROUND_COLOR` plus the foreground artwork at `app/src/main/res/drawable/ic_launcher_foreground.xml`. Replace that vector with your own vector artwork, or replace it with a transparent PNG named `ic_launcher_foreground.png` in the same folder (108×108 dp canvas; keep important artwork inside the central 66×66 safe zone). The foreground artwork is also used as the splash-screen icon.

## Splash screen

Android's SplashScreen API uses `SPLASH_COLOR` as its background and the launcher foreground artwork as its icon. `SPLASH_COLOR` and `ICON_BACKGROUND_COLOR` are optional; leave either blank to inherit `THEME_COLOR`. `THEME_COLOR` continues to control the status bar and WebView progress bar.

## Security defaults

HTTPS only; certificate errors are never bypassed (the error screen is shown); cleartext disabled in
manifest and network security config; `allowBackup=false`; file/content access disabled; mixed content
blocked; Safe Browsing on; no JavaScript-to-native bridge. Camera, microphone and geolocation requests
are granted only to requesting origins accepted by `UrlPolicy`, and only after the relevant Android
runtime permission is granted. Unknown WebView permission resources and untrusted origins are denied.
Subframe navigation is permitted for embedded content, but a subframe cannot bypass the requesting-origin
check for native media or geolocation permissions. `about:blank` may be used for navigation but is never
accepted as a trusted origin for native permissions or native actions. Android `MODIFY_AUDIO_SETTINGS` is declared to
support WebView microphone routing; it is a normal permission and does not require a runtime prompt.
Never commit passwords, API keys, keystores or `.env` files — the validate script fails if it finds
common ones.

## Offline

BUNDLED mode works offline by nature. REMOTE mode has no offline cache; a site's own service
worker may provide one if the site supports it.
