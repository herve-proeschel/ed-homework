package eu.proeschel.ed.homework.nativeapp;

import android.app.AlertDialog;
import android.app.Activity;
import android.app.DownloadManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.print.PrintManager;
import android.util.Base64;
import android.util.Log;
import android.view.View;
import android.view.WindowInsets;
import android.view.autofill.AutofillManager;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.Toast;
import android.provider.Settings;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final String APP_HOST = "appassets.androidplatform.net";
    private static final String APP_URL = "https://" + APP_HOST + "/index.html";
    private static final String API_ORIGIN = "https://api.ecoledirecte.com";
    private static final String UPDATE_HOST = "devoirs.ed.proeschel.eu";
    private static final String UPDATE_MANIFEST_URL = "https://" + UPDATE_HOST + "/update.json";
    private static final String APK_MIME = "application/vnd.android.package-archive";
    private static final int MAX_UPDATE_MANIFEST = 64 * 1024;
    private static final int MAX_RESPONSE = 20 * 1024 * 1024;
    private static final int SAVE_DOCUMENT = 1;
    private static final String TAG = "MainActivity";
    private static final Pattern ALLOWED_PATH = Pattern.compile(
        "^/v3/(login\\.awp|connexion/doubleauth\\.awp|telechargement\\.awp|"
        + "Eleves/\\d+/cahierdetexte(?:/\\d{4}-\\d{2}-\\d{2})?\\.awp|"
        + "E/\\d+/emploidutemps\\.awp|eleves/\\d+/(?:notes|messages)(?:/\\d+)?\\.awp)$",
        Pattern.CASE_INSENSITIVE);

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private WebView webView;
    private byte[] pendingDocument;
    private long updateDownloadId = -1;
    private boolean updateReceiverRegistered;
    private UpdateInfo pendingUpdate;
    private boolean updateDialogVisible;
    private final AtomicBoolean updateCheckInProgress = new AtomicBoolean();
    private int updateDownloadVersionCode = -1;
    private int pendingInstallVersionCode = -1;

    private static final class UpdateInfo {
        private final int versionCode;
        private final String versionName;
        private final Uri apkUri;

        private UpdateInfo(int versionCode, String versionName, Uri apkUri) {
            this.versionCode = versionCode;
            this.versionName = versionName;
            this.apkUri = apkUri;
        }
    }

    private final BroadcastReceiver updateDownloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            long downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
            if (downloadId == updateDownloadId) handleUpdateDownload(downloadId);
        }
    };

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        prepareSystemBars();
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(true);
        }
        webView = new WebView(this);
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            webView.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_YES);
        }
        FrameLayout root = new FrameLayout(this);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.statusBars()
                        | WindowInsets.Type.navigationBars()
                        | WindowInsets.Type.displayCutout());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            } else {
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        root.addView(webView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        showSystemBars();
        root.requestApplyInsets();
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(false);
        webView.addJavascriptInterface(new NativeBridge(), "AndroidNative");
        webView.setWebChromeClient(new WebChromeClient());
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if ("https".equals(url.getScheme()) && APP_HOST.equals(url.getHost())) return false;
                if (request.isForMainFrame() && ("https".equals(url.getScheme()) || "http".equals(url.getScheme()))) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, url));
                    } catch (ActivityNotFoundException error) {
                        Toast.makeText(MainActivity.this, "Aucun navigateur disponible.", Toast.LENGTH_LONG).show();
                    }
                }
                return true;
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                Uri url = request.getUrl();
                if (!"https".equals(url.getScheme()) || !APP_HOST.equals(url.getHost())) return null;
                String path = url.getPath();
                if (path == null || path.contains("..")) return emptyResponse(404, "Not Found");
                if ("/".equals(path)) path = "/index.html";
                try {
                    InputStream asset = getAssets().open(path.substring(1));
                    String extension = MimeTypeMap.getFileExtensionFromUrl(path);
                    String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
                    if ("js".equals(extension)) mime = "application/javascript";
                    if (mime == null) mime = "application/octet-stream";
                    Map<String, String> headers = new HashMap<>();
                    headers.put("Content-Security-Policy", "default-src 'self'; script-src 'self'; "
                        + "style-src 'self' 'unsafe-inline'; img-src 'self' data: blob: https:; "
                        + "connect-src 'none'; frame-src 'none'; object-src 'none'; base-uri 'none'");
                    headers.put("X-Content-Type-Options", "nosniff");
                    return new WebResourceResponse(mime, null, 200, "OK", headers, asset);
                } catch (IOException error) {
                    return emptyResponse(404, "Not Found");
                }
            }
        });
        webView.loadUrl(APP_URL);
        checkForUpdate(true);
    }

    private static WebResourceResponse emptyResponse(int status, String reason) {
        return new WebResourceResponse("text/plain", "UTF-8", status, reason,
            new HashMap<>(), new java.io.ByteArrayInputStream(new byte[0]));
    }

    private void checkForUpdate(boolean notifyUser) {
        if (!updateCheckInProgress.compareAndSet(false, true)) {
            if (notifyUser) {
                runOnUiThread(() -> showUpdateToast(
                    "La vérification des mises à jour est déjà en cours.", Toast.LENGTH_SHORT));
            }
            return;
        }
        executor.execute(() -> {
            try {
                PackageInfo installedPackage = getInstalledPackageInfo();
                UpdateInfo update = parseUpdateManifest(fetchUpdateManifest(), installedPackage);
                runOnUiThread(() -> {
                    updateCheckInProgress.set(false);
                    if (update != null) {
                        showUpdateDialog(update);
                    } else if (notifyUser) {
                        showUpdateToast(
                            "Application à jour (" + getDisplayVersion(installedPackage) + ").",
                            Toast.LENGTH_SHORT);
                    }
                });
            } catch (IOException | JSONException | java.net.URISyntaxException
                     | PackageManager.NameNotFoundException error) {
                updateCheckInProgress.set(false);
                Log.w(TAG, "Update check failed.", error);
                if (notifyUser) {
                    runOnUiThread(() -> showUpdateToast(
                        "Impossible de vérifier les mises à jour. Vérifiez la connexion.",
                        Toast.LENGTH_LONG));
                }
            }
        });
    }

    private JSONObject fetchUpdateManifest() throws IOException, JSONException {
        String url = UPDATE_MANIFEST_URL + "?t=" + System.currentTimeMillis();
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(10000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Cache-Control", "no-cache, no-store");
        try {
            int status = connection.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("Unexpected update manifest status: " + status);
            }
            try (InputStream input = connection.getInputStream()) {
                ByteArrayOutputStream bytes = new ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    if (bytes.size() + count > MAX_UPDATE_MANIFEST) {
                        throw new IOException("Update manifest is too large.");
                    }
                    bytes.write(buffer, 0, count);
                }
                return new JSONObject(new String(bytes.toByteArray(), StandardCharsets.UTF_8));
            }
        } finally {
            connection.disconnect();
        }
    }

    private UpdateInfo parseUpdateManifest(JSONObject manifest, PackageInfo installedPackage)
        throws JSONException, java.net.URISyntaxException {
        if (!getPackageName().equals(manifest.optString("packageName"))) {
            throw new JSONException("Update manifest package mismatch.");
        }
        int versionCode = manifest.getInt("versionCode");
        if (versionCode <= getPackageVersionCode(installedPackage)) return null;

        URI manifestUri = new URI(UPDATE_MANIFEST_URL);
        URI apkUri = manifestUri.resolve(new URI(manifest.getString("apkUrl")));
        if (!"https".equalsIgnoreCase(apkUri.getScheme())
            || !UPDATE_HOST.equalsIgnoreCase(apkUri.getHost())
            || apkUri.getRawUserInfo() != null
            || apkUri.getRawFragment() != null
            || !"/cahier-de-texte.apk".equals(apkUri.getPath())) {
            throw new java.net.URISyntaxException(apkUri.toString(), "Invalid update APK URL");
        }
        String versionName = manifest.optString("versionName", Integer.toString(versionCode));
        return new UpdateInfo(versionCode, versionName, Uri.parse(apkUri.toString()));
    }

    private PackageInfo getInstalledPackageInfo() throws PackageManager.NameNotFoundException {
        return getPackageManager().getPackageInfo(getPackageName(), 0);
    }

    private int getPackageVersionCode(PackageInfo packageInfo) {
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            return (int) packageInfo.getLongVersionCode();
        }
        return packageInfo.versionCode;
    }

    private int getInstalledVersionCode() throws PackageManager.NameNotFoundException {
        return getPackageVersionCode(getInstalledPackageInfo());
    }

    private String getDisplayVersion(PackageInfo packageInfo) {
        if (packageInfo.versionName != null && !packageInfo.versionName.isEmpty()) {
            return packageInfo.versionName;
        }
        return Integer.toString(getPackageVersionCode(packageInfo));
    }

    private void showUpdateToast(String message, int duration) {
        if (!isFinishing() && !isDestroyed()) {
            Toast.makeText(this, message, duration).show();
        }
    }

    private void showUpdateDialog(UpdateInfo update) {
        if (updateDialogVisible || updateDownloadId != -1 || isFinishing() || isDestroyed()) return;
        updateDialogVisible = true;
        new AlertDialog.Builder(this)
            .setTitle("Mise à jour disponible")
            .setMessage("La version " + update.versionName + " est disponible.")
            .setNegativeButton("Plus tard", null)
            .setPositiveButton("Mettre à jour", (dialog, which) -> startUpdate(update))
            .setOnDismissListener(dialog -> updateDialogVisible = false)
            .show();
    }

    private void startUpdate(UpdateInfo update) {
        if (!canInstallPackages()) {
            pendingUpdate = update;
            Toast.makeText(this, "Autorisez l'installation d'applications depuis cette source.", Toast.LENGTH_LONG)
                .show();
            try {
                Intent settings = new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName()));
                startActivity(settings);
            } catch (ActivityNotFoundException error) {
                pendingUpdate = null;
                Toast.makeText(this, "Impossible d'ouvrir les réglages d'installation.", Toast.LENGTH_LONG).show();
            }
            return;
        }
        enqueueUpdate(update);
    }

    private boolean canInstallPackages() {
        return android.os.Build.VERSION.SDK_INT < 26
            || getPackageManager().canRequestPackageInstalls();
    }

    private void enqueueUpdate(UpdateInfo update) {
        if (updateDownloadId != -1) return;
        DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        if (manager == null) {
            Toast.makeText(this, "Le téléchargement des mises à jour est indisponible.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            registerUpdateReceiver();
            DownloadManager.Request request = new DownloadManager.Request(update.apkUri)
                .setTitle("Mise à jour du Cahier de Texte")
                .setDescription("Téléchargement de la version " + update.versionName)
                .setMimeType(APK_MIME)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false);
            request.setDestinationInExternalFilesDir(
                this, Environment.DIRECTORY_DOWNLOADS, "cahier-de-texte-" + update.versionCode + ".apk");
            updateDownloadId = manager.enqueue(request);
            updateDownloadVersionCode = update.versionCode;
            pendingUpdate = null;
            showUpdateToast("Téléchargement de la mise à jour démarré.", Toast.LENGTH_SHORT);
        } catch (IllegalArgumentException | SecurityException | IllegalStateException error) {
            unregisterUpdateReceiver();
            updateDownloadVersionCode = -1;
            showUpdateToast("Impossible de télécharger la mise à jour.", Toast.LENGTH_LONG);
            Log.w(TAG, "Update download failed.", error);
        }
    }

    private void registerUpdateReceiver() {
        if (updateReceiverRegistered) return;
        IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            registerReceiver(updateDownloadReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(updateDownloadReceiver, filter);
        }
        updateReceiverRegistered = true;
    }

    private void unregisterUpdateReceiver() {
        if (!updateReceiverRegistered) return;
        unregisterReceiver(updateDownloadReceiver);
        updateReceiverRegistered = false;
    }

    private void handleUpdateDownload(long downloadId) {
        DownloadManager manager = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
        Uri apkUri = null;
        int status = DownloadManager.STATUS_FAILED;
        if (manager != null) {
            try (android.database.Cursor cursor = manager.query(
                new DownloadManager.Query().setFilterById(downloadId))) {
                if (cursor != null && cursor.moveToFirst()) {
                    status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                    if (status == DownloadManager.STATUS_SUCCESSFUL) {
                        apkUri = manager.getUriForDownloadedFile(downloadId);
                    }
                }
            }
        }
        updateDownloadId = -1;
        unregisterUpdateReceiver();
        int downloadedVersionCode = updateDownloadVersionCode;
        updateDownloadVersionCode = -1;
        if (status != DownloadManager.STATUS_SUCCESSFUL || apkUri == null) {
            showUpdateToast("Le téléchargement de la mise à jour a échoué.", Toast.LENGTH_LONG);
            return;
        }
        showUpdateToast(
            "Téléchargement terminé. Confirmez maintenant l'installation.",
            Toast.LENGTH_LONG);
        installDownloadedApk(apkUri, downloadedVersionCode);
    }

    private void installDownloadedApk(Uri apkUri, int versionCode) {
        Intent installer = new Intent(Intent.ACTION_VIEW);
        installer.setDataAndType(apkUri, APK_MIME);
        installer.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        pendingInstallVersionCode = versionCode;
        try {
            startActivity(installer);
        } catch (ActivityNotFoundException error) {
            pendingInstallVersionCode = -1;
            showUpdateToast("Aucun installateur APK disponible.", Toast.LENGTH_LONG);
            Log.w(TAG, "APK installer unavailable.", error);
        }
    }

    private final class NativeBridge {
        @JavascriptInterface
        public void request(int id, String json) {
            executor.execute(() -> {
                JSONObject result;
                try {
                    result = performRequest(new JSONObject(json));
                } catch (Exception error) {
                    result = new JSONObject();
                    try {
                        result.put("error", "Impossible de contacter ÉcoleDirecte. Vérifiez la connexion et réessayez.");
                    } catch (JSONException ignored) {
                        return;
                    }
                }
                String script = "window.receiveNativeResponse(" + id + "," + result + ")";
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) webView.evaluateJavascript(script, null);
                });
            });
        }

        @JavascriptInterface
        public void print() {
            runOnUiThread(() -> {
                PrintManager manager = (PrintManager) getSystemService(Context.PRINT_SERVICE);
                manager.print("Cahier de Texte", webView.createPrintDocumentAdapter("Cahier de Texte"), null);
            });
        }

        @JavascriptInterface
        public void commitAutofill() {
            if (android.os.Build.VERSION.SDK_INT < 26) return;
            runOnUiThread(() -> {
                AutofillManager manager = (AutofillManager) getSystemService("autofill");
                if (manager != null) manager.commit();
            });
        }

        @JavascriptInterface
        public String getVersionName() {
            try {
                return getDisplayVersion(getInstalledPackageInfo());
            } catch (PackageManager.NameNotFoundException error) {
                Log.w(TAG, "Unable to read installed app version.", error);
                return "";
            }
        }

        @JavascriptInterface
        public void checkForUpdate() {
            MainActivity.this.checkForUpdate(true);
        }

        @JavascriptInterface
        public void saveDocument(String name, String mime, String encoded) {
            runOnUiThread(() -> {
                if (pendingDocument != null) {
                    Toast.makeText(MainActivity.this, "Terminez d'abord l'enregistrement en cours.", Toast.LENGTH_LONG).show();
                    return;
                }
                try {
                    if (encoded.length() > ((MAX_RESPONSE + 2L) / 3) * 4) throw new IllegalArgumentException();
                    pendingDocument = Base64.decode(encoded, Base64.DEFAULT);
                    Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    intent.setType(mime.matches("[A-Za-z0-9.+-]+/[A-Za-z0-9.+-]+") ? mime : "application/octet-stream");
                    intent.putExtra(Intent.EXTRA_TITLE, name.replaceAll("[/\\\\\\p{Cntrl}]", "_"));
                    startActivityForResult(intent, SAVE_DOCUMENT);
                } catch (IllegalArgumentException | ActivityNotFoundException error) {
                    pendingDocument = null;
                    Toast.makeText(MainActivity.this, "Impossible d'enregistrer le document.", Toast.LENGTH_LONG).show();
                }
            });
        }
    }

    private JSONObject performRequest(JSONObject request) throws Exception {
        String path = request.getString("path");
        URI uri = new URI(path);
        String method = request.getString("method");
        if (uri.isAbsolute() || uri.getRawAuthority() != null || uri.getRawFragment() != null
            || uri.getRawPath() == null || !ALLOWED_PATH.matcher(uri.getRawPath()).matches()
            || !("GET".equals(method) || "POST".equals(method))) {
            throw new IllegalArgumentException("Invalid request");
        }
        byte[] body = request.optString("body", "").getBytes(StandardCharsets.UTF_8);
        if (body.length > 64 * 1024) throw new IllegalArgumentException("Request too large");
        HttpURLConnection connection = (HttpURLConnection) new URL(API_ORIGIN + path).openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestMethod(method);
        connection.setRequestProperty("Accept", "application/json, text/plain, */*");
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
        connection.setRequestProperty("Origin", "https://www.ecoledirecte.com");
        connection.setRequestProperty("Referer", "https://www.ecoledirecte.com/");
        JSONObject headers = request.optJSONObject("headers");
        if (headers != null) {
            for (String name : new String[] {"X-Token", "x-gtk", "2fa-token"}) {
                String value = headers.optString(name, "");
                if (!value.isEmpty()) connection.setRequestProperty(name, value);
            }
            String cookies = headers.optString("x-cookies", "");
            String gtk = headers.optString("x-gtk", "");
            if (!gtk.isEmpty() && !Pattern.compile("(^|;\\s*)GTK=", Pattern.CASE_INSENSITIVE).matcher(cookies).find()) {
                cookies += (cookies.isEmpty() ? "" : "; ") + "GTK=" + gtk;
            }
            if (!cookies.isEmpty()) connection.setRequestProperty("Cookie", cookies);
        }
        try {
            if ("POST".equals(method)) {
                connection.setDoOutput(true);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(body);
                }
            }
            int status = connection.getResponseCode();
            JSONObject responseHeaders = new JSONObject();
            for (String name : new String[] {"Content-Type", "Content-Disposition", "x-token", "2fa-token", "x-2fa-token"}) {
                String value = connection.getHeaderField(name);
                if (value != null) responseHeaders.put(name, value);
            }
            StringBuilder cookies = new StringBuilder();
            for (Map.Entry<String, List<String>> entry : connection.getHeaderFields().entrySet()) {
                if (entry.getKey() != null && "set-cookie".equalsIgnoreCase(entry.getKey())) {
                    for (String cookie : entry.getValue()) {
                        if (cookies.length() > 0) cookies.append("; ");
                        cookies.append(cookie.split(";", 2)[0]);
                    }
                }
            }
            if (cookies.length() > 0) responseHeaders.put("x-all-cookies", cookies.toString());
            InputStream stream = status >= 400 ? connection.getErrorStream() : connection.getInputStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            if (stream != null) {
                try (InputStream input = stream) {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        if (bytes.size() + count > MAX_RESPONSE) throw new IOException("Response too large");
                        bytes.write(buffer, 0, count);
                    }
                }
            }
            JSONObject result = new JSONObject();
            result.put("status", status);
            result.put("headers", responseHeaders);
            result.put("body", Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP));
            return result;
        } finally {
            connection.disconnect();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        showSystemBars();
        if (pendingUpdate != null && canInstallPackages()) {
            UpdateInfo update = pendingUpdate;
            pendingUpdate = null;
            enqueueUpdate(update);
        }
        if (pendingInstallVersionCode == -1) return;
        int expectedVersionCode = pendingInstallVersionCode;
        pendingInstallVersionCode = -1;
        try {
            if (getInstalledVersionCode() >= expectedVersionCode) {
                showUpdateToast("Mise à jour installée.", Toast.LENGTH_LONG);
            } else {
                showUpdateToast("Installation de la mise à jour annulée.", Toast.LENGTH_LONG);
            }
        } catch (PackageManager.NameNotFoundException error) {
            Log.w(TAG, "Unable to verify installed update.", error);
        }
    }

    private void prepareSystemBars() {
        android.view.Window window = getWindow();
        window.clearFlags(
            android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN
                | android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS
                | android.view.WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION);
        window.addFlags(
            android.view.WindowManager.LayoutParams.FLAG_FORCE_NOT_FULLSCREEN
                | android.view.WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            window.setStatusBarColor(Color.WHITE);
            window.setNavigationBarColor(Color.BLACK);
        }
        window.getDecorView().setSystemUiVisibility(getVisibleSystemUiFlags());
    }

    private void showSystemBars() {
        prepareSystemBars();
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            android.view.WindowInsetsController controller = getWindow().getInsetsController();
            if (controller != null) {
                int bars = WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars();
                controller.show(bars);
                controller.setSystemBarsAppearance(
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                controller.setSystemBarsAppearance(
                    0,
                    android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
        }
    }

    private int getVisibleSystemUiFlags() {
        int flags = View.SYSTEM_UI_FLAG_VISIBLE;
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
        }
        return flags;
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != SAVE_DOCUMENT) return;
        byte[] document = pendingDocument;
        pendingDocument = null;
        if (resultCode != RESULT_OK || data == null || data.getData() == null || document == null) return;
        Uri destination = data.getData();
        executor.execute(() -> {
            try (OutputStream output = getContentResolver().openOutputStream(destination)) {
                if (output == null) throw new IOException("No output stream");
                output.write(document);
                runOnUiThread(() -> Toast.makeText(this, "Document enregistré.", Toast.LENGTH_SHORT).show());
            } catch (IOException | SecurityException error) {
                runOnUiThread(() -> Toast.makeText(this, "Impossible d'enregistrer le document.", Toast.LENGTH_LONG).show());
            }
        });
    }

    @Override
    protected void onDestroy() {
        unregisterUpdateReceiver();
        executor.shutdownNow();
        webView.removeJavascriptInterface("AndroidNative");
        webView.destroy();
        super.onDestroy();
    }
}
