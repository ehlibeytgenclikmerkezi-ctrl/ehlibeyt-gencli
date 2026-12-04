package com.ehlibeyt.boykotdedektifi;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import com.journeyapps.barcodescanner.CaptureActivity;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int CAMERA_PERMISSION_REQUEST = 410;
    private WebView web;
    private boolean scannerPending = false;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        web.setWebViewClient(new WebViewClient());
        web.addJavascriptInterface(new AppBridge(), "Android");
        web.setBackgroundColor(0xFFF6F4EC);
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private void launchBarcodeScanner() {
        if (isFinishing() || isDestroyed()) return;
        try {
            IntentIntegrator scan = new IntentIntegrator(this);
            scan.setCaptureActivity(CaptureActivity.class);
            scan.setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES);
            scan.setPrompt("Ürün barkodunu kameraya gösterin");
            scan.setCameraId(0);
            scan.setBeepEnabled(false);
            scan.setBarcodeImageEnabled(false);
            scan.setOrientationLocked(false);
            scan.initiateScan();
        } catch (Exception e) {
            scannerPending = false;
            Toast.makeText(this, "Barkod kamerası açılamadı. Telefonun kamera iznini ve uygulama güncelliğini kontrol edin.", Toast.LENGTH_LONG).show();
        }
    }

    private void requestScanner() {
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            scannerPending = false;
            launchBarcodeScanner();
        } else {
            scannerPending = true;
            requestPermissions(new String[]{Manifest.permission.CAMERA}, CAMERA_PERMISSION_REQUEST);
        }
    }

    private class AppBridge {
        @JavascriptInterface public void scanBarcode() {
            runOnUiThread(() -> requestScanner());
        }

        @JavascriptInterface public void refreshBrands() {
            executor.execute(() -> {
                HttpURLConnection connection = null;
                String response = null;
                try {
                    URL url = new URL("https://raw.githubusercontent.com/ehlibeytgenclikmerkezi-ctrl/ehlibeyt-gencli/main/BoykotDedektifiAndroid/app/src/main/assets/brands.json");
                    connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(12000);
                    connection.setReadTimeout(12000);
                    connection.setRequestProperty("User-Agent", "BoykotDedektifi/1.3");
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                        StringBuilder body = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) body.append(line);
                        response = body.toString();
                    }
                } catch (Exception ignored) {
                    response = null;
                } finally {
                    if (connection != null) connection.disconnect();
                }
                final String result = response;
                runOnUiThread(() -> {
                    if (web == null) return;
                    if (result == null) {
                        web.evaluateJavascript("document.getElementById('updateStatus').textContent='Çevrim içi liste alınamadı; kayıtlı liste gösteriliyor.';", null);
                    } else {
                        web.evaluateJavascript("window.onBrandData(" + JSONObject.quote(result) + ");", null);
                    }
                });
            });
        }

        @JavascriptInterface public void lookupBarcode(String code) {
            if (code == null || !code.matches("[0-9]{8,14}")) {
                runOnUiThread(() -> { if (web != null) web.evaluateJavascript("document.getElementById('product').textContent='Geçersiz barkod.';", null); });
                return;
            }
            executor.execute(() -> {
                HttpURLConnection connection = null;
                String response = "{\"status\":0}";
                try {
                    URL url = new URL("https://world.openfoodfacts.org/api/v2/product/" + code + ".json?fields=product_name,brands,quantity,image_url");
                    connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("GET");
                    connection.setConnectTimeout(12000);
                    connection.setReadTimeout(12000);
                    connection.setRequestProperty("User-Agent", "BoykotDedektifi/1.3 (Android app)");
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                        StringBuilder body = new StringBuilder();
                        String line;
                        while ((line = reader.readLine()) != null) body.append(line);
                        response = body.toString();
                    }
                } catch (Exception ignored) {
                    response = "{\"status\":0}";
                } finally {
                    if (connection != null) connection.disconnect();
                }
                final String result = response;
                runOnUiThread(() -> {
                    if (web == null) return;
                    try {
                        web.evaluateJavascript("window.onProductData(" + JSONObject.quote(result) + ");", null);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Ürün bilgisi alınamadı", Toast.LENGTH_SHORT).show();
                    }
                });
            });
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == CAMERA_PERMISSION_REQUEST) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (granted && scannerPending) {
                scannerPending = false;
                launchBarcodeScanner();
            } else {
                scannerPending = false;
                Toast.makeText(this, "Barkod taramak için kamera izni gereklidir. Barkodu elle de girebilirsiniz.", Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        IntentResult result = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (result != null && result.getContents() != null && web != null) {
            web.evaluateJavascript("window.onNativeBarcode(" + JSONObject.quote(result.getContents()) + ");", null);
        }
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        if (web != null) {
            web.destroy();
            web = null;
        }
        super.onDestroy();
    }
}
