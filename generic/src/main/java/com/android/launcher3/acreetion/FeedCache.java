/*
 * Acreetion Launcher -- feed panel (generic variant, issue #4).
 *
 * On-device cache of the last fetched feed items, in the app's private
 * files directory. This is what lets the panel show the previous batch
 * of stories with no connection, and it is the ONLY place feed content
 * is stored. Nothing in here ever leaves the phone.
 */
package com.android.launcher3.acreetion;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class FeedCache {

    private static final String CACHE_FILE = "acreetion_feed_cache.json";
    private static final int MAX_ITEMS = 50;

    public static class Cached {
        public final List<FeedItem> items;
        public final long fetchedAtMs;

        Cached(List<FeedItem> items, long fetchedAtMs) {
            this.items = items;
            this.fetchedAtMs = fetchedAtMs;
        }
    }

    public static void save(Context context, List<FeedItem> items) {
        try {
            JSONObject root = new JSONObject();
            root.put("fetchedAt", System.currentTimeMillis());
            JSONArray arr = new JSONArray();
            int n = Math.min(items.size(), MAX_ITEMS);
            for (int i = 0; i < n; i++) {
                arr.put(items.get(i).toJson());
            }
            root.put("items", arr);
            File f = new File(context.getFilesDir(), CACHE_FILE);
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(root.toString().getBytes(StandardCharsets.UTF_8));
            }
        } catch (JSONException | IOException ignored) {
            // Cache is best-effort; a failed save just means the next
            // open fetches again.
        }
    }

    public static Cached load(Context context) {
        File f = new File(context.getFilesDir(), CACHE_FILE);
        if (!f.exists()) {
            return new Cached(new ArrayList<>(), 0L);
        }
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int read = in.read(buf);
            if (read <= 0) {
                return new Cached(new ArrayList<>(), 0L);
            }
            JSONObject root = new JSONObject(new String(buf, 0, read, StandardCharsets.UTF_8));
            JSONArray arr = root.optJSONArray("items");
            List<FeedItem> items = new ArrayList<>();
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    items.add(FeedItem.fromJson(arr.getJSONObject(i)));
                }
            }
            return new Cached(items, root.optLong("fetchedAt", 0L));
        } catch (Exception e) {
            return new Cached(new ArrayList<>(), 0L);
        }
    }
}
