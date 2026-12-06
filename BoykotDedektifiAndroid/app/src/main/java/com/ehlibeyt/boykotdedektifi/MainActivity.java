package com.ehlibeyt.boykotdedektifi;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.Gravity;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;

public class MainActivity extends Activity {
    private static final String SOURCE = "https://www.boykotdedektifi.com/";
    private WebView web;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(Color.rgb(0,145,122));
        getWindow().setNavigationBarColor(Color.rgb(0,112,96));
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.WHITE);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(16,8,12,8);
        bar.setBackgroundColor(Color.rgb(0,145,122));
        TextView title = new TextView(this);
        title.setText("Boykot Dedektifi");
        title.setTextColor(Color.WHITE);
        title.setTextSize(19);
        title.setTypeface(null,1);
        bar.addView(title,new LinearLayout.LayoutParams(0,dp(48),1));

        Button scan = new Button(this);
        scan.setText("Barkod Tara");
        scan.setTextColor(Color.WHITE);
        scan.setAllCaps(false);
        scan.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(0,112,96)));
        bar.addView(scan,new LinearLayout.LayoutParams(-2,dp(48)));
        scan.setOnClickListener(v -> startScan());
        page.addView(bar,new LinearLayout.LayoutParams(-1,dp(64)));

        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setLoadsImagesAutomatically(true);
        web.setWebViewClient(new WebViewClient());
        page.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(page);
        web.loadUrl(SOURCE);
    }

    private int dp(int value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void startScan() {
        IntentIntegrator scan = new IntentIntegrator(this);
        scan.setDesiredBarcodeFormats(IntentIntegrator.ONE_D_CODE_TYPES);
        scan.setPrompt("Ürünün barkodunu çerçeveye al");
        scan.setBeepEnabled(true);
        scan.setOrientationLocked(false);
        scan.setCaptureActivity(com.journeyapps.barcodescanner.CaptureActivity.class);
        scan.initiateScan();
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,android.content.Intent data) {
        IntentResult result = IntentIntegrator.parseActivityResult(requestCode,resultCode,data);
        if(result != null) {
            if(result.getContents() != null) {
                String code = result.getContents();
                new android.app.AlertDialog.Builder(this)
                    .setTitle("Barkod okundu")
                    .setMessage("Barkod: " + code + "\n\nMarka ve boykot durumunu resmî Boykot Dedektifi veri kaynağında kontrol edebilirsiniz.")
                    .setPositiveButton("Resmî marka listesine git",(d,w)->web.loadUrl(SOURCE))
                    .setNegativeButton("Kapat",null).show();
            } else Toast.makeText(this,"Tarama iptal edildi",Toast.LENGTH_SHORT).show();
            return;
        }
        super.onActivityResult(requestCode,resultCode,data);
    }

    @Override public void onBackPressed() {
        if(web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
