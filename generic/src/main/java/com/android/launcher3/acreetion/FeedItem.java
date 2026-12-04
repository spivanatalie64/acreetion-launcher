/*
 * Acreetion Launcher -- feed panel (generic variant, issue #4).
 *
 * One story in the feed panel, regardless of where it came from
 * (the user's Miniflux server, or a direct RSS/Atom feed).
 */
package com.android.launcher3.acreetion;

import org.json.JSONException;
import org.json.JSONObject;

public class FeedItem {

    public final String title;
    public final String source;
    public final String link;
    public final long publishedMs;
    public final String excerpt;
    public final String imageUrl;

    public FeedItem(String title, String source, String link, long publishedMs,
            String excerpt, String imageUrl) {
        this.title = title == null ? "" : title;
        this.source = source == null ? "" : source;
        this.link = link == null ? "" : link;
        this.publishedMs = publishedMs;
        this.excerpt = excerpt == null ? "" : excerpt;
        this.imageUrl = imageUrl == null ? "" : imageUrl;
    }

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("title", title);
        o.put("source", source);
        o.put("link", link);
        o.put("published", publishedMs);
        o.put("excerpt", excerpt);
        o.put("image", imageUrl);
        return o;
    }

    public static FeedItem fromJson(JSONObject o) {
        return new FeedItem(
                o.optString("title", ""),
                o.optString("source", ""),
                o.optString("link", ""),
                o.optLong("published", 0L),
                o.optString("excerpt", ""),
                o.optString("image", ""));
    }
}
