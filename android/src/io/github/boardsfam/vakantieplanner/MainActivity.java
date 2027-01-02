package io.github.boardsfam.vakantieplanner;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.CalendarContract;
import android.util.Base64;
import android.view.View;
import android.view.WindowManager;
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
import org.json.JSONObject;

/** Toont de online vakantieplanner; die bewaart zichzelf voor gebruik zonder internet. */
public class MainActivity extends Activity {
    private static final String HOST = "boards-fam.github.io", PATH = "/klusjes/vakantie/", START = "https://" + HOST + PATH;
    private static final int PICK = 1, SAVE = 2, ASK = 3;
    /** hoe vaak het weergavedeel stopte zonder dat de planner in beeld kwam */
    private static int gone;
    private WebView web;
    private ValueCallback<Uri[]> picking;
    private File saving;
    private String script, shared;
    private boolean loaded;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        wipe(Files.dir(this));
        script = asset("app.js");
        if (state == null) take(getIntent());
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
            @Override public void onPageFinished(WebView v, String url) { if (ours(Uri.parse(url))) { gone = 0; loaded = true; v.evaluateJavascript(script, null); deliver(); } }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (r.isForMainFrame()) v.loadDataWithBaseURL(null, asset("offline.html"), "text/html", "utf-8", null);
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> done, FileChooserParams p) { return choose(done, p); }
        });
        web.loadUrl(START);
    }

    /** Een plek die vanuit Google Maps is gedeeld, doorgeven zodra de planner er staat. */
    private void take(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction()) || (i.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return;
        String text = i.getStringExtra(Intent.EXTRA_TEXT), name = i.getStringExtra(Intent.EXTRA_SUBJECT);
        if (text == null) return;
        boolean bare = text.trim().startsWith("http");
        shared = bare && name != null ? name + "\n" + text : text;
        if (shared.length() > 4000) shared = shared.substring(0, 4000);
    }

    private void deliver() {
        if (shared == null || !loaded || web == null) return;
        web.evaluateJavascript("window.__share&&__share(" + JSONObject.quote(shared) + ")", null);
        shared = null;
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); take(i); deliver(); }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (code == ASK && r.length > 0 && r[0] != PackageManager.PERMISSION_GRANTED) say("Meldingen staan uit. Zet ze aan bij de instellingen van je telefoon, onder Apps en Vakanties.");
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
        web.evaluateJavascript("(()=>{const d=[...document.querySelectorAll('dialog[open]')].pop();if(d&&d.id==='lock')return 0;if(d){d.close();return 1}return location.hash.length>2?2:0})()", r -> {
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

        @JavascriptInterface public void plan(String json) { Notify.plan(getApplicationContext(), json); }

        @JavascriptInterface public void askNotify() {
            runOnUiThread(() -> { if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, ASK); });
        }

        /** Met een pincode geen voorbeeld van het scherm bij de recente apps. */
        @JavascriptInterface public void secure(boolean on) {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!on);
                else if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            });
        }

        /** Eerst het nieuwe icoon aan, dan pas de andere uit: er is altijd een ingang. */
        @JavascriptInterface public void icon(String name) {
            String[] all = getResources().getStringArray(R.array.iconen);
            if (!java.util.Arrays.asList(all).contains(name)) return;
            runOnUiThread(() -> {
                PackageManager m = getPackageManager();
                m.setComponentEnabledSetting(alias(name), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
                for (String n : all) if (!n.equals(name)) m.setComponentEnabledSetting(alias(n), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
            });
        }

        private ComponentName alias(String n) { return new ComponentName(getPackageName(), "io.github.boardsfam.vakantieplanner.Icoon_" + n); }

        @JavascriptInterface public void shortcut(String name, String png) {
            try {
                byte[] b = Base64.decode(png, Base64.DEFAULT);
                Bitmap p = BitmapFactory.decodeByteArray(b, 0, b.length);
                ShortcutManager m = getSystemService(ShortcutManager.class);
                if (p == null || !m.isRequestPinShortcutSupported()) throw new Exception();
                m.requestPinShortcut(new ShortcutInfo.Builder(MainActivity.this, UUID.randomUUID().toString()).setShortLabel(name.trim().isEmpty() ? "Vakanties" : name).setIcon(Icon.createWithAdaptiveBitmap(p))
                    .setIntent(new Intent(Intent.ACTION_VIEW, null, MainActivity.this, MainActivity.class)).build(), null);
            } catch (Exception e) { runOnUiThread(() -> say("Een snelkoppeling maken is niet gelukt.")); }
        }

        /** Begin en eind zijn hele dagen in UTC, zoals de agenda het wil. */
        @JavascriptInterface public void event(String title, double begin, double end, String place) {
            Intent i = new Intent(Intent.ACTION_INSERT).setDataAndType(CalendarContract.Events.CONTENT_URI, "vnd.android.cursor.dir/event").putExtra(CalendarContract.Events.TITLE, title).putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, (long) begin).putExtra(CalendarContract.EXTRA_EVENT_END_TIME, (long) end);
            if (!place.isEmpty()) i.putExtra(CalendarContract.Events.EVENT_LOCATION, place);
            runOnUiThread(() -> open(i, "Er is geen agenda-app gevonden."));
        }

        @JavascriptInterface public void resolve(String id, String link) {
            new Thread(() -> {
                String to = Maps.follow(link);
                runOnUiThread(() -> { if (web != null) web.evaluateJavascript("window.__resolved&&__resolved(" + JSONObject.quote(id) + "," + JSONObject.quote(to) + ")", null); });
            }).start();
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
