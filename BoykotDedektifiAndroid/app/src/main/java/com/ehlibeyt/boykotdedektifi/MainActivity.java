package com.ehlibeyt.boykotdedektifi;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.net.Uri;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONObject;
import org.json.JSONTokener;

public class MainActivity extends Activity {
    private static final String SOURCE = "https://www.boykotdedektifi.com/";
    private static final String OFF = "https://world.openfoodfacts.org/api/v2/product/";
    private static final int GREEN = Color.rgb(18,61,46);
    private static final int DARK = Color.rgb(27,90,67);
    private LinearLayout root;
    private WebView web;
    private String currentPage = "home";
    private TextView resultText;
    private String barcodeSummary = "";

    private static final String[][] CATEGORIES = {
        {"Araç Lastiği","22","🚗"},{"Ayakkabı","81","👟"},{"Bebek Ürünleri","65","🍼"},{"Beyaz Eşya","41","🧺"},
        {"Bilgisayar Bileşenleri","4","🖥️"},{"Bisküvi","31","🍪"},{"Çamaşır Yumuşatıcıları","19","🧴"},{"Çay","12","🍵"},
        {"Çikolata","104","🍫"},{"Cilt Bakımı","115","🧴"},{"Cips","33","🥔"},{"Deterjan","55","🫧"},
        {"Diş Bakımı","37","🪥"},{"Dondurma","41","🍦"},{"E-ticaret","81","🛍️"},{"Eğlence","24","🎭"},
        {"Elektrikli Ev Aletleri","63","🔌"},{"Et ve Ürünleri","20","🥩"},{"Ev Ürünleri","40","🏠"},{"Evcil Hayvan","59","🐾"},
        {"Finans","46","🏦"},{"Gazlı İçecekler","41","🥤"},{"Giyim-Tekstil","216","👕"},{"Gofret","8","🍫"},
        {"Hurma","48","🌴"},{"İçecek","96","🧃"},{"İnşaat-Tesisat","104","🧱"},
        {"İşletme","106","🏪"},{"Kahvaltılık","27","🍯"},{"Kahve","58","☕"},{"Kek","11","🍰"},
        {"Kişisel Bakım-Diğer","109","🧼"},{"Kırtasiye","35","✏️"},{"Kolonya","5","🧴"},{"Kozmetik","112","💄"},
        {"Lojistik","2","🚚"},{"Medya","40","📺"},{"Mobilya","31","🪑"},{"Motosiklet - Bisiklet","0","🚲"},
        {"Mutfak Eşyaları","44","🍽️"},{"Optik","4","👓"},{"Otomotiv","125","🚘"},{"Otomotiv Ürünleri","21","🛞"},
        {"Oyun","87","🎮"},{"Oyuncak","54","🧸"},{"Parfüm-Koku Spreyleri","86","🌸"},{"Peçete","18","🧻"},
        {"Pil-Batarya","4","🔋"},{"Sabun","41","🧼"},{"Saç Bakımı","98","💇"},
        {"Sakız-Şekerleme","81","🍬"},{"Seyahat-Konaklama","29","🧳"},{"Sigorta","29","🛡️"},
        {"Şirket","104","🏢"},{"Su","46","💧"},{"Süpermarket","44","🛒"},{"Süt Ürünleri","98","🥛"},
        {"Takı","7","💍"},{"Tarayıcı-Arama Motoru","7","🌐"},{"Tarım-Ziraat","52","🌱"},{"Teknolojik Cihaz Aksesuarları","5","🎧"},
        {"Teknolojik Cihazlar","104","📱"},{"Temel Gıda","179","🥫"},{"Temizlik-Diğer","52","🧽"},{"Termos","4","🫙"},
        {"Yakıt","35","⛽"},{"Yazılım","30","💻"},{"Yemiş-Çekirdek","14","🥜"},{"Yüzey Temizliği","66","🧹"}
    };

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(GREEN);
        getWindow().setNavigationBarColor(DARK);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setLoadsImagesAutomatically(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                if (resultText == null) return;
                if (currentPage.equals("results") || currentPage.equals("barcodeSource") || currentPage.equals("barcodeProduct")) {
                    view.evaluateJavascript("(function(){return document.body ? document.body.innerText : '';})()", value -> {
                        if (resultText == null) return;
                        String raw = jsString(value);
                        if (currentPage.equals("barcodeProduct")) {
                            handleBarcodeJson(raw);
                        } else {
                            String clean = cleanSourceText(raw);
                            if (currentPage.equals("barcodeSource")) {
                                resultText.setText(barcodeSummary + "\n\nKaynak değerlendirmesi\n" + (clean.isEmpty() ? "Kaynakta eşleşen sonuç alınamadı." : clean));
                            } else {
                                resultText.setText(clean.isEmpty() ? "Bu arama için sonuç bulunamadı. Farklı bir marka veya ürün adı deneyin." : clean);
                            }
                        }
                    });
                }
            }
        });
        showHome();
    }

    private String jsString(String value) {
        try { Object parsed = new JSONTokener(value).nextValue(); return parsed == null ? "" : parsed.toString(); }
        catch (Exception e) { return ""; }
    }

    private String cleanSourceText(String raw) {
        if (raw == null) return "";
        String s = raw.replace("Boykot Dedektifi", "").replace("boykotdedektifi.com", "");
        if (isBlockedSearch(s)) return "Bu arama desteklenmiyor.";
        s = s.replaceAll("(?m)^\\s*(Ana Sayfa|Hakkımızda|İletişim|Gizlilik Politikası)\\s*$", "");
        s = s.replaceAll("\\n{3,}", "\\n\\n").trim();
        if (s.length() > 6500) s = s.substring(0,6500) + "\\n\\n…";
        return s;
    }

    private void handleBarcodeJson(String raw) {
        try {
            JSONObject data = new JSONObject(raw);
            if (data.optInt("status",0) != 1) {
                resultText.setText("Bu barkod için ürün kaydı bulunamadı. Barkodu kontrol edip tekrar deneyin.");
                return;
            }
            JSONObject p = data.optJSONObject("product");
            if (p == null) { resultText.setText("Ürün bilgisi alınamadı."); return; }
            String name = p.optString("product_name", p.optString("product_name_tr","Ürün adı belirtilmemiş"));
            String brand = p.optString("brands","");
            String quantity = p.optString("quantity","Belirtilmemiş");
            org.json.JSONArray tags = p.optJSONArray("categories_tags");
            if (isBlockedSearch(name + " " + brand)) {
                resultText.setText("Bu ürün grubu uygulamada sorgulanmıyor.");
                return;
            }
            if (tags != null && isBlockedSearch(tags.toString())) {
                resultText.setText("Bu ürün grubu uygulamada sorgulanmıyor.");
                return;
            }
            if (tags != null) {
                for (int i=0; i<tags.length(); i++) {
                    String tag = tags.optString(i,"").toLowerCase(java.util.Locale.ROOT);
                    if (tag.contains("tobacco") || tag.contains("cigarette") || tag.contains("nicotine") || tag.contains("vaping") || tag.contains("pesticide") || tag.contains("insecticide")) {
                        resultText.setText("Bu ürün grubu uygulamada sorgulanmıyor.");
                        return;
                    }
                }
            }
            barcodeSummary = "Ürün: " + name + "\nMarka: " + (brand.isEmpty() ? "Belirtilmemiş" : brand) + "\nMiktar: " + quantity + "\nBarkod: " + lastBarcode;
            if (brand.trim().isEmpty()) {
                resultText.setText(barcodeSummary + "\n\nÜrünün marka bilgisi bulunamadı. Marka adını ayrıca aratın.");
                return;
            }
            currentPage = "barcodeSource";
            resultText.setText(barcodeSummary + "\n\nMarka değerlendirmesi getiriliyor…");
            web.loadUrl(SOURCE + "?s=" + Uri.encode(brand));
        } catch (Exception e) {
            resultText.setText("Ürün yanıtı okunamadı. Barkod numarasını kontrol edin.");
        }
    }

    private String lastBarcode = "";
    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold) t.setTypeface(null, Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL); return t;
    }
    private Button button(String label, boolean primary) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false);
        b.setTextColor(primary ? Color.WHITE : DARK); b.setTextSize(14);
        b.setBackground(shape(primary ? DARK : Color.rgb(232,239,232), 14));
        b.setPadding(dp(12),dp(7),dp(12),dp(7)); return b;
    }
    private void setup(String title) {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.rgb(246,244,236));
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(dp(16),dp(8),dp(16),dp(8)); top.setBackgroundColor(GREEN);
        TextView heading = text(title,18,Color.WHITE,true); top.addView(heading,new LinearLayout.LayoutParams(0,dp(54),1));
        Button sourceBtn = button("Kaynaklar",false); sourceBtn.setOnClickListener(v -> showSource());
        top.addView(sourceBtn,new LinearLayout.LayoutParams(-2,dp(44)));
        root.addView(top); setContentView(root);
    }
    private ScrollView scroll() {
        ScrollView s = new ScrollView(this);
        LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(15),dp(15),dp(15),dp(18));
        s.addView(body); root.addView(s,new LinearLayout.LayoutParams(-1,0,1)); return s;
    }
    private LinearLayout bodyOf(ScrollView s) { return (LinearLayout)s.getChildAt(0); }
    private void addCard(LinearLayout body, String title, String desc, String buttonText, Runnable action) {
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(15),dp(13),dp(15),dp(13)); card.setBackground(shape(Color.WHITE,17));
        TextView h=text(title,17,DARK,true); card.addView(h);
        TextView d=text(desc,13,Color.rgb(75,88,85),false); d.setPadding(0,dp(5),0,dp(11)); card.addView(d);
        Button b=button(buttonText,true); b.setOnClickListener(v->action.run()); card.addView(b);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(10); body.addView(card,lp);
    }
    private void addNav() {
        LinearLayout nav=new LinearLayout(this); nav.setPadding(dp(5),dp(5),dp(5),dp(5)); nav.setBackgroundColor(Color.WHITE);
        String[][] items={{"Ana Sayfa","home"},{"Ürün / Marka Ara","search"},{"Kategoriler","categories"},{"Kaynaklar","source"}};
        for(String[] item:items) {
            Button b=button(item[0],currentPage.equals(item[1])); b.setTextSize(11); b.setPadding(dp(2),dp(4),dp(2),dp(4));
            b.setOnClickListener(v->{if(item[1].equals("home"))showHome();else if(item[1].equals("search"))showSearch("name");else if(item[1].equals("categories"))showCategories();else showSource();});
            nav.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        root.addView(nav);
    }
    private void showHome() {
        currentPage="home"; resultText=null; setup("Ehlibeyt Boykot Rehberi"); ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        TextView intro=text("Ürün ve markaları görsel kategorilerden veya arama alanından inceleyin.",15,DARK,true);
        intro.setPadding(0,0,0,dp(14)); body.addView(intro);
        addCard(body,"Ürün Barkodu Sorgula","Barkod numarasını elle girerek ürün bilgisini ve marka değerlendirmesini görüntüleyin. Kamera kullanılmaz.","BARKOD İLE SORGULA",()->showSearch("barcode"));
        addCard(body,"Marka / Ürün Ara","Marka veya ürün adını yazın. Sonuçlar uygulama ekranında gösterilir.","ARAMAYI AÇ",()->showSearch("name"));
        addCard(body,"Görselli Kategoriler","69 desteklenen ürün ve marka kategorisinden seçim yapın.","KATEGORİLERİ GÖR",()->showCategories());
        addCard(body,"Kaynaklar","Kullanılan bilgi kaynakları ve açıklamalar.","KAYNAKLARI AÇ",()->showSource());
        addNav();
    }
    private void showSearch(String mode) {
        currentPage="search"; resultText=null; setup(mode.equals("barcode")?"Barkod ile Ürün Sorgula":"Marka / Ürün Ara"); ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        TextView tip=text(mode.equals("barcode")?"Ürün üzerindeki barkod numarasını girin":"Aradığınız marka veya ürünün adını yazın",15,DARK,true);
        tip.setPadding(0,0,0,dp(10)); body.addView(tip);
        EditText input=new EditText(this); input.setSingleLine(true); input.setTextSize(16);
        input.setHint(mode.equals("barcode")?"8–14 haneli barkod":"Marka veya ürün adı");
        input.setPadding(dp(13),dp(11),dp(13),dp(11)); input.setBackground(shape(Color.WHITE,13));
        body.addView(input,new LinearLayout.LayoutParams(-1,dp(56)));
        Button search=button(mode.equals("barcode")?"BARKODU SORGULA":"MARKAYI ARA",true);
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(50)); bp.topMargin=dp(10); body.addView(search,bp);
        Runnable doSearch=()->{
            String q=input.getText().toString().trim(); if(q.isEmpty()){Toast.makeText(this,"Önce bir değer girin.",Toast.LENGTH_SHORT).show();return;}
            ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);
            if(mode.equals("barcode")) lookupBarcode(q);
            else if (isBlockedSearch(q)) Toast.makeText(this,"Bu arama desteklenmiyor.",Toast.LENGTH_LONG).show();
            else showResults(SOURCE+"?s="+Uri.encode(q),"Arama Sonuçları");
        };
        search.setOnClickListener(v->doSearch.run());
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){doSearch.run();return true;}return false;});
        TextView note=text(mode.equals("barcode")?"Kamera özelliği bulunmaz; barkod numarası elle girilir.":"Kaynak adı yalnızca Kaynaklar bölümünde gösterilir. Arama sonuçları bu ekranda görüntülenir.",12,Color.DKGRAY,false);
        note.setPadding(0,dp(12),0,0); body.addView(note); addNav();
    }
    private boolean isBlockedSearch(String query) {
        String q = query.toLowerCase(java.util.Locale.ROOT)
            .replace("ı","i").replace("ş","s").replace("ğ","g").replace("ü","u").replace("ö","o").replace("ç","c");
        String[] blocked = {"sigara","tutun","nikotin","vape","tobacco","cigarette","pestisit","hasere ilaci","bocek ilaci","insecticide","pesticide","alkol","bira","sarap","vodka","viski","whisky","wine","beer","liquor","bahis","kumar","casino","gambling","betting","uyuşturucu","uyusturucu","esrar","marijuana","cannabis","cocaine","kokain","thc","cbd","steroid","tabanca","tufek","silah","mermi","muhimmat","knife","firearm","ammunition"};
        for (String term : blocked) if (q.contains(term)) return true;
        return false;
    }

    private void lookupBarcode(String code) {
        String digits=code.replaceAll("[^0-9]","");
        if(digits.length()<8||digits.length()>14){Toast.makeText(this,"8–14 rakamdan oluşan barkod girin.",Toast.LENGTH_LONG).show();return;}
        lastBarcode=digits; currentPage="barcodeProduct"; setup("Barkod Sonucu"); ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        resultText=text("Ürün bilgisi sorgulanıyor…",14,DARK,false); resultText.setGravity(Gravity.TOP);
        resultText.setPadding(dp(14),dp(14),dp(14),dp(14)); resultText.setBackground(shape(Color.WHITE,14));
        body.addView(resultText,new LinearLayout.LayoutParams(-1,-2));
        TextView note=text("Ürün bilgisi Open Food Facts kayıtlarından alınır. Marka değerlendirmesi ayrıca kaynak kayıtlarında aranır.",12,Color.DKGRAY,false);
        note.setPadding(0,dp(12),0,0); body.addView(note); addNav();
        web.setVisibility(View.GONE); if(web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web);
        root.addView(web,new LinearLayout.LayoutParams(1,1));
        web.loadUrl(OFF+Uri.encode(digits)+".json?fields=product_name,product_name_tr,brands,quantity,image_url,categories_tags");
    }
    private void showResults(String url,String title) {
        currentPage="results"; setup(title); ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        resultText=text("Sonuçlar getiriliyor…",14,Color.rgb(55,65,62),false); resultText.setGravity(Gravity.TOP);
        resultText.setPadding(dp(14),dp(14),dp(14),dp(14)); resultText.setBackground(shape(Color.WHITE,14));
        body.addView(resultText,new LinearLayout.LayoutParams(-1,-2));
        TextView disclaimer=text("Bilgiler kaynak sayfasındaki güncel kayıtlardan alınır. Sonuç bulunmaması, markanın kesin olarak boykot dışı olduğu anlamına gelmez.",12,Color.DKGRAY,false);
        disclaimer.setPadding(0,dp(12),0,0); body.addView(disclaimer); attachWeb();
        web.setVisibility(View.GONE); root.addView(web,new LinearLayout.LayoutParams(1,1)); addNav(); web.loadUrl(url);
    }
    private void attachWeb() { if(web.getParent() instanceof ViewGroup)((ViewGroup)web.getParent()).removeView(web); }
    private void showCategories() {
        currentPage="categories"; resultText=null; setup("Ürün ve Marka Kategorileri"); ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        TextView info=text("Kategori seçildiğinde ilgili marka kayıtları uygulama içinde listelenir.",13,DARK,false);
        info.setPadding(0,0,0,dp(12)); body.addView(info);
        for(String[] c:CATEGORIES) {
            LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.HORIZONTAL); card.setGravity(Gravity.CENTER_VERTICAL);
            card.setPadding(dp(13),dp(11),dp(13),dp(11)); card.setBackground(shape(Color.WHITE,15));
            TextView emoji=text(c[2],25,DARK,true); emoji.setGravity(Gravity.CENTER); card.addView(emoji,new LinearLayout.LayoutParams(dp(44),dp(44)));
            LinearLayout infoCol=new LinearLayout(this); infoCol.setOrientation(LinearLayout.VERTICAL);
            TextView name=text(c[0],14,DARK,true); infoCol.addView(name);
            TextView count=text(c[1]+" marka kaydı",11,Color.GRAY,false); infoCol.addView(count);
            LinearLayout.LayoutParams ilp=new LinearLayout.LayoutParams(0,-2,1); ilp.leftMargin=dp(10); card.addView(infoCol,ilp);
            TextView arrow=text("›",27,DARK,true); card.addView(arrow);
            card.setOnClickListener(v->showResults(SOURCE+"?s="+Uri.encode(c[0]),c[0]));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(8); body.addView(card,lp);
        }
        addNav();
    }
    private void showSource() {
        currentPage="source"; resultText=null; setup("Kaynaklar"); ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        TextView info=text("Uygulamada kullanılan veri kaynakları bu bölümde listelenir. Kaynak siteler arama sırasında ekranda açılmaz; bulunan kayıtlar uygulama içinde gösterilir.",14,DARK,false);
        info.setPadding(0,0,0,dp(14)); body.addView(info);
        addCard(body,"Boykot Dedektifi","Marka ve kategori kayıtlarının kontrol edildiği kaynak. Kaynak adı yalnızca bu bölümde gösterilir.","KAYNAK BİLGİSİ",()->Toast.makeText(this,"Kaynak: Boykot Dedektifi",Toast.LENGTH_SHORT).show());
        addCard(body,"Open Food Facts","Barkodla ürün adı, marka ve miktar bilgisini sağlayan ürün veri tabanı.","KAYNAK BİLGİSİ",()->Toast.makeText(this,"Kaynak: Open Food Facts",Toast.LENGTH_SHORT).show());
        addNav();
    }
    @Override public void onBackPressed() {
        if(currentPage.equals("search")||currentPage.equals("categories")||currentPage.equals("source")||currentPage.equals("results")||currentPage.startsWith("barcode")) { showHome(); return; }
        super.onBackPressed();
    }
}