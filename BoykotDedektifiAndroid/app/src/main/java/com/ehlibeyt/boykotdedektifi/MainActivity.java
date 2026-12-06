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

public class MainActivity extends Activity {
    private static final String SOURCE = "https://www.boykotdedektifi.com/";
    private static final int GREEN = Color.rgb(0,145,122);
    private static final int DARK = Color.rgb(0,105,90);
    private LinearLayout root;
    private WebView web;
    private String currentPage = "home";
    private TextView resultText;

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
                if (currentPage.equals("results") && resultText != null) {
                    view.evaluateJavascript("(function(){return document.body ? document.body.innerText : '';})()", value -> {
                        if (!currentPage.equals("results") || resultText == null) return;
                        try {
                            Object parsed = new org.json.JSONTokener(value).nextValue();
                            String content = parsed == null ? "" : parsed.toString().replace("Boykot Dedektifi", "").replace("boykotdedektifi.com", "").trim();
                            if (content.isEmpty() || content.equals("null")) {
                                resultText.setText("Bu arama için kaynakta sonuç alınamadı. Farklı bir marka veya ürün adı deneyebilirsin.");
                            } else {
                                if (content.length() > 5000) content = content.substring(0, 5000) + "\\n\\n…";
                                resultText.setText(content);
                            }
                        } catch (Exception e) {
                            resultText.setText("Sonuç okunamadı. Lütfen tekrar dene.");
                        }
                    });
                }
            }
        });
        showHome();
    }

    private int dp(int n) { return (int)(n * getResources().getDisplayMetrics().density + .5f); }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold) t.setTypeface(null, Typeface.BOLD);
        t.setGravity(Gravity.CENTER_VERTICAL); return t;
    }

    private Button button(String label, boolean primary) {
        Button b = new Button(this); b.setText(label); b.setAllCaps(false);
        b.setTextColor(primary ? Color.WHITE : DARK);
        b.setTextSize(15); b.setBackground(shape(primary ? GREEN : Color.rgb(230,246,242), 14));
        b.setPadding(dp(14),dp(8),dp(14),dp(8)); return b;
    }

    private void setup(String title) {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(Color.rgb(246,249,248));
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(dp(18),dp(8),dp(18),dp(8)); top.setBackgroundColor(GREEN);
        TextView heading = text(title,19,Color.WHITE,true); top.addView(heading,new LinearLayout.LayoutParams(0,dp(54),1));
        Button sourceBtn = button("Resmî Kaynak",false);
        sourceBtn.setOnClickListener(v -> showSource());
        top.addView(sourceBtn,new LinearLayout.LayoutParams(-2,dp(44)));
        root.addView(top);
        setContentView(root);
    }

    private ScrollView scroll() {
        ScrollView s = new ScrollView(this);
        LinearLayout body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(18),dp(18),dp(18),dp(20));
        s.addView(body); root.addView(s,new LinearLayout.LayoutParams(-1,0,1)); return s;
    }

    private LinearLayout bodyOf(ScrollView s) { return (LinearLayout)s.getChildAt(0); }

    private void addCard(LinearLayout body, String title, String desc, String buttonText, Runnable action) {
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setPadding(dp(16),dp(14),dp(16),dp(14)); card.setBackground(shape(Color.WHITE,18));
        TextView h=text(title,18,DARK,true); card.addView(h);
        TextView d=text(desc,14,Color.rgb(75,88,85),false); d.setPadding(0,dp(5),0,dp(12)); card.addView(d);
        Button b=button(buttonText,true); b.setOnClickListener(v->action.run()); card.addView(b);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(12); body.addView(card,lp);
    }

    private void addNav() {
        LinearLayout nav=new LinearLayout(this); nav.setPadding(dp(6),dp(5),dp(6),dp(5)); nav.setBackgroundColor(Color.WHITE);
        String[][] items={{"Ana Sayfa","home"},{"Ara","search"},{"Kategoriler","categories"},{"Kaynak","source"}};
        for(String[] item:items) {
            Button b=button(item[0],currentPage.equals(item[1]));
            b.setTextSize(12); b.setPadding(dp(3),dp(4),dp(3),dp(4));
            b.setOnClickListener(v->{if(item[1].equals("home"))showHome();else if(item[1].equals("search"))showSearch("name");else if(item[1].equals("categories"))showCategories();else showSource();});
            nav.addView(b,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        root.addView(nav);
    }

    private void showHome() {
        currentPage="home"; setup("Ehlibeyt Boykot Rehberi"); ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        TextView intro=text("Marka ve ürünler hakkında bilgi ara, kaynak bağlantılarını incele.",16,DARK,true);
        intro.setPadding(0,0,0,dp(14)); body.addView(intro);
        addCard(body,"Barkod Ara","Barkod numarasını yaz. Kamera taraması yok; doğrudan numarayla arama.","BARKOD NUMARASI GİR",()->showSearch("barcode"));
        addCard(body,"Marka / Ürün Ara","Marka ya da ürün adını yazarak kaynakta arama yap.","İSİM İLE ARA",()->showSearch("name"));
        addCard(body,"Kategoriler","Ürün ve marka konularına göre kaynak sayfalarını keşfet.","KATEGORİLERİ GÖR",()->showCategories());
        addCard(body,"Kaynaklar","Boykot değerlendirmelerini ve kaynak açıklamalarını incele.","KAYNAKLARI AÇ",()->showSource());
        addNav();
    }

    private void showSearch(String mode) {
        currentPage="search"; setup(mode.equals("barcode")?"Barkod Ara":"Marka / Ürün Ara"); ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        TextView tip=text(mode.equals("barcode")?"Barkod numarasını gir":"Marka veya ürün adını gir",15,DARK,true);
        tip.setPadding(0,0,0,dp(10)); body.addView(tip);
        EditText input=new EditText(this); input.setSingleLine(true); input.setTextSize(17);
        input.setHint(mode.equals("barcode")?"Örn. 869...":"Örn. ürün veya marka adı");
        input.setPadding(dp(14),dp(12),dp(14),dp(12)); input.setBackground(shape(Color.WHITE,14));
        body.addView(input,new LinearLayout.LayoutParams(-1,dp(58)));
        Button search=button("Ara",true); search.setVisibility(View.GONE);
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,dp(52)); bp.topMargin=dp(12); body.addView(search,bp);
        input.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence a,int st,int count,int after){}
            public void onTextChanged(CharSequence value,int st,int before,int count){search.setVisibility(value.toString().trim().isEmpty()?View.GONE:View.VISIBLE);}
            public void afterTextChanged(android.text.Editable e){}
        });
        Runnable doSearch=()->{
            String q=input.getText().toString().trim();
            if(q.isEmpty())return;
            ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);
            String url=SOURCE+"?s="+Uri.encode(q);
            showResults(url,mode.equals("barcode")?"Barkod arama sonuçları":"Marka / ürün sonuçları");
        };
        search.setOnClickListener(v->doSearch.run());
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v,id,event)->{if(id==android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH){doSearch.run();return true;}return false;});
        TextView note=text("Sonuçlar uygulama içinde gösterilir. Sonuç bulunmaması tek başına boykot dışı olduğu anlamına gelmez.",13,Color.DKGRAY,false);
        note.setPadding(0,dp(16),0,0); body.addView(note);
        addNav();
    }

    private void showCategories() {
        currentPage="categories"; setup("Kategoriler"); ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        TextView info=text("Kategoriyi seçerek resmî kaynakta aratabilirsin.",14,DARK,false); body.addView(info);
        String[] cats={"Gıda ve İçecek","Temel Gıda","Giyim ve Tekstil","Kozmetik ve Kişisel Bakım","Teknoloji ve Elektronik","Temizlik Ürünleri","Restoran ve Kafeler","Sağlık","Ulaşım ve Enerji","Diğer Markalar"};
        for(String c:cats) addCard(body,c,"Kaynakta kategori adına göre arama yap.","KATEGORİDE ARA",()->showResults(SOURCE+"?s="+Uri.encode(c),c));
        addNav();
    }

    private void attachWeb() {
        if(web.getParent() instanceof ViewGroup) ((ViewGroup)web.getParent()).removeView(web);
    }

    private void showResults(String url,String title) {
        currentPage="results"; setup(title);
        ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        TextView heading=text("Arama sonuçları",17,DARK,true);
        heading.setPadding(0,0,0,dp(10)); body.addView(heading);
        resultText=text("Kaynak verileri alınıyor…",14,Color.rgb(55,65,62),false);
        resultText.setGravity(Gravity.TOP);
        resultText.setPadding(dp(14),dp(14),dp(14),dp(14));
        resultText.setBackground(shape(Color.WHITE,14));
        body.addView(resultText,new LinearLayout.LayoutParams(-1,-2));
        TextView disclaimer=text("Değerlendirmeler zamanla değişebilir. Sonuç bulunmaması tek başına boykot dışı olduğu anlamına gelmez.",12,Color.DKGRAY,false);
        disclaimer.setPadding(0,dp(12),0,0); body.addView(disclaimer);
        attachWeb();
        web.setVisibility(View.GONE);
        root.addView(web,new LinearLayout.LayoutParams(1,1));
        addNav();
        web.loadUrl(url);
    }

    private void showSource() {
        currentPage="source"; setup("Kaynaklar • Boykot Dedektifi"); ScrollView s=scroll(); LinearLayout body=bodyOf(s);
        TextView info=text("Bu uygulamada kullanılan bilgi kaynağı burada belirtilir. Kaynak ana sayfası otomatik olarak açılmaz.",15,DARK,false);
        info.setPadding(0,0,0,dp(14)); body.addView(info);
        addCard(body,"Boykot Dedektifi","Marka ve ürün aramalarında başvurulan kaynak.","KAYNAK BİLGİSİ",()->Toast.makeText(this,"Kaynak adı: Boykot Dedektifi",Toast.LENGTH_SHORT).show());
        addNav();
    }

    @Override public void onBackPressed() {
        if(currentPage.equals("search")||currentPage.equals("categories")||currentPage.equals("source")||currentPage.equals("results")) { showHome(); return; }
        super.onBackPressed();
    }
}
