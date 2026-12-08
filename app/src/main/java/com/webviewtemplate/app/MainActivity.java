package com.webviewtemplate.app;

import android.annotation.SuppressLint;
import android.app.DownloadManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.Manifest;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.ContactsContract;
import android.webkit.PermissionRequest;
import android.webkit.GeolocationPermissions;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.List;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.SslErrorHandler;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.appcompat.app.AppCompatActivity;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.splashscreen.SplashScreen;
import androidx.core.content.ContextCompat;
import androidx.core.app.NotificationCompat;
import androidx.webkit.WebViewAssetLoader;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private ProgressBar progressBar;
    private View errorView;
    private TextView errorText;

    private UrlPolicy policy;
    private WebViewAssetLoader assetLoader;
    private ActivityResultLauncher<Intent> fileChooserLauncher;
    private ValueCallback<Uri[]> fileCallback;
    private String failedUrl;
    private ActivityResultLauncher<String[]> permissionLauncher;
    private ActivityResultLauncher<Intent> contactsLauncher;
    private PermissionRequest pendingWebPermission;
    private String[] pendingWebResources;
    private GeolocationPermissions.Callback pendingGeoCallback;
    private String pendingGeoOrigin;
    private String pendingNotificationTitle;
    private String pendingNotificationText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SplashScreen.installSplashScreen(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        webView = findViewById(R.id.webview);
        progressBar = findViewById(R.id.progress);
        errorView = findViewById(R.id.error_view);
        errorText = findViewById(R.id.error_text);
        Button retry = findViewById(R.id.retry_button);

        policy = AppConfig.newPolicy();
        if (AppConfig.usesBundledAssets()) {
            assetLoader = new WebViewAssetLoader.Builder()
                    .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this))
                    .build();
        }

        permissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                    if (pendingWebPermission != null) {
                        List<String> granted = new ArrayList<>();
                        for (String resource : pendingWebResources) {
                            String permission = androidPermissionForResource(resource);
                            if (permission == null || Boolean.TRUE.equals(result.get(permission))
                                    || ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
                                granted.add(resource);
                            }
                        }
                        PermissionRequest request = pendingWebPermission;
                        pendingWebPermission = null;
                        pendingWebResources = null;
                        if (granted.size() == 0) request.deny();
                        else request.grant(granted.toArray(new String[0]));
                    } else if (pendingGeoCallback != null) {
                        boolean granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
                        GeolocationPermissions.Callback callback = pendingGeoCallback;
                        String origin = pendingGeoOrigin;
                        pendingGeoCallback = null;
                        pendingGeoOrigin = null;
                        callback.invoke(origin, granted, false);
                    } else if (pendingNotificationTitle != null) {
                        String title = pendingNotificationTitle;
                        String message = pendingNotificationText;
                        pendingNotificationTitle = null;
                        pendingNotificationText = null;
                        if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                            postLocalNotification(title, message);
                        }
                    }
                });

        contactsLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == RESULT_OK && result.getData() != null && result.getData().getData() != null) {
                        String name = "";
                        try (Cursor cursor = getContentResolver().query(result.getData().getData(),
                                new String[]{ContactsContract.Contacts.DISPLAY_NAME}, null, null, null)) {
                            if (cursor != null && cursor.moveToFirst()) name = cursor.getString(0);
                        } catch (Exception ignored) { }
                        webView.evaluateJavascript("window.dispatchEvent(new CustomEvent('konam:contact', {detail: {name: "
                                + JSONObject.quote(name) + "}}));", null);
                    }
                });

        fileChooserLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (fileCallback != null) {
                        fileCallback.onReceiveValue(WebChromeClient.FileChooserParams
                                .parseResult(result.getResultCode(), result.getData()));
                        fileCallback = null;
                    }
                });

        configureWebView();
        retry.setOnClickListener(v -> retry());

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (webView.canGoBack()) {
                    hideError();
                    webView.goBack();
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });

        if (savedInstanceState == null || webView.restoreState(savedInstanceState) == null) {
            webView.loadUrl(AppConfig.startUrl());
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    @SuppressWarnings("deprecation")
    private void configureWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(BuildConfig.JAVASCRIPT_ENABLED);
        s.setDomStorageEnabled(BuildConfig.DOM_STORAGE_ENABLED);

        // Security-conscious defaults (see docs/WEBVIEW_CONFIGURATION.md)
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setAllowFileAccessFromFileURLs(false);
        s.setAllowUniversalAccessFromFileURLs(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setSupportMultipleWindows(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        s.setMediaPlaybackRequiresUserGesture(true);
        s.setSafeBrowsingEnabled(true);
        // No addJavascriptInterface(): the page gets no bridge into native code.

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(BuildConfig.COOKIES_ENABLED);
        cookies.setAcceptThirdPartyCookies(webView, BuildConfig.THIRD_PARTY_COOKIES);

        webView.setWebViewClient(new AppWebViewClient());
        webView.setWebChromeClient(new AppChromeClient());
        webView.setDownloadListener((url, userAgent, contentDisposition, mimeType, length) ->
                startDownload(url, userAgent, contentDisposition, mimeType));
    }

    // ---------------------------------------------------------------- navigation

    /** @return true if the URL should load inside the WebView. */
    private boolean handleNavigation(String url) {
        if (url != null && url.startsWith("konam://")) {
            // Native actions are callable only from a page that is itself trusted by UrlPolicy.
            if (!isTrustedOrigin(webView.getUrl())) return false;
            if (handleKonamAction(url)) return false;
        }
        switch (policy.decide(url)) {
            case LOAD_IN_APP:
                return true;
            case OPEN_EXTERNAL:
                openExternal(url);
                return false;
            default:
                Toast.makeText(this, R.string.link_blocked, Toast.LENGTH_SHORT).show();
                return false;
        }
    }

    private boolean handleKonamAction(String url) {
        if (url == null || !url.startsWith("konam://")) return false;
        Uri uri = Uri.parse(url);
        String action = uri.getHost();
        try {
            if ("share".equals(action)) {
                String text = uri.getQueryParameter("text");
                String subject = uri.getQueryParameter("subject");
                Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text == null ? "" : text);
                if (subject != null) send.putExtra(Intent.EXTRA_SUBJECT, subject);
                startActivity(Intent.createChooser(send, getString(R.string.share_with)));
                return true;
            }
            if ("contacts".equals(action)) {
                contactsLauncher.launch(new Intent(Intent.ACTION_PICK, ContactsContract.Contacts.CONTENT_URI));
                return true;
            }
            if ("notify".equals(action)) {
                if (pendingWebPermission != null || pendingGeoCallback != null || pendingNotificationTitle != null) return true;
                pendingNotificationTitle = uri.getQueryParameter("title");
                pendingNotificationText = uri.getQueryParameter("text");
                if (pendingNotificationTitle == null || pendingNotificationTitle.trim().isEmpty()) pendingNotificationTitle = getString(R.string.app_name);
                if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    permissionLauncher.launch(new String[]{Manifest.permission.POST_NOTIFICATIONS});
                } else {
                    String title = pendingNotificationTitle;
                    String message = pendingNotificationText;
                    pendingNotificationTitle = null;
                    pendingNotificationText = null;
                    postLocalNotification(title, message);
                }
                return true;
            }
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.no_app_for_link, Toast.LENGTH_SHORT).show();
            return true;
        }
        return false;
    }

    private void postLocalNotification(String title, String message) {
        NotificationManager manager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        String channelId = "webview-template-events";
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(channelId, getString(R.string.notification_channel_name), NotificationManager.IMPORTANCE_DEFAULT);
            manager.createNotificationChannel(channel);
        }
        NotificationCompat.Builder notification = new NotificationCompat.Builder(this, channelId)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(message == null ? "" : message)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(message == null ? "" : message))
                .setAutoCancel(true);
        manager.notify((int) (System.currentTimeMillis() & 0x7fffffff), notification.build());
    }

    private boolean isTrustedOrigin(String origin) {
        return origin != null && policy.decide(origin) == UrlPolicy.Decision.LOAD_IN_APP;
    }

    private String androidPermissionForResource(String resource) {
        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(resource)) return Manifest.permission.CAMERA;
        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(resource)) return Manifest.permission.RECORD_AUDIO;
        return null;
    }

    private void openExternal(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException | SecurityException e) {
            Toast.makeText(this, R.string.no_app_for_link, Toast.LENGTH_SHORT).show();
        }
    }

    private final class AppWebViewClient extends WebViewClient {

        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (!request.isForMainFrame()) {
                return false; // sub-frames (e.g. embedded login widgets) are not restricted
            }
            return !handleNavigation(request.getUrl().toString());
        }

        @Override
        public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            return assetLoader != null ? assetLoader.shouldInterceptRequest(request.getUrl()) : null;
        }

        @Override
        public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
            hideError();
            progressBar.setVisibility(View.VISIBLE);
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            progressBar.setVisibility(View.GONE);
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request.isForMainFrame()) {
                failedUrl = request.getUrl().toString();
                showError(getString(R.string.error_message));
            }
        }

        @Override
        public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
            handler.cancel(); // never proceed past certificate errors
            failedUrl = error.getUrl();
            showError(getString(R.string.ssl_error_message));
        }

        @Override
        public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            // The WebView renderer crashed or was killed: rebuild the activity instead of crashing.
            recreate();
            return true;
        }
    }

    private final class AppChromeClient extends WebChromeClient {

        @Override
        public void onProgressChanged(WebView view, int newProgress) {
            progressBar.setProgress(newProgress);
            if (newProgress >= 100) {
                progressBar.setVisibility(View.GONE);
            }
        }

        @Override
        public void onPermissionRequest(PermissionRequest request) {
            runOnUiThread(() -> {
                if (!isTrustedOrigin(request.getOrigin().toString()) || pendingWebPermission != null || pendingGeoCallback != null) {
                    request.deny();
                    return;
                }
                List<String> allowedResources = new ArrayList<>();
                List<String> missingPermissions = new ArrayList<>();
                for (String resource : request.getResources()) {
                    String permission = androidPermissionForResource(resource);
                    if (permission == null) continue;
                    allowedResources.add(resource);
                    if (ContextCompat.checkSelfPermission(MainActivity.this, permission) != PackageManager.PERMISSION_GRANTED
                            && !missingPermissions.contains(permission)) missingPermissions.add(permission);
                }
                if (allowedResources.isEmpty()) { request.deny(); return; }
                if (missingPermissions.isEmpty()) request.grant(allowedResources.toArray(new String[0]));
                else {
                    pendingWebPermission = request;
                    pendingWebResources = allowedResources.toArray(new String[0]);
                    permissionLauncher.launch(missingPermissions.toArray(new String[0]));
                }
            });
        }

        @Override
        public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
            if (!isTrustedOrigin(origin) || pendingWebPermission != null || pendingGeoCallback != null) {
                callback.invoke(origin, false, false);
                return;
            }
            boolean fine = ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
            boolean coarse = ContextCompat.checkSelfPermission(MainActivity.this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
            if (fine || coarse) {
                callback.invoke(origin, true, false);
            } else {
                pendingGeoCallback = callback;
                pendingGeoOrigin = origin;
                permissionLauncher.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
            }
        }

        @Override
        public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                         FileChooserParams params) {
            if (fileCallback != null) {
                fileCallback.onReceiveValue(null);
                fileCallback = null;
            }
            if (!BuildConfig.FILE_UPLOADS_ENABLED) {
                callback.onReceiveValue(null);
                return true;
            }
            fileCallback = callback;
            try {
                fileChooserLauncher.launch(params.createIntent());
            } catch (ActivityNotFoundException e) {
                fileCallback = null;
                callback.onReceiveValue(null);
            }
            return true;
        }
        // Camera and microphone requests are handled above; geolocation is handled separately.
    }

    // ---------------------------------------------------------------- downloads

    private void startDownload(String url, String userAgent, String contentDisposition, String mimeType) {
        if (!BuildConfig.FILE_DOWNLOADS_ENABLED) {
            Toast.makeText(this, R.string.downloads_disabled, Toast.LENGTH_SHORT).show();
            return;
        }
        if (url == null || !url.startsWith("https://")) {
            Toast.makeText(this, R.string.download_unsupported, Toast.LENGTH_LONG).show();
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            // Writing to public Downloads would need a storage permission; let the browser do it.
            openExternal(url);
            return;
        }
        try {
            String fileName = URLUtil.guessFileName(url, contentDisposition, mimeType);
            DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
            request.setMimeType(mimeType);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) {
                request.addRequestHeader("Cookie", cookie);
            }
            request.addRequestHeader("User-Agent", userAgent);
            request.setTitle(fileName);
            request.setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName);
            ((DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE)).enqueue(request);
            Toast.makeText(this, R.string.download_started, Toast.LENGTH_SHORT).show();
        } catch (RuntimeException e) {
            Toast.makeText(this, R.string.download_unsupported, Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- error UI

    private void showError(String message) {
        errorText.setText(message);
        progressBar.setVisibility(View.GONE);
        webView.setVisibility(View.INVISIBLE);
        errorView.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        errorView.setVisibility(View.GONE);
        webView.setVisibility(View.VISIBLE);
    }

    private void retry() {
        hideError();
        webView.loadUrl(failedUrl != null ? failedUrl : AppConfig.startUrl());
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        webView.saveState(outState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        webView.onResume();
    }

    @Override
    protected void onPause() {
        webView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (fileCallback != null) {
            fileCallback.onReceiveValue(null);
            fileCallback = null;
        }
        webView.stopLoading();
        webView.setWebViewClient(new WebViewClient());
        webView.destroy();
        super.onDestroy();
    }
}
