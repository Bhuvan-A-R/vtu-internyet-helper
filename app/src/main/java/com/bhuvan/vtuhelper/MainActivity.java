package com.bhuvan.vtuhelper;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.util.Base64;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {

    private static final String HOST = "vtu.internyet.in";
    private static final String HOME = "https://vtu.internyet.in/";
    private static final String STIPEND = "https://vtu.internyet.in/internships?internshipType=Stipend";
    private static final String CREDIT_URL = "https://bhuvanar.vercel.app/";
    private static final String XLSX_MIME =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static final int GREEN_D = 0xFF0C5424;
    private static final int GREEN = 0xFF249C3C;
    private static final int SAFFRON = 0xFFE46C24;
    private static final int INK = 0xFF14201A;
    private static final int BG = 0xFFF6F8F5;

    private SharedPreferences prefs;
    private LinearLayout page;
    private FrameLayout center;
    private WebView web;
    private WebView popup;
    private WebView settings;
    private FrameLayout popupOverlay;
    private volatile String currentUrl = HOME;

    // cached assets
    private String shimJs, xlsxJs, contentJs, iconB64;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = getSharedPreferences("helper", MODE_PRIVATE);

        getWindow().setStatusBarColor(GREEN_D);
        getWindow().setNavigationBarColor(Color.WHITE);

        page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(BG);

        page.addView(buildHeader(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        center = new FrameLayout(this);
        page.addView(center, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        page.addView(buildFooter(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        buildWebsite();
        setContentView(page);
        web.loadUrl(startUrl());
        Updater.check(this, false);
        if (isFirstRun()) showSettings();
    }

    private boolean isFirstRun() {
        try {
            JSONObject st = new JSONObject(prefs.getString("store", "{}"));
            return !st.has("firstRunDone") && st.optString("email", "").isEmpty();
        } catch (Exception e) {
            return false;
        }
    }

    private String startUrl() {
        try {
            JSONObject st = new JSONObject(prefs.getString("store", "{}"));
            if ("stipend".equals(st.optString("startPage", "home"))) return STIPEND;
        } catch (Exception ignored) { }
        return HOME;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    /* ---------------- always-visible header ---------------- */

    private ImageView iconButton(int res, String desc, View.OnClickListener l) {
        ImageView iv = new ImageView(this);
        iv.setImageResource(res);
        iv.setContentDescription(desc);
        iv.setScaleType(ImageView.ScaleType.CENTER);
        TypedValue tv = new TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)) {
            iv.setBackgroundResource(tv.resourceId);
        }
        iv.setOnClickListener(l);
        return iv;
    }

    private View buildHeader() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        LinearLayout tri = new LinearLayout(this);
        int[] cols = {SAFFRON, Color.WHITE, GREEN};
        for (int c : cols) {
            View stripe = new View(this);
            stripe.setBackgroundColor(c);
            tri.addView(stripe, new LinearLayout.LayoutParams(0, dp(4), 1f));
        }
        box.addView(tri, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(4)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(GREEN_D);
        row.setPadding(dp(6), dp(6), dp(6), dp(6));

        // left: back, home, reload
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.HORIZONTAL);
        left.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        left.addView(iconButton(R.drawable.ic_back, "Back", v -> goBackOrClose()),
                new LinearLayout.LayoutParams(dp(44), dp(44)));
        left.addView(iconButton(R.drawable.ic_home, "Home", v -> { closeOverlays(); web.loadUrl(HOME); }),
                new LinearLayout.LayoutParams(dp(44), dp(44)));
        left.addView(iconButton(R.drawable.ic_reload, "Reload", v -> { closeOverlays(); web.reload(); }),
                new LinearLayout.LayoutParams(dp(44), dp(44)));
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        // centre: VTU logo (tap = Helper panel with the Excel export)
        ImageView logo = new ImageView(this);
        try (InputStream in = getAssets().open("icons/icon128.png")) {
            Bitmap bmp = BitmapFactory.decodeStream(in);
            logo.setImageBitmap(bmp);
        } catch (Exception ignored) { }
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(Color.WHITE);
        ring.setStroke(dp(2), SAFFRON);
        logo.setBackground(ring);
        logo.setClipToOutline(true);
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        logo.setContentDescription("Helper");
        logo.setOnClickListener(v -> showPopup());
        row.addView(logo, new LinearLayout.LayoutParams(dp(46), dp(46)));

        // right: settings
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.HORIZONTAL);
        right.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        right.addView(iconButton(R.drawable.ic_settings, "Settings", v -> showSettings()),
                new LinearLayout.LayoutParams(dp(44), dp(44)));
        row.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        box.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    /* ---------------- always-visible footer: one line ---------------- */

    private View buildFooter() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.WHITE);

        View line = new View(this);
        line.setBackgroundColor(0xFFE2E8E4);
        box.addView(line, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        TextView credit = new TextView(this);
        SpannableString sp = new SpannableString("Made with \u2764 by Bhuvan A R");
        int h = sp.toString().indexOf('\u2764');
        sp.setSpan(new ForegroundColorSpan(0xFFE0245E), h, h + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int b = sp.toString().indexOf("Bhuvan");
        sp.setSpan(new ForegroundColorSpan(GREEN_D), b, sp.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        credit.setText(sp);
        credit.setTextSize(12);
        credit.setTextColor(0xFF5F6F66);
        credit.setSingleLine(true);
        credit.setGravity(Gravity.CENTER);
        credit.setPadding(0, dp(9), 0, dp(9));
        credit.setOnClickListener(v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(CREDIT_URL))); }
            catch (Exception ignored) { }
        });
        box.addView(credit, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    /* ---------------- website ---------------- */

    private void buildWebsite() {
        web = new WebView(this);
        center.addView(web, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        // Only two narrow methods are exposed to the website: save the xlsx, clear the pending flag.
        web.addJavascriptInterface(new PageBridge(), "AndroidPage");
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri u = request.getUrl();
                if (HOST.equals(u.getHost())) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) { }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                currentUrl = url;
                Uri u = Uri.parse(url);
                if (HOST.equals(u.getHost())) inject();
            }

            @Override
            public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
                currentUrl = url;
            }
        });
    }

    /* ---------------- assets / injection ---------------- */

    private byte[] readBytes(String name) throws Exception {
        try (InputStream in = getAssets().open(name)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }

    private String readText(String name) throws Exception {
        return new String(readBytes(name), StandardCharsets.UTF_8);
    }

    private String storeJson() {
        String s = prefs.getString("store", "{}");
        return s.replace("\u2028", "\\u2028").replace("\u2029", "\\u2029");
    }

    private void pushStoreToPage() {
        web.evaluateJavascript(
                "window.__vtuSetStore&&window.__vtuSetStore(" + storeJson() + ");", null);
    }

    private void inject() {
        try {
            if (shimJs == null) {
                shimJs = readText("page-shim.js");
                xlsxJs = readText("lib/xlsx.full.min.js");
                contentJs = readText("content.js");
                iconB64 = Base64.encodeToString(readBytes("icons/icon128.png"), Base64.NO_WRAP);
            }
            String shim = shimJs.replace("__STORE__", storeJson()).replace("__ICON__", iconB64);
            web.evaluateJavascript(shim, null);
            web.evaluateJavascript("if(!window.__vtuHelperLoaded && !window.XLSX){\n" + xlsxJs + "\n}", null);
            web.evaluateJavascript(
                    "if(!window.__vtuHelperLoaded){\n"
                    + "XLSX.writeFile=function(wb,name){var b=XLSX.write(wb,{bookType:'xlsx',type:'base64'});"
                    + "AndroidPage.saveFile(name,b);};\n"
                    + contentJs + "\n}", null);
        } catch (Exception e) {
            Toast.makeText(this, "Helper failed to load: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /* ---------------- helper popup + settings (inside the centre area) ---------------- */

    private WebView makeLocalWebView() {
        WebView w = new WebView(this);
        w.getSettings().setJavaScriptEnabled(true);
        w.setBackgroundColor(Color.TRANSPARENT);
        w.addJavascriptInterface(new PopupBridge(), "AndroidPopup");
        return w;
    }

    private void showPopup() {
        hideSettings();
        if (popupOverlay == null) {
            popupOverlay = new FrameLayout(this);
            popupOverlay.setBackgroundColor(0x99000000);
            popupOverlay.setClickable(true);
            popupOverlay.setOnClickListener(v -> hidePopup());

            popup = makeLocalWebView();
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            lp.setMargins(dp(12), dp(12), dp(12), dp(12));
            popupOverlay.addView(popup, lp);
            center.addView(popupOverlay, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        popup.loadUrl("file:///android_asset/popup.html");
        popupOverlay.setVisibility(View.VISIBLE);
    }

    private void hidePopup() {
        if (popupOverlay != null) popupOverlay.setVisibility(View.GONE);
    }

    private void showSettings() {
        hidePopup();
        if (settings == null) {
            settings = makeLocalWebView();
            settings.setBackgroundColor(BG);
            center.addView(settings, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        settings.loadUrl("file:///android_asset/settings.html");
        settings.setVisibility(View.VISIBLE);
    }

    private void hideSettings() {
        if (settings != null) settings.setVisibility(View.GONE);
    }

    private boolean overlayOpen() {
        return (popupOverlay != null && popupOverlay.getVisibility() == View.VISIBLE)
                || (settings != null && settings.getVisibility() == View.VISIBLE);
    }

    private void closeOverlays() {
        hidePopup();
        hideSettings();
    }

    private void goBackOrClose() {
        if (overlayOpen()) closeOverlays();
        else if (web.canGoBack()) web.goBack();
    }

    @Override
    public void onBackPressed() {
        if (overlayOpen()) closeOverlays();
        else if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    /* ---------------- store helpers ---------------- */

    private synchronized void mergeStore(JSONObject add) {
        try {
            JSONObject cur = new JSONObject(prefs.getString("store", "{}"));
            java.util.Iterator<String> it = add.keys();
            while (it.hasNext()) {
                String k = it.next();
                cur.put(k, add.get(k));
            }
            prefs.edit().putString("store", cur.toString()).apply();
        } catch (Exception ignored) { }
    }

    private synchronized void removeFromStore(JSONArray keys) {
        try {
            JSONObject cur = new JSONObject(prefs.getString("store", "{}"));
            for (int i = 0; i < keys.length(); i++) cur.remove(keys.getString(i));
            prefs.edit().putString("store", cur.toString()).apply();
        } catch (Exception ignored) { }
    }

    /* ---------------- bridge exposed to the website (minimal) ---------------- */

    private class PageBridge {
        @JavascriptInterface
        public void setPending(boolean v) {
            try { mergeStore(new JSONObject().put("pendingExport", v)); } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void saveFile(String name, String b64) {
            try {
                String safe = (name == null ? "VTU_Internships" : name).replaceAll("[^A-Za-z0-9._-]", "_");
                if (!safe.endsWith(".xlsx")) safe += ".xlsx";
                byte[] data = Base64.decode(b64, Base64.DEFAULT);
                if (data.length == 0 || data.length > 20 * 1024 * 1024) return;

                ContentValues v = new ContentValues();
                v.put(MediaStore.Downloads.DISPLAY_NAME, safe);
                v.put(MediaStore.Downloads.MIME_TYPE, XLSX_MIME);
                v.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                final Uri uri = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (uri == null) throw new Exception("could not create file");
                try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                    os.write(data);
                }
                final String shown = safe;
                runOnUiThread(() -> new AlertDialog.Builder(MainActivity.this)
                        .setTitle("Saved to Downloads")
                        .setMessage(shown)
                        .setPositiveButton("Open", (d, w) -> {
                            Intent i = new Intent(Intent.ACTION_VIEW);
                            i.setDataAndType(uri, XLSX_MIME);
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            try { startActivity(i); }
                            catch (ActivityNotFoundException e) {
                                Toast.makeText(MainActivity.this,
                                        "No app found to open Excel files. Find it in Downloads.",
                                        Toast.LENGTH_LONG).show();
                            }
                        })
                        .setNegativeButton("Close", null)
                        .show());
            } catch (Exception e) {
                final String m = String.valueOf(e.getMessage());
                runOnUiThread(() -> Toast.makeText(MainActivity.this,
                        "Save failed: " + m, Toast.LENGTH_LONG).show());
            }
        }
    }

    /* ---------------- bridge for the local popup / settings UI only ---------------- */

    private class PopupBridge {
        @JavascriptInterface
        public String storageGet() {
            return prefs.getString("store", "{}");
        }

        @JavascriptInterface
        public void storageSet(String json) {
            try { mergeStore(new JSONObject(json)); } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public void removeKeys(String jsonArray) {
            try { removeFromStore(new JSONArray(jsonArray)); } catch (Exception ignored) { }
        }

        @JavascriptInterface
        public String getUrl() {
            return currentUrl;
        }

        @JavascriptInterface
        public void loadUrl(final String url) {
            runOnUiThread(() -> {
                Uri u = Uri.parse(url);
                if ("https".equals(u.getScheme()) && HOST.equals(u.getHost())) web.loadUrl(url);
            });
        }

        @JavascriptInterface
        public void sendToPage(final String msgJson) {
            runOnUiThread(() -> {
                try {
                    new JSONObject(msgJson); // validate
                    web.evaluateJavascript(
                            "window.__vtuSetStore&&window.__vtuSetStore(" + storeJson() + ");"
                            + "window.__vtuDispatch&&window.__vtuDispatch(" + msgJson + ");", null);
                } catch (Exception ignored) { }
            });
        }

        @JavascriptInterface
        public void close() {
            runOnUiThread(MainActivity.this::hidePopup);
        }

        @JavascriptInterface
        public void openSettings() {
            runOnUiThread(MainActivity.this::showSettings);
        }

        @JavascriptInterface
        public String appVersion() {
            return "v" + Updater.versionName(MainActivity.this);
        }

        @JavascriptInterface
        public void checkUpdate() {
            runOnUiThread(() -> Updater.check(MainActivity.this, true));
        }

        @JavascriptInterface
        public void reloadSite() {
            runOnUiThread(() -> { hideSettings(); web.reload(); });
        }

        @JavascriptInterface
        public void closeSettings() {
            runOnUiThread(MainActivity.this::hideSettings);
        }

        @JavascriptInterface
        public void clearSiteData() {
            runOnUiThread(() -> new AlertDialog.Builder(MainActivity.this)
                    .setTitle("Sign out?")
                    .setMessage("This signs you out of VTU Internyet and clears the website's cookies and cache. Your saved settings stay.")
                    .setPositiveButton("Sign out", (d, w) -> {
                        CookieManager.getInstance().removeAllCookies(null);
                        CookieManager.getInstance().flush();
                        WebStorage.getInstance().deleteAllData();
                        web.clearCache(true);
                        closeOverlays();
                        web.loadUrl(HOME);
                        Toast.makeText(MainActivity.this, "Signed out", Toast.LENGTH_SHORT).show();
                    })
                    .setNegativeButton("Cancel", null)
                    .show());
        }
    }
}
