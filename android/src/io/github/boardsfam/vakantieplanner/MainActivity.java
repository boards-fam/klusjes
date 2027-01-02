package io.github.boardsfam.vakantieplanner;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.util.Base64;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Toont de online vakantieplanner; die bewaart zichzelf voor gebruik zonder internet. */
public class MainActivity extends Activity {
    private static final String HOST = "boards-fam.github.io", PATH = "/klusjes/vakantie/", START = "https://" + HOST + PATH;
    private static final int PICK = 1, SAVE = 2;
    /** hoe vaak het weergavedeel stopte zonder dat de planner in beeld kwam */
    private static int gone;
    private WebView web;
    private ValueCallback<Uri[]> picking;
    private File saving;
    private String script;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        wipe(Files.dir(this));
        script = asset("app.js");
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.back));
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        web.addJavascriptInterface(new Bridge(), "AndroidApp");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (ours(r.getUrl())) return false;
                outside(r.getUrl());
                return true;
            }
            /** Android kan het weergavedeel stoppen, bijvoorbeeld bij te weinig geheugen: dan de planner opnieuw openen in plaats van af te sluiten. */
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                if (v != web) return true;
                setContentView(new View(MainActivity.this));
                web.destroy();
                web = null;
                if (++gone < 3) recreate();
                else { gone = 0; say("De planner kan niet worden getoond. Werk 'Android System WebView' en Chrome bij in de Play Store."); finish(); }
                return true;
            }
            @Override public void onPageFinished(WebView v, String url) { if (ours(Uri.parse(url))) { gone = 0; v.evaluateJavascript(script, null); } }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) v.loadDataWithBaseURL(null, asset("offline.html"), "text/html", "utf-8", null);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> done, FileChooserParams p) { return choose(done, p); }
        });
        web.loadUrl(START);
    }

    static boolean ours(Uri u) { return "https".equals(u.getScheme()) && HOST.equals(u.getHost()) && u.getPath() != null && u.getPath().startsWith(PATH); }

    /** Alles buiten de planner opent in de app die erbij hoort: Google Maps, telefoon of browser. */
    private void outside(Uri u) {
        String s = u.getScheme();
        if (!"https".equals(s) && !"http".equals(s) && !"tel".equals(s)) return;
        open(new Intent("tel".equals(s) ? Intent.ACTION_DIAL : Intent.ACTION_VIEW, u), "Er is geen app die dit kan openen.");
    }

    private void open(Intent i, String none) { try { startActivity(i); } catch (ActivityNotFoundException e) { say(none); } }
    private void say(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    private boolean choose(ValueCallback<Uri[]> done, WebChromeClient.FileChooserParams p) {
        if (picking != null) picking.onReceiveValue(null);
        picking = done;
        List<String> types = new ArrayList<>();
        boolean any = false;
        for (String list : p.getAcceptTypes()) for (String t : list.split(",")) {
            t = t.trim();
            if (t.startsWith(".")) any = true; else if (t.contains("/")) types.add(t);
        }
        Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType(!any && types.size() == 1 ? types.get(0) : "*/*");
        if (!any && types.size() > 1) i.putExtra(Intent.EXTRA_MIME_TYPES, types.toArray(new String[0]));
        i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, p.getMode() == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE);
        try { startActivityForResult(i, PICK); return true; }
        catch (ActivityNotFoundException e) { picking = null; say("Er is geen app om bestanden te kiezen."); return false; }
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (code == PICK && picking != null) {
            List<Uri> got = new ArrayList<>();
            if (result == RESULT_OK && data != null) {
                ClipData c = data.getClipData();
                if (c != null) for (int n = 0; n < c.getItemCount(); n++) got.add(c.getItemAt(n).getUri());
                else if (data.getData() != null) got.add(data.getData());
            }
            picking.onReceiveValue(got.isEmpty() ? null : got.toArray(new Uri[0]));
            picking = null;
        } else if (code == SAVE && saving != null) {
            final File from = saving;
            saving = null;
            if (result != RESULT_OK || data == null || data.getData() == null) { say("Niet opgeslagen."); return; }
            final Uri to = data.getData();
            new Thread(() -> {
                String msg = "Opgeslagen.";
                try (InputStream in = new FileInputStream(from); OutputStream out = getContentResolver().openOutputStream(to)) {
                    byte[] b = new byte[65536];
                    for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                }
                catch (Exception e) { msg = "Opslaan is niet gelukt."; }
                final String m = msg;
                runOnUiThread(() -> say(m));
            }).start();
        }
    }

    /** Terug: eerst een open venster sluiten, dan een scherm terug, en vanaf het hoofdscherm de app uit. */
    @Override public void onBackPressed() {
        if (web == null) { finish(); return; }
        web.evaluateJavascript("(()=>{const d=[...document.querySelectorAll('dialog[open]')].pop();if(d){d.close();return 1}return location.hash.length>2?2:0})()", r -> {
            if ("1".equals(r)) return;
            if ("2".equals(r) && web != null && web.canGoBack()) web.goBack(); else moveTaskToBack(true);
        });
    }

    @Override public void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); if (web != null) web.evaluateJavascript("window.__balk&&__balk()", null); }
    @Override protected void onDestroy() { if (web != null) web.destroy(); super.onDestroy(); }

    private String asset(String name) {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return new String(o.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static void wipe(File f) { File[] l = f.listFiles(); if (l != null) for (File x : l) wipe(x); f.delete(); }

    /** Wat de pagina aan de app kan vragen. De pagina geeft een bestand in stukken door. */
    private class Bridge {
        private File file;
        private FileOutputStream out;

        @JavascriptInterface public synchronized boolean begin(String name) {
            try {
                if (out != null) out.close();
                File d = new File(Files.dir(MainActivity.this), UUID.randomUUID().toString());
                if (!d.mkdirs()) return false;
                String clean = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
                if (clean.length() > 100) clean = clean.substring(clean.length() - 100);
                if (clean.replace(".", "").trim().isEmpty()) clean = "document";
                file = new File(d, clean);
                out = new FileOutputStream(file);
                return true;
            } catch (Exception e) { return false; }
        }

        @JavascriptInterface public synchronized boolean part(String b64) {
            try { out.write(Base64.decode(b64, Base64.DEFAULT)); return true; } catch (Exception e) { return false; }
        }

        @JavascriptInterface public synchronized boolean end(String how, String mime) {
            try { out.close(); } catch (Exception e) { return false; }
            out = null;
            final File f = file;
            final String type = mime.matches("[\\w.+-]+/[\\w.+-]+") ? mime : "application/octet-stream";
            runOnUiThread(() -> {
                if (how.equals("save")) {
                    saving = f;
                    try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_TITLE, f.getName()), SAVE); }
                    catch (ActivityNotFoundException e) { saving = null; say("Er is geen app om bestanden op te slaan."); }
                    return;
                }
                Uri u = Files.uri(f, type);
                if (how.equals("share")) {
                    Intent i = new Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    i.setClipData(ClipData.newRawUri(null, u));
                    open(Intent.createChooser(i, null), "Delen is niet gelukt.");
                } else open(new Intent(Intent.ACTION_VIEW).setDataAndType(u, type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Er is geen app die dit bestand kan openen. Installeer bijvoorbeeld een pdf-lezer.");
            });
            return true;
        }

        /** Statusbalk en navigatiebalk in de kleur van de planner. */
        @JavascriptInterface public void bar(String color) {
            if (!color.matches("#[0-9a-fA-F]{6}")) return;
            final int c = Color.parseColor(color);
            runOnUiThread(() -> {
                getWindow().setStatusBarColor(c);
                getWindow().setNavigationBarColor(c);
                if (web != null) web.setBackgroundColor(c);
                int light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                getWindow().getDecorView().setSystemUiVisibility(Color.luminance(c) > 0.18 ? light : 0);
            });
        }
    }
}
