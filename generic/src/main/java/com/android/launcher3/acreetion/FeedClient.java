/*
 * Acreetion Launcher -- feed panel (generic variant, issue #4).
 *
 * Fetches stories from exactly two kinds of places, both chosen by the
 * user in Settings, and nowhere else:
 *
 *   1. Miniflux mode -- the user's own Miniflux server (open source,
 *      Apache-2.0, self-hostable feed reader). API:
 *        GET {instance}/v1/entries?status=unread&order=published_at
 *            &direction=desc&limit=30
 *        Header: X-Auth-Token: <user's API key>
 *      The API key lives only in this app's private preferences on the
 *      phone. The user's Miniflux password is never asked for or used.
 *
 *   2. RSS mode -- the feed URLs the user listed, fetched directly from
 *      those sites and parsed on the phone (see RssParser).
 *
 * There is no analytics, no third-party endpoint, and no Google
 * involvement of any kind. All calls are HTTPS (cleartext is blocked
 * by the platform default for this app's targetSdk).
 */
package com.android.launcher3.acreetion;

import android.content.Context;
import android.content.SharedPreferences;

import com.android.launcher3.LauncherPrefs;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Scanner;

public class FeedClient {

    public static final String PROVIDER_MINIFLUX = "miniflux";
    public static final String PROVIDER_RSS = "rss";

    public static class Config {
        public String provider = PROVIDER_RSS;
        public String minifluxUrl = "";
        public String minifluxToken = "";
        public List<String> rssUrls = new ArrayList<>();
        public int refreshMinutes = 60;

        public boolean isConfigured() {
            if (PROVIDER_MINIFLUX.equals(provider)) {
                return !minifluxUrl.isEmpty() && !minifluxToken.isEmpty();
            }
            return !rssUrls.isEmpty();
        }
    }

    public static Config readConfig(Context context) {
        SharedPreferences prefs = LauncherPrefs.getPrefs(context);
        Config c = new Config();
        c.provider = prefs.getString(FeedOverlayManager.PREF_PROVIDER, PROVIDER_RSS);
        c.minifluxUrl = prefs.getString(FeedOverlayManager.PREF_MINIFLUX_URL, "").trim();
        c.minifluxToken = prefs.getString(FeedOverlayManager.PREF_MINIFLUX_TOKEN, "").trim();
        String raw = prefs.getString(FeedOverlayManager.PREF_RSS_URLS, "");
        for (String line : raw.split("\n")) {
            String u = line.trim();
            if (!u.isEmpty()) {
                c.rssUrls.add(u);
            }
        }
        try {
            c.refreshMinutes = Integer.parseInt(
                    prefs.getString(FeedOverlayManager.PREF_REFRESH_MINUTES, "60").trim());
        } catch (NumberFormatException e) {
            c.refreshMinutes = 60;
        }
        if (c.refreshMinutes < 5) {
            c.refreshMinutes = 5;
        }
        return c;
    }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("User-Agent", "AcreetionLauncher/1.3 (feed panel)");
        return conn;
    }

    private static String readAll(InputStream in) {
        try (Scanner s = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
            return s.hasNext() ? s.next() : "";
        }
    }

    /** Fetch fresh items per the config. Blocking -- call off the main thread. */
    public static List<FeedItem> fetch(Config config) throws Exception {
        List<FeedItem> items;
        if (PROVIDER_MINIFLUX.equals(config.provider)) {
            items = fetchMiniflux(config);
        } else {
            items = new ArrayList<>();
            Exception lastError = null;
            for (String url : config.rssUrls) {
                try {
                    HttpURLConnection conn = open(url);
                    try (InputStream in = conn.getInputStream()) {
                        items.addAll(RssParser.parse(in));
                    }
                } catch (Exception e) {
                    lastError = e;
                }
            }
            if (items.isEmpty() && lastError != null) {
                throw lastError;
            }
        }
        Collections.sort(items, new Comparator<FeedItem>() {
            @Override
            public int compare(FeedItem a, FeedItem b) {
                return Long.compare(b.publishedMs, a.publishedMs);
            }
        });
        if (items.size() > 50) {
            items = items.subList(0, 50);
        }
        return items;
    }

    private static List<FeedItem> fetchMiniflux(Config config) throws Exception {
        String base = config.minifluxUrl;
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String url = base + "/v1/entries?status=unread&order=published_at"
                + "&direction=desc&limit=30";
        HttpURLConnection conn = open(url);
        conn.setRequestProperty("X-Auth-Token", config.minifluxToken);
        conn.setRequestProperty("Accept", "application/json");
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            throw new Exception("Miniflux answered HTTP " + code
                    + " -- check the instance address and API key in Settings.");
        }
        String body;
        try (InputStream in = conn.getInputStream()) {
            body = readAll(in);
        }
        List<FeedItem> items = new ArrayList<>();
        JSONObject root = new JSONObject(body);
        JSONArray entries = root.optJSONArray("entries");
        if (entries == null) {
            return items;
        }
        for (int i = 0; i < entries.length(); i++) {
            JSONObject e = entries.getJSONObject(i);
            String content = e.optString("content", "");
            String image = "";
            JSONArray enclosures = e.optJSONArray("enclosures");
            if (enclosures != null) {
                for (int j = 0; j < enclosures.length(); j++) {
                    JSONObject enc = enclosures.getJSONObject(j);
                    String type = enc.optString("mime_type", "");
                    if (type.startsWith("image")) {
                        image = enc.optString("url", "");
                        break;
                    }
                }
            }
            if (image.isEmpty()) {
                image = RssParser.firstImage(content);
            }
            String source = "";
            JSONObject feed = e.optJSONObject("feed");
            if (feed != null) {
                source = feed.optString("title", "");
            }
            items.add(new FeedItem(
                    e.optString("title", ""),
                    source,
                    e.optString("url", ""),
                    parseIso(e.optString("published_at", "")),
                    RssParser.stripHtml(content),
                    image));
        }
        return items;
    }

    private static long parseIso(String raw) {
        if (raw == null || raw.isEmpty()) {
            return 0L;
        }
        try {
            return OffsetDateTime.parse(raw).toInstant().toEpochMilli();
        } catch (Exception e) {
            return RssParser.parseDate(raw);
        }
    }
}
