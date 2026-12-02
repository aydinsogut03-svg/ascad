package com.aydinsogut.ascad;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import androidx.webkit.WebViewAssetLoader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

public class MainActivity extends Activity {
  private WebView web;
  private ValueCallback<Uri[]> fileCb;
  private static final int PICK = 7;
  private static final String HOOK =
    "(function(){if(window.__apkHook)return;window.__apkHook=1;var c=HTMLAnchorElement.prototype.click;" +
    "HTMLAnchorElement.prototype.click=function(){var h=this.href||'',n=this.download||'ascad';" +
    "if(n&&(h.indexOf('blob:')==0||h.indexOf('data:')==0)){fetch(h).then(function(r){return r.blob()}).then(function(b){" +
    "var fr=new FileReader();fr.onload=function(){var s=String(fr.result);AscadApk.save(n,b.type||'application/octet-stream',s.substring(s.indexOf(',')+1))};fr.readAsDataURL(b)});return;}" +
    "return c.apply(this,arguments)};})();";

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    getWindow().setStatusBarColor(Color.parseColor("#f7f5f0"));
    if (Build.VERSION.SDK_INT >= 23) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
    web = new WebView(this);
    setContentView(web);
    WebSettings s = web.getSettings();
    s.setJavaScriptEnabled(true);
    s.setDomStorageEnabled(true);
    s.setDatabaseEnabled(true);
    s.setAllowFileAccess(true);
    s.setMediaPlaybackRequiresUserGesture(false);
    s.setLoadWithOverviewMode(true);
    s.setUseWideViewPort(true);
    s.setSupportZoom(false);
    s.setTextZoom(100);
    final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
    web.addJavascriptInterface(new Bridge(), "AscadApk");
    web.setWebViewClient(new WebViewClient() {
      @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return loader.shouldInterceptRequest(r.getUrl()); }
      @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
        Uri u = r.getUrl();
        if ("appassets.androidplatform.net".equals(u.getHost())) return false;
        try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception e) {}
        return true;
      }
      @Override public void onPageStarted(WebView v, String url, android.graphics.Bitmap f) { v.evaluateJavascript(HOOK, null); }
      @Override public void onPageFinished(WebView v, String url) { v.evaluateJavascript(HOOK, null); }
    });
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
        if (fileCb != null) fileCb.onReceiveValue(null);
        fileCb = cb;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        String[] t = p.getAcceptTypes();
        i.setType(t != null && t.length > 0 && t[0].startsWith("image") ? "image/*" : "*/*");
        try { startActivityForResult(Intent.createChooser(i, "Dosya seç"), PICK); } catch (Exception e) { fileCb = null; return false; }
        return true;
      }
    });
    if (b == null) web.loadUrl("https://appassets.androidplatform.net/assets/index.html");
    else web.restoreState(b);
  }

  @Override protected void onSaveInstanceState(Bundle o) { super.onSaveInstanceState(o); web.saveState(o); }

  @Override protected void onActivityResult(int req, int res, Intent data) {
    if (req == PICK && fileCb != null) {
      Uri[] r = null;
      if (res == RESULT_OK && data != null) {
        if (data.getClipData() != null) { int n = data.getClipData().getItemCount(); r = new Uri[n]; for (int k = 0; k < n; k++) r[k] = data.getClipData().getItemAt(k).getUri(); }
        else if (data.getData() != null) r = new Uri[]{ data.getData() };
      }
      fileCb.onReceiveValue(r); fileCb = null;
    } else super.onActivityResult(req, res, data);
  }

  @Override public void onBackPressed() {
    web.evaluateJavascript("(function(){try{var s=window.__cad&&window.__cad.state();if(s&&(s.sel||s.edit)){window.dispatchEvent(new KeyboardEvent('keydown',{key:'Escape',bubbles:true}));return 1}}catch(x){}return 0})()",
      v -> { if (!"1".equals(v)) moveTaskToBack(true); });
  }

  class Bridge {
    @JavascriptInterface public void save(final String name, final String mime, final String b64) {
      try {
        byte[] data = Base64.decode(b64, Base64.DEFAULT);
        OutputStream os;
        if (Build.VERSION.SDK_INT >= 29) {
          ContentValues cv = new ContentValues();
          cv.put(MediaStore.Downloads.DISPLAY_NAME, name);
          cv.put(MediaStore.Downloads.MIME_TYPE, mime);
          cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ascad");
          Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
          os = getContentResolver().openOutputStream(u);
        } else {
          File d = new File(getExternalFilesDir(null), "ascad"); d.mkdirs();
          os = new FileOutputStream(new File(d, name));
        }
        os.write(data); os.close();
        runOnUiThread(() -> Toast.makeText(MainActivity.this, "İndirilenler/ascad klasörüne kaydedildi: " + name, Toast.LENGTH_LONG).show());
      } catch (Exception e) {
        runOnUiThread(() -> Toast.makeText(MainActivity.this, "Kaydedilemedi: " + e.getMessage(), Toast.LENGTH_LONG).show());
      }
    }
  }
}
