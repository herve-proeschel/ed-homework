package eu.proeschel.ed.homework.nativeapp;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.print.PrintManager;
import android.util.Base64;
import android.view.View;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.MimeTypeMap;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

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
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final String APP_HOST = "appassets.androidplatform.net";
    private static final String APP_URL = "https://" + APP_HOST + "/index.html";
    private static final String API_ORIGIN = "https://api.ecoledirecte.com";
    private static final int MAX_RESPONSE = 20 * 1024 * 1024;
    private static final int SAVE_DOCUMENT = 1;
    private static final Pattern ALLOWED_PATH = Pattern.compile(
        "^/v3/(login\\.awp|connexion/doubleauth\\.awp|telechargement\\.awp|"
        + "Eleves/\\d+/cahierdetexte(?:/\\d{4}-\\d{2}-\\d{2})?\\.awp|"
        + "E/\\d+/emploidutemps\\.awp|eleves/\\d+/(?:notes|messages)(?:/\\d+)?\\.awp)$",
        Pattern.CASE_INSENSITIVE);

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private WebView webView;
    private byte[] pendingDocument;

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        webView = new WebView(this);
        webView.setOnApplyWindowInsetsListener((view, insets) -> {
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(
                    WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            } else {
                view.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        setContentView(webView);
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
    }

    private static WebResourceResponse emptyResponse(int status, String reason) {
        return new WebResourceResponse("text/plain", "UTF-8", status, reason,
            new HashMap<>(), new java.io.ByteArrayInputStream(new byte[0]));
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
        executor.shutdownNow();
        webView.removeJavascriptInterface("AndroidNative");
        webView.destroy();
        super.onDestroy();
    }
}
