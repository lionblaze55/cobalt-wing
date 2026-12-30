package io.github.lionblaze55.cobaltwing.android;

import io.github.lionblaze55.cobaltwing.game.Update;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Finds the latest release on GitHub and downloads its APK. Blocking: call it off the main thread. */
final class Releases {
    static final String LATEST = "https://api.github.com/repos/lionblaze55/cobalt-wing/releases/latest";

    private final String latest;
    private String apkUrl;
    private long apkSize;

    Releases(String latestUrl) {
        latest = latestUrl;
    }

    /** Sets u to AVAILABLE if there is a release newer than installed, otherwise to CURRENT. */
    void check(String installed, Update u) throws IOException {
        try {
            JSONObject r = new JSONObject(text(latest));
            String version = r.getString("tag_name").replaceFirst("^v", "");
            JSONArray assets = r.getJSONArray("assets");
            for (int i = 0; i < assets.length() && Update.isNewer(version, installed); i++) {
                JSONObject a = assets.getJSONObject(i);
                if (!a.getString("name").endsWith(".apk")) {
                    continue;
                }
                apkUrl = a.getString("browser_download_url");
                apkSize = a.optLong("size");
                u.version = version;
                u.notes = Update.cleanNotes(r.optString("body"));
                u.state = Update.State.AVAILABLE;
                return;
            }
            u.state = Update.State.CURRENT;
        } catch (JSONException e) {
            throw new IOException("GitHub's answer could not be read", e);
        }
    }

    /** Downloads the APK that check() found and compares it with the checksum published next to it. */
    void download(File to, Update u) throws IOException {
        MessageDigest sha;
        try {
            sha = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IOException(e);
        }
        HttpURLConnection c = open(apkUrl);
        try (InputStream in = c.getInputStream();
                OutputStream out = new FileOutputStream(to)) {
            long total = c.getContentLengthLong() > 0 ? c.getContentLengthLong() : apkSize, done = 0;
            byte[] buf = new byte[32 * 1024];
            for (int n; (n = in.read(buf)) >= 0; ) {
                out.write(buf, 0, n);
                sha.update(buf, 0, n);
                done += n;
                if (total > 0) {
                    u.progress = Math.min(1, done / (float) total);
                }
            }
        } finally {
            c.disconnect();
        }
        StringBuilder got = new StringBuilder();
        for (byte b : sha.digest()) {
            got.append(String.format("%02x", b));
        }
        if (!text(apkUrl + ".sha256").trim().split("\\s+")[0].equals(got.toString())) {
            to.delete();
            throw new IOException("The download does not match its checksum");
        }
    }

    private static String text(String url) throws IOException {
        HttpURLConnection c = open(url);
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int n; (n = in.read(buf)) >= 0; ) {
                out.write(buf, 0, n);
            }
            return out.toString("UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "CobaltWing (github.com/lionblaze55/cobalt-wing)");
        if (c.getResponseCode() / 100 != 2) {
            int code = c.getResponseCode();
            c.disconnect();
            throw new IOException("HTTP " + code);
        }
        return c;
    }
}
