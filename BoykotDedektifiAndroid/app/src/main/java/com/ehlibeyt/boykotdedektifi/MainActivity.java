package com.ehlibeyt.boykotdedektifi;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import com.journeyapps.barcodescanner.CaptureActivity;
import com.google.zxing.integration.android.IntentIntegrator;
import com.google.zxing.integration.android.IntentResult;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int CAMERA_PERMISSION_REQUEST = 410;
    private static final int GREEN = Color.rgb(18,61,46);
    private static final int GREEN2 = Color.rgb(27,90,67);
    private static final int GOLD = Color.rgb(198,166,90);
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ArrayList<JSONObject> brands = new ArrayList<>();
    private LinearLayout root, brandList;
    private EditText barcodeInput, searchInput;
    private Spinner filterSpinner;
    private TextView statusText, resultText, countText;
    private String currentFilter = "Tüm sınıflar";
    private boolean scannerPending = false;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(GREEN);
        getWindow().setNavigationBarColor(GREEN);
        buildNativeScreen();
        loadLocalBrands();
        refreshBrands(false);
    }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }

    private GradientDrawable shape(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radius));
        if (stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private LinearLayout row() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    private LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w < 0 ? w : dp(w), h < 0 ? h : dp(h));
    }

    private void buildNativeScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        root = column();
        root.setBackgroundColor(Color.rgb(246,244,236));
        scroll.addView(root);
        setContentView(scroll);

        LinearLayout header = column();
        header.setPadding(dp(20), dp(22), dp(20), dp(24));
        header.setBackground(shape(GREEN, GOLD, 0));
        ImageView logo = new ImageView(this);
        try { logo.setImageBitmap(android.graphics.BitmapFactory.decodeStream(getAssets().open("logo.webp"))); }
        catch (Exception ignored) { logo.setImageResource(android.R.drawable.ic_menu_search); }
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setBackground(shape(Color.WHITE, GOLD, 50));
        header.addView(logo, lp(82,82));
        TextView title = text("BOYKOT DEDEKTİFİ", 14, Color.rgb(241,217,149), true);
        title.setPadding(0, dp(12), 0, 0);
        header.addView(title);
        TextView subtitle = text("Ürünü tara, kaynağı incele.", 25, Color.WHITE, true);
        subtitle.setPadding(0, dp(4), 0, 0);
        header.addView(subtitle);
        TextView desc = text("Marka arama · Barkod okuma · Kaynak temelli değerlendirme", 13, Color.rgb(230,239,233), false);
        desc.setPadding(0, dp(5), 0, 0);
        header.addView(desc);
        root.addView(header, lp(-1,-2));

        LinearLayout content = column();
        content.setPadding(dp(14), dp(15), dp(14), dp(28));
        root.addView(content, lp(-1,-2));

        LinearLayout scanCard = card();
        content.addView(scanCard, lp(-1,-2));
        scanCard.addView(text("ÜRÜNÜ HIZLICA KONTROL ET", 16, GREEN, true));
        barcodeInput = edit("Barkod numarasını buraya yaz", true);
        LinearLayout.LayoutParams inputLp = lp(-1,50);
        inputLp.topMargin = dp(12);
        scanCard.addView(barcodeInput, inputLp);
        LinearLayout buttons = row();
        LinearLayout.LayoutParams buttonsLp = lp(-1,48); buttonsLp.topMargin = dp(10);
        scanCard.addView(buttons, buttonsLp);
        Button scan = button("📷 Kamerayla barkod tara");
        Button lookup = button("Ürünü bul");
        buttons.addView(scan, new LinearLayout.LayoutParams(0, dp(46), 1));
        LinearLayout.LayoutParams gap = lp(8,1);
        View spacer = new View(this); buttons.addView(spacer,gap);
        buttons.addView(lookup, new LinearLayout.LayoutParams(0, dp(46), 1));
        scan.setOnClickListener(v -> requestScanner());
        lookup.setOnClickListener(v -> lookupBarcode(barcodeInput.getText().toString()));
        Button refresh = button("Marka listesini güncelle");
        refresh.setBackground(shape(Color.rgb(238,232,215), 0, 12));
        refresh.setTextColor(GREEN);
        LinearLayout.LayoutParams refreshLp = lp(-1,44); refreshLp.topMargin = dp(8);
        scanCard.addView(refresh, refreshLp);
        refresh.setOnClickListener(v -> refreshBrands(true));
        statusText = text("Marka listesi yükleniyor…", 12, Color.DKGRAY, false);
        statusText.setPadding(0, dp(10), 0, 0);
        scanCard.addView(statusText);
        resultText = text("", 13, GREEN, false);
        resultText.setPadding(dp(11), dp(10), dp(11), dp(10));
        resultText.setBackground(shape(Color.rgb(250,249,244), Color.rgb(228,223,207), 12));
        resultText.setVisibility(View.GONE);
        LinearLayout.LayoutParams resultLp = lp(-1,-2); resultLp.topMargin = dp(10);
        scanCard.addView(resultText,resultLp);

        LinearLayout searchCard = card();
        LinearLayout.LayoutParams searchCardLp = lp(-1,-2); searchCardLp.topMargin = dp(12);
        content.addView(searchCard,searchCardLp);
        searchCard.addView(text("BOYKOT MARKASI ARA",16,GREEN,true));
        searchInput = edit("Marka / ürün / kategori yaz", false);
        LinearLayout.LayoutParams searchLp = lp(-1,48); searchLp.topMargin = dp(10);
        searchCard.addView(searchInput,searchLp);
        filterSpinner = new Spinner(this);
        String[] options = {"Tüm sınıflar","Öncelikli boykot hedefi","Desteklenen toplumsal kampanya","Baskı hedefi"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, options);
        filterSpinner.setAdapter(adapter);
        LinearLayout.LayoutParams spinnerLp = lp(-1,48); spinnerLp.topMargin = dp(7);
        searchCard.addView(filterSpinner,spinnerLp);
        countText = text("",12,Color.DKGRAY,false);
        countText.setPadding(0,dp(8),0,0);
        searchCard.addView(countText);
        Button onlineSearch = button("İnternette ürün / marka ara");
        onlineSearch.setTextColor(GREEN);
        onlineSearch.setBackground(shape(Color.rgb(238,232,215),0,12));
        LinearLayout.LayoutParams onlineLp = lp(-1,46); onlineLp.topMargin=dp(9);
        searchCard.addView(onlineSearch,onlineLp);
        onlineSearch.setOnClickListener(v -> searchOnlineProducts(searchInput.getText().toString().trim()));
        brandList = column();
        LinearLayout.LayoutParams listLp = lp(-1,-2); listLp.topMargin = dp(10);
        content.addView(brandList,listLp);

        LinearLayout sourceCard = card();
        LinearLayout.LayoutParams sourceLp = lp(-1,-2); sourceLp.topMargin = dp(12);
        content.addView(sourceCard,sourceLp);
        sourceCard.addView(text("KAYNAKLARI İNCELE",16,GREEN,true));
        addLink(sourceCard,"BDS Movement resmî sitesi","https://bdsmovement.net/");
        addLink(sourceCard,"Boykotmu – marka ve barkod envanteri","https://boykotmu.com/envanter");
        addLink(sourceCard,"Open Food Facts ürün verileri","https://openfoodfacts.org/");
        TextView notice = text("Bilgilendirme: Bu uygulamadaki sınıflar BDS Movement'ın 30 Kasım 2024 tarihli rehberine dayanır. Kategoriler birbirinden farklıdır. Listede bulunmamak, bir markanın kesin olarak boykot dışı olduğu anlamına gelmez. Ürün verileri topluluk katkılıdır ve eksik olabilir.",12,Color.rgb(102,80,31),false);
        notice.setPadding(dp(12),dp(12),dp(12),dp(12));
        notice.setBackground(shape(Color.rgb(251,245,230),Color.rgb(232,217,180),12));
        LinearLayout.LayoutParams noticeLp=lp(-1,-2);noticeLp.topMargin=dp(12);
        content.addView(notice,noticeLp);

        searchInput.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s,int st,int c,int a){}
            public void onTextChanged(CharSequence s,int st,int before,int count){ renderBrands(); }
            public void afterTextChanged(android.text.Editable e){}
        });
        filterSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){currentFilter=options[pos];renderBrands();}
            public void onNothingSelected(android.widget.AdapterView<?> p){}
        });
    }

    private LinearLayout card() {
        LinearLayout c = column();
        c.setPadding(dp(14),dp(14),dp(14),dp(14));
        c.setBackground(shape(Color.WHITE,Color.rgb(228,223,207),16));
        return c;
    }

    private EditText edit(String hint, boolean numeric) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(14);
        e.setHint(hint);
        e.setPadding(dp(12),0,dp(12),0);
        e.setBackground(shape(Color.WHITE,Color.rgb(217,211,194),11));
        if(numeric) e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        return e;
    }

    private Button button(String label) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(12);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setPadding(dp(5),0,dp(5),0);
        b.setBackground(shape(GREEN2,0,12));
        return b;
    }

    private void addLink(LinearLayout parent,String label,String url) {
        TextView t=text("↗  "+label,14,GREEN2,true);
        t.setPadding(0,dp(12),0,dp(4));
        t.setOnClickListener(v->{try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(Exception ignored){}});
        parent.addView(t);
    }

    private void loadLocalBrands() {
        try {
            String json=readStream(getAssets().open("brands.json"));
            parseBrands(json);
            statusText.setText("Cihazdaki kayıtlı marka listesi yüklendi.");
        } catch(Exception e) { statusText.setText("Kayıtlı marka listesi açılamadı."); }
    }

    private String readStream(InputStream in) throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        byte[] buffer=new byte[4096]; int n;
        while((n=in.read(buffer))!=-1) out.write(buffer,0,n);
        in.close();
        return out.toString("UTF-8");
    }

    private void parseBrands(String raw) throws Exception {
        JSONObject data=new JSONObject(raw);
        JSONArray arr=data.optJSONArray("brands");
        brands.clear();
        if(arr!=null) for(int i=0;i<arr.length();i++) brands.add(arr.getJSONObject(i));
        renderBrands();
    }

    private void refreshBrands(boolean showMessage) {
        if(showMessage) statusText.setText("Güncel marka listesi kontrol ediliyor…");
        executor.execute(()->{
            HttpURLConnection c=null;
            try{
                URL url=new URL("https://raw.githubusercontent.com/ehlibeytgenclikmerkezi-ctrl/ehlibeyt-gencli/main/BoykotDedektifiAndroid/app/src/main/assets/brands.json");
                c=(HttpURLConnection)url.openConnection();c.setConnectTimeout(12000);c.setReadTimeout(12000);
                c.setRequestProperty("User-Agent","BoykotDedektifi/1.4");
                String body=readStream(c.getInputStream());
                JSONObject parsed=new JSONObject(body);
                runOnUiThread(()->{
                    try{parseBrands(body);getPreferences(MODE_PRIVATE).edit().putString("brands",body).apply();statusText.setText("Marka listesi sunucudan güncellendi · "+parsed.optString("checkedAt",""));}catch(Exception ignored){}
                });
            }catch(Exception e){
                runOnUiThread(()->{
                    String cached=getPreferences(MODE_PRIVATE).getString("brands",null);
                    if(cached!=null)try{parseBrands(cached);}catch(Exception ignored){}
                    statusText.setText("Çevrim içi güncelleme yapılamadı. Cihazdaki kayıtlı liste kullanılıyor.");
                });
            }finally{if(c!=null)c.disconnect();}
        });
    }

    private String norm(String s) {
        return (s==null?"":s).toLowerCase(new java.util.Locale("tr","TR")).replace("ı","i").replace("ş","s").replace("ğ","g").replace("ü","u").replace("ö","o").replace("ç","c").replaceAll("[^a-z0-9]","");
    }

    private void renderBrands() {
        if(brandList==null)return;
        brandList.removeAllViews();
        String term=norm(searchInput==null?"":searchInput.getText().toString());
        int shown=0;
        for(JSONObject b:brands){
            String name=b.optString("name"),category=b.optString("category"),status=b.optString("status");
            if(!currentFilter.equals("Tüm sınıflar")&&!currentFilter.equals(status))continue;
            JSONArray aliases=b.optJSONArray("aliases");
            String all=name+" "+category;
            if(aliases!=null)for(int i=0;i<aliases.length();i++)all+=" "+aliases.optString(i);
            if(!term.isEmpty()&&!norm(all).contains(term))continue;
            LinearLayout item=column();
            item.setPadding(dp(13),dp(12),dp(13),dp(12));
            item.setBackground(shape(Color.WHITE,Color.rgb(228,223,207),13));
            LinearLayout.LayoutParams itemLp=lp(-1,-2);itemLp.bottomMargin=dp(8);
            brandList.addView(item,itemLp);
            item.addView(text(name,15,Color.rgb(32,49,39),true));
            TextView badge=text(status,11,Color.rgb(96,75,29),true);
            badge.setPadding(dp(8),dp(5),dp(8),dp(5));
            badge.setBackground(shape(Color.rgb(242,234,212),0,20));
            LinearLayout.LayoutParams badgeLp=lp(-2,-2);badgeLp.topMargin=dp(7);
            item.addView(badge,badgeLp);
            item.addView(text(category+" · "+b.optString("source"),11,Color.DKGRAY,false));
            shown++;
        }
        countText.setText(shown+" kayıt gösteriliyor");
        if(shown==0)brandList.addView(text("Eşleşme bulunamadı.",13,Color.DKGRAY,false));
    }

    private JSONArray findBrands(String brand) {
        JSONArray found=new JSONArray();
        if(brand==null||brand.trim().isEmpty())return found;
        String[] parts=brand.split("[,;/|]");
        for(String part:parts){
            String n=norm(part);
            if(n.isEmpty())continue;
            for(JSONObject b:brands){
                boolean matched=n.equals(norm(b.optString("name")));
                JSONArray aliases=b.optJSONArray("aliases");
                if(aliases!=null)for(int i=0;i<aliases.length();i++){
                    String alias=norm(aliases.optString(i));
                    if(!alias.isEmpty()&&(n.equals(alias)||n.contains(alias)||alias.contains(n)))matched=true;
                }
                if(matched){
                    boolean already=false;
                    for(int j=0;j<found.length();j++){
                        JSONObject x=found.optJSONObject(j);
                        if(x!=null&&x.optString("name").equals(b.optString("name")))already=true;
                    }
                    if(!already)found.put(b);
                }
            }
        }
        return found;
    }

    private void lookupBarcode(String rawCode) {
        String code=rawCode==null?"":rawCode.replaceAll("\\D","");
        if(code.length()<8||code.length()>14){showResult("Geçerli bir barkod numarası girin.");return;}
        barcodeInput.setText(code);
        showResult("Ürün bilgisi sorgulanıyor…");
        executor.execute(()->{
            HttpURLConnection c=null;
            try{
                URL url=new URL("https://world.openfoodfacts.org/api/v3.6/product/"+code+".json?fields=product_name,product_name_tr,brands,quantity,image_front_url");
                c=(HttpURLConnection)url.openConnection();c.setConnectTimeout(12000);c.setReadTimeout(12000);
                c.setRequestProperty("User-Agent","BoykotDedektifi/1.6 (ehlibeyt.genclikmerkezi@gmail.com)");
                JSONObject data=new JSONObject(readStream(c.getInputStream()));
                runOnUiThread(()->{
                    if(data.optInt("status")!=1){showResult("Bu barkod Open Food Facts kayıtlarında bulunamadı. Marka adını ayrıca arayabilirsiniz.");return;}
                    JSONObject p=data.optJSONObject("product");
                    String name=p==null?"Ürün adı yok":p.optString("product_name_tr",p.optString("product_name","Ürün adı bulunamadı"));
                    String brand=p==null?"":p.optString("brands","");
                    JSONArray matches=findBrands(brand);
                    String msg="Ürün: "+name+"\nMarka: "+(brand.isEmpty()?"Belirtilmemiş":brand)+"\nBarkod: "+code+"\n";
                    if(matches.length()>0){msg+="Kaynak eşleşmeleri:\n";for(int i=0;i<matches.length();i++){JSONObject match=matches.optJSONObject(i);if(match!=null)msg+="• "+match.optString("name")+" — "+match.optString("status")+"\nKaynak: "+match.optString("source")+"\n";}}
                    else msg+="Bu kaynak kaydında marka eşleşmesi yok. Bu, markanın kesin olarak boykot dışı olduğu anlamına gelmez.";
                    showResult(msg);
                });
            }catch(Exception e){runOnUiThread(()->showResult("Ürün servisine ulaşılamadı. İnternet bağlantısını kontrol edin veya marka adını arayın."));}
            finally{if(c!=null)c.disconnect();}
        });
    }

    private void searchOnlineProducts(String term) {
        if(term==null||term.trim().length()<2){showResult("Arama için en az 2 harf yazın.");return;}
        showResult("Open Food Facts ürün veritabanında aranıyor…");
        executor.execute(()->{
            HttpURLConnection c=null;
            try{
                String q=java.net.URLEncoder.encode(term.trim(),"UTF-8");
                URL url=new URL("https://world.openfoodfacts.org/cgi/search.pl?search_terms="+q+"&search_simple=1&action=process&json=1&page_size=25&fields=product_name,product_name_tr,brands,code,quantity");
                c=(HttpURLConnection)url.openConnection();c.setConnectTimeout(15000);c.setReadTimeout(15000);
                c.setRequestProperty("User-Agent","BoykotDedektifi/1.7 (ehlibeyt.genclikmerkezi@gmail.com)");
                JSONObject data=new JSONObject(readStream(c.getInputStream()));
                JSONArray products=data.optJSONArray("products");
                StringBuilder out=new StringBuilder("Open Food Facts • ");
                out.append(products==null?0:products.length()).append(" ürün sonucu\\n\\n");
                int n=0;
                if(products!=null)for(int i=0;i<products.length()&&n<25;i++){
                    JSONObject p=products.optJSONObject(i);if(p==null)continue;
                    String name=p.optString("product_name_tr",p.optString("product_name","")).trim();
                    String brand=p.optString("brands","").trim();String code=p.optString("code","");
                    if(name.isEmpty()&&brand.isEmpty())continue;
                    JSONArray matches=findBrands(brand);
                    out.append("• ").append(name.isEmpty()?"Ürün adı girilmemiş":name).append("\\n");
                    out.append("Marka: ").append(brand.isEmpty()?"Belirtilmemiş":brand).append("\\n");
                    if(matches.length()>0){
                        JSONObject match=matches.optJSONObject(0);
                        out.append("Kaynak listesi: ").append(match.optString("status")).append(" (").append(match.optString("name")).append(")\\n");
                    } else out.append("Kaynak listesinde doğrudan eşleşme yok; bu kesin boykot dışı demek değildir.\\n");
                    if(!code.isEmpty())out.append("Barkod: ").append(code).append("\\n");
                    out.append("\\n");n++;
                }
                final String message=products==null||products.length()==0?"Bu aramada ürün bulunamadı. Farklı yazım deneyin.":out.toString();
                runOnUiThread(()->showResult(message));
            }catch(Exception e){runOnUiThread(()->showResult("Ürün kataloğuna bağlanılamadı. İnternet bağlantısını kontrol edin."));}
            finally{if(c!=null)c.disconnect();}
        });
    }

    private void showResult(String message) {
        resultText.setText(message);
        resultText.setVisibility(View.VISIBLE);
    }

    private void requestScanner() {
        if(checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED){launchScanner();}
        else{scannerPending=true;requestPermissions(new String[]{Manifest.permission.CAMERA},CAMERA_PERMISSION_REQUEST);}
    }

    private void launchScanner() {
        try{
            IntentIntegrator scan=new IntentIntegrator(this);
            scan.setCaptureActivity(CaptureActivity.class);
            scan.setDesiredBarcodeFormats(IntentIntegrator.ALL_CODE_TYPES);
            scan.setPrompt("Ürün barkodunu kameraya gösterin");
            scan.setCameraId(0);scan.setBeepEnabled(false);scan.setBarcodeImageEnabled(false);scan.setOrientationLocked(false);
            scan.initiateScan();
        }catch(Exception e){Toast.makeText(this,"Tarayıcı başlatılamadı: "+e.getClass().getSimpleName(),Toast.LENGTH_LONG).show();}
    }

    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==CAMERA_PERMISSION_REQUEST){
            boolean granted=grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED;
            scannerPending=false;
            if(granted)launchScanner();
            else Toast.makeText(this,"Barkod taramak için kamera izni gereklidir.",Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        IntentResult result=IntentIntegrator.parseActivityResult(requestCode,resultCode,data);
        if(result!=null&&result.getContents()!=null)lookupBarcode(result.getContents());
    }

    @Override protected void onDestroy(){executor.shutdownNow();super.onDestroy();}
}
