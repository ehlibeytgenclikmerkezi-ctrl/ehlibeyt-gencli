package com.ehlibeyt.boykotdedektifi;

import android.app.Activity;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.content.Intent;
import android.widget.Toast;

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
    private WebView web;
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
        web.setBackgroundColor(0xFFF3F7F4);
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    private class AppBridge {
        @JavascriptInterface public void scanBarcode() {
            runOnUiThread(() -> {
                IntentIntegrator scan = new IntentIntegrator(MainActivity.this);
                scan.setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES);
                scan.setPrompt("Ürün barkodunu kameraya gösterin");
                scan.setCameraId(0);
                scan.setBeepEnabled(false);
                scan.setBarcodeImageEnabled(false);
                scan.initiateScan();
            });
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
                    connection.setRequestProperty("User-Agent", "BoykotDedektifi/1.1");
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
                runOnUiThread(() -> web.evaluateJavascript("document.getElementById('product').textContent='Geçersiz barkod.';", null));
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
                    connection.setRequestProperty("User-Agent", "BoykotDedektifi/1.1 (Android app)");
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
                    try {
                        String safe = JSONObject.quote(result);
                        web.evaluateJavascript("window.onProductData(" + safe + ");", null);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Ürün bilgisi alınamadı", Toast.LENGTH_SHORT).show();
                    }
                });
            });
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        IntentResult result = IntentIntegrator.parseActivityResult(requestCode, resultCode, data);
        if (result != null) {
            if (result.getContents() != null) {
                String safe = JSONObject.quote(result.getContents());
                web.evaluateJavascript("window.onNativeBarcode(" + safe + ");", null);
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
