package com.bhuvan.vtuhelper;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Checks GitHub Releases for a newer version.json and installs the new APK. */
final class Updater {

    // >>> SET THIS to "your-github-username/your-repo-name" (the repo must be public) <<<
    static final String REPO = "Bhuvan-A-R/vtu-internyet-helper";

    private static final long SNOOZE_MS = 6L * 60 * 60 * 1000; // "Later" hides the prompt for 6 hours

    private Updater() { }

    static String versionName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    static void check(final Activity act, final boolean manual) {
        if (REPO.startsWith("YOUR_")) {
            if (manual) toast(act, "Updates are not set up yet (set REPO in Updater.java).");
            return;
        }
        final SharedPreferences prefs = act.getSharedPreferences("helper", Context.MODE_PRIVATE);
        if (!manual && System.currentTimeMillis() < prefs.getLong("updateSnooze", 0)) return;

        new Thread(() -> {
            try {
                String url = "https://github.com/" + REPO + "/releases/latest/download/version.json";
                JSONObject o = new JSONObject(httpText(url));
                final int code = o.getInt("versionCode");
                final String name = o.getString("versionName");
                final String apk = o.getString("apkUrl");
                final String notes = o.optString("notes", "");
                // only ever download from this repo
                if (!apk.startsWith("https://github.com/" + REPO + "/")) throw new Exception("bad link");
                long cur = act.getPackageManager().getPackageInfo(act.getPackageName(), 0).getLongVersionCode();
                if (code > cur) {
                    act.runOnUiThread(() -> prompt(act, name, notes, apk, prefs));
                } else if (manual) {
                    toast(act, "You are on the latest version (v" + versionName(act) + ").");
                }
            } catch (Exception e) {
                if (manual) toast(act, "Update check failed. Check your internet connection.");
            }
        }).start();
    }

    private static void prompt(final Activity act, String name, String notes,
                               final String apk, final SharedPreferences prefs) {
        if (act.isFinishing()) return;
        String body = (notes == null || notes.isEmpty() ? "A new version is ready." : notes)
                + "\n\nInstalled: v" + versionName(act);
        new AlertDialog.Builder(act)
                .setTitle("Update available: v" + name)
                .setMessage(body)
                .setPositiveButton("Update", (d, w) -> download(act, apk))
                .setNegativeButton("Later", (d, w) -> prefs.edit()
                        .putLong("updateSnooze", System.currentTimeMillis() + SNOOZE_MS).apply())
                .show();
    }

    private static void download(final Activity act, final String apk) {
        if (!act.getPackageManager().canRequestPackageInstalls()) {
            toast(act, "Allow \"Install unknown apps\" for this app, then tap Update again.");
            Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + act.getPackageName()));
            act.startActivity(i);
            return;
        }
        final TextView tv = new TextView(act);
        tv.setPadding(48, 32, 48, 16);
        tv.setText("Downloading... 0%");
        final AlertDialog dlg = new AlertDialog.Builder(act)
                .setTitle("Updating").setView(tv).setCancelable(false).create();
        dlg.show();

        new Thread(() -> {
            try {
                File dir = new File(act.getCacheDir(), "updates");
                dir.mkdirs();
                final File f = new File(dir, "update.apk");
                HttpURLConnection c = open(apk);
                if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
                int total = c.getContentLength();
                try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(f)) {
                    byte[] buf = new byte[32768];
                    int n;
                    long got = 0;
                    int last = -1;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        got += n;
                        if (total > 0) {
                            final int p = (int) (got * 100 / total);
                            if (p != last) {
                                last = p;
                                act.runOnUiThread(() -> tv.setText("Downloading... " + p + "%"));
                            }
                        }
                    }
                }
                act.runOnUiThread(() -> { dlg.dismiss(); install(act, f); });
            } catch (Exception e) {
                final String m = String.valueOf(e.getMessage());
                act.runOnUiThread(() -> {
                    dlg.dismiss();
                    Toast.makeText(act, "Download failed: " + m, Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private static void install(Activity act, File f) {
        try {
            Uri uri = FileProvider.getUriForFile(act, act.getPackageName() + ".fileprovider", f);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(act, "Could not open installer: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private static HttpURLConnection open(String u) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(u).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(20000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "VTUInternyetHelper");
        return c;
    }

    private static String httpText(String u) throws Exception {
        HttpURLConnection c = open(u);
        if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        }
    }

    private static void toast(final Activity act, final String m) {
        act.runOnUiThread(() -> Toast.makeText(act, m, Toast.LENGTH_LONG).show());
    }
}
