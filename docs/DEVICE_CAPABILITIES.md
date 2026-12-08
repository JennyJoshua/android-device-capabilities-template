# Android Device Capabilities

This template extends the Android WebView app template with narrowly scoped native Android capabilities. The demo page is `app/src/main/assets/www/device-capabilities.html`.

## Supported capabilities

| Capability | Web / Android entry point | Permission behaviour |
|---|---|---|
| Camera preview | `navigator.mediaDevices.getUserMedia({video:true})` | Android CAMERA requested when needed |
| Microphone/audio recording | `getUserMedia({audio:true})` and MediaRecorder | Android RECORD_AUDIO requested at runtime when needed; MODIFY_AUDIO_SETTINGS declared for WebView audio routing (normal permission, no runtime prompt) |
| GPS | `navigator.geolocation` | Android coarse/fine location requested when needed |
| Camera/gallery/files | HTML `input type=file` | Android system document/camera chooser; no broad storage permission |
| Phone, SMS, email, maps | `tel:`, `sms:`, `mailto:`, `geo:` links | Opens the matching Android system app |
| Share sheet | `konam://share?text=...` | Android Sharesheet |
| Contact selection | `konam://contacts` | Android system contact picker; no broad READ_CONTACTS permission |
| Notifications | `konam://notify?title=...&text=...` | Android notification channel; POST_NOTIFICATIONS requested on Android 13+ |
| Download notification | HTTPS downloads | Android Download Manager notification |

## Security model

- Camera, microphone and geolocation requests are granted only when the requesting origin is allowed by the app's existing `UrlPolicy`.
- Android runtime permissions are requested only after the web page asks for the relevant feature. Denial remains a normal supported outcome. `MODIFY_AUDIO_SETTINGS` is a normal Android permission included for WebView microphone/audio routing; it is not a separate runtime consent prompt.
- External origins do not receive camera, microphone or location permissions from this app. Permission requests are checked using the requesting frame's origin, not just the top-level page.
- Subframe navigation is allowed for embedded content, but this does not bypass the origin check applied to camera, microphone and geolocation requests. `about:blank` is allowed for navigation only; it is not a trusted origin for native permissions or native actions.
- Do not add an unrestricted `addJavascriptInterface`. The two native actions use explicit custom-scheme navigation and are handled in native code.
- Keep remote app origins on HTTPS. In HYBRID mode, add only required trusted hosts to `ALLOWED_HOSTS`.
- Contact details are not read in bulk. The user selects a contact in Android's picker and only the selected display name is returned to the page.
- The demo includes test links and a sample phone number. Replace them before publishing a real app.

## Using the native actions

Share plain text:

```javascript
const url = 'konam://share?text=' + encodeURIComponent('Hello from my app');
window.location.href = url;
```

Open Android's contact picker:

```javascript
window.location.href = 'konam://contacts';
window.addEventListener('konam:contact', event => {
  console.log(event.detail.name);
});
```

## Testing

1. Set `LOAD_MODE=BUNDLED` in `app-config.properties` (or use HYBRID with the correct allowlist).
2. Build and install the debug APK using the Android CI workflow.
3. Open **Android device capabilities demo** from the bundled home page.
4. Test each feature separately. Accept and deny runtime permission prompts to verify both paths.
5. For REMOTE mode, use a trusted HTTPS origin configured by `START_URL` / `ALLOWED_HOSTS`. Do not test permissions from an external browser tab.

## Notes

- Actual camera hardware and microphone availability depend on the Android device and its installed system apps.
- Camera capture through file input depends on the device's document/camera chooser implementation.
- Local notifications are user-triggered through `konam://notify`; Android 13+ requires notification permission. Download notifications are provided by Android Download Manager. This template does not run a background notification service.
- Web push notifications are not implemented.
