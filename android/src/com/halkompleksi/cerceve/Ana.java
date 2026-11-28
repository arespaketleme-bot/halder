package com.halkompleksi.cerceve;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.webkit.*;
import android.widget.Toast;
import java.io.*;
import java.util.ArrayList;

public class Ana extends Activity {
  private WebView web;
  private ValueCallback<Uri[]> secimCb;
  private final ArrayList<Uri> gelenler = new ArrayList<>();
  private File yaziliyor; private FileOutputStream yazici;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    web = new WebView(this);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setMediaPlaybackRequiresUserGesture(false);
    s.setAllowFileAccess(true);
    web.addJavascriptInterface(new Kopru(), "Android");
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView w, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (secimCb != null) secimCb.onReceiveValue(null);
        secimCb = cb;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE);
        String[] t = p.getAcceptTypes();
        i.setType(t.length > 0 && t[0].length() > 0 ? t[0] : "*/*");
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE);
        startActivityForResult(Intent.createChooser(i, "Seç"), 1);
        return true;
      }
    });
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
        if (url.startsWith("http")) { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); return true; }
        return false;
      }
    });
    setContentView(web);
    gelenIsle(getIntent());
    web.loadUrl("file:///android_asset/cerceve.html");
  }

  @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); gelenIsle(i); web.evaluateJavascript("window.gelenVideolar&&gelenVideolar()", null); }

  // Galeriden "Paylaş → Hal Kompleksi" ile gelen videolar
  private void gelenIsle(Intent i) {
    if (i == null) return;
    if (Intent.ACTION_SEND.equals(i.getAction())) { Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM); if (u != null) gelenler.add(u); }
    else if (Intent.ACTION_SEND_MULTIPLE.equals(i.getAction())) { ArrayList<Uri> l = i.getParcelableArrayListExtra(Intent.EXTRA_STREAM); if (l != null) gelenler.addAll(l); }
  }

  @Override protected void onActivityResult(int req, int res, Intent d) {
    if (req != 1 || secimCb == null) return;
    Uri[] sonuc = null;
    if (res == RESULT_OK && d != null) {
      if (d.getClipData() != null) {
        sonuc = new Uri[d.getClipData().getItemCount()];
        for (int k = 0; k < sonuc.length; k++) sonuc[k] = d.getClipData().getItemAt(k).getUri();
      } else if (d.getData() != null) sonuc = new Uri[]{ d.getData() };
    }
    secimCb.onReceiveValue(sonuc); secimCb = null;
  }

  @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }

  class Kopru {
    @JavascriptInterface public boolean var() { return true; }

    // Gelen videoyu base64 parçalar halinde sayfaya verir
    @JavascriptInterface public int gelenSayisi() { return gelenler.size(); }
    @JavascriptInterface public String gelenOku(int n) {
      try (InputStream in = getContentResolver().openInputStream(gelenler.get(n))) {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] buf = new byte[65536]; int r;
        while ((r = in.read(buf)) > 0) o.write(buf, 0, r);
        return Base64.encodeToString(o.toByteArray(), Base64.NO_WRAP);
      } catch (Exception e) { return ""; }
    }
    @JavascriptInterface public String gelenTur(int n) { String t = getContentResolver().getType(gelenler.get(n)); return t == null ? "video/mp4" : t; }
    @JavascriptInterface public void gelenTemizle() { gelenler.clear(); }

    @JavascriptInterface public void basla(String ad) throws IOException {
      File dizin = new File(getCacheDir(), "cikti"); dizin.mkdirs();
      yaziliyor = new File(dizin, ad.replaceAll("[^\\w.-]", "_")); yazici = new FileOutputStream(yaziliyor);
    }
    @JavascriptInterface public void parca(String b64) throws IOException { yazici.write(Base64.decode(b64, Base64.DEFAULT)); }
    @JavascriptInterface public void bitir(final String islem, final String tur) throws IOException {
      yazici.close();
      runOnUiThread(new Runnable() { public void run() { if ("paylas".equals(islem)) paylas(tur); else kaydet(tur); } });
    }
  }

  private void paylas(String tur) {
    Uri u = Uri.parse("content://com.halkompleksi.cerceve.dosya/" + yaziliyor.getName());
    Intent i = new Intent(Intent.ACTION_SEND).setType(tur).putExtra(Intent.EXTRA_STREAM, u)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    startActivity(Intent.createChooser(i, "Facebook'ta paylaş"));
  }

  private void kaydet(String tur) {
    try {
      OutputStream o; String yer;
      if (Build.VERSION.SDK_INT >= 29) {
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, yaziliyor.getName());
        v.put(MediaStore.MediaColumns.MIME_TYPE, tur);
        v.put("relative_path", "Movies/HalKompleksi");
        Uri u = getContentResolver().insert(Uri.parse("content://media/external/video/media"), v);
        o = getContentResolver().openOutputStream(u); yer = "Galeri › HalKompleksi";
      } else {
        File d = new File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), yaziliyor.getName());
        o = new FileOutputStream(d); yer = d.getPath();
      }
      try (InputStream in = new FileInputStream(yaziliyor)) { byte[] b = new byte[65536]; int r; while ((r = in.read(b)) > 0) o.write(b, 0, r); }
      o.close();
      Toast.makeText(this, "Kaydedildi: " + yer, Toast.LENGTH_LONG).show();
    } catch (Exception e) { Toast.makeText(this, "Kaydedilemedi: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
  }
}
