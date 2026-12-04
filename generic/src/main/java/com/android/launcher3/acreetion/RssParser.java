/*
 * Acreetion Launcher -- feed panel (generic variant, issue #4).
 *
 * Minimal RSS 2.0 + Atom parser built on the framework XmlPullParser.
 * Used two ways: directly on feeds the user lists (RSS fallback mode),
 * and nowhere else -- Miniflux mode talks JSON instead.
 *
 * Extracts per item: title, link, published time, excerpt (from the
 * feed's description/summary, HTML stripped), and a thumbnail URL when
 * the feed provides one (media:thumbnail, media:content, or an image
 * enclosure). The feed/channel title becomes the source name.
 */
package com.android.launcher3.acreetion;

import android.text.Html;
import android.util.Xml;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.io.InputStream;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class RssParser {

    private static final String[] DATE_FORMATS = {
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEE, dd MMM yyyy HH:mm:ss",
            "dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss",
    };

    public static long parseDate(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return 0L;
        }
        String s = raw.trim();
        for (String fmt : DATE_FORMATS) {
            try {
                SimpleDateFormat f = new SimpleDateFormat(fmt, Locale.US);
                f.setTimeZone(TimeZone.getTimeZone("GMT"));
                Date d = f.parse(s);
                if (d != null) {
                    return d.getTime();
                }
            } catch (ParseException ignored) {
                // try the next format
            }
        }
        return 0L;
    }

    public static String stripHtml(String html) {
        if (html == null || html.isEmpty()) {
            return "";
        }
        String text = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString();
        text = text.replace('\u00a0', ' ').replaceAll("\\s+", " ").trim();
        if (text.length() > 240) {
            text = text.substring(0, 240).trim() + "\u2026";
        }
        return text;
    }

    /** First <img src="..."> in an HTML blob, or "" if none. */
    public static String firstImage(String html) {
        if (html == null) {
            return "";
        }
        int i = html.indexOf("<img");
        if (i < 0) {
            return "";
        }
        int s = html.indexOf("src=\"", i);
        if (s < 0) {
            s = html.indexOf("src='", i);
            if (s < 0) {
                return "";
            }
            int e = html.indexOf('\'', s + 5);
            return e > s ? html.substring(s + 5, e) : "";
        }
        int e = html.indexOf('"', s + 5);
        return e > s ? html.substring(s + 5, e) : "";
    }

    public static List<FeedItem> parse(InputStream in) throws IOException, XmlPullParserException {
        List<FeedItem> items = new ArrayList<>();
        XmlPullParser p = Xml.newPullParser();
        p.setInput(in, null);

        String feedTitle = "";
        boolean inItem = false;
        boolean inTitle = false;
        String title = "", link = "", date = "", desc = "", image = "", linkHref = "";
        StringBuilder text = new StringBuilder();

        int ev = p.getEventType();
        while (ev != XmlPullParser.END_DOCUMENT) {
            String name = p.getName() == null ? "" : p.getName();
            if (ev == XmlPullParser.START_TAG) {
                text.setLength(0);
                if (name.equals("item") || name.equals("entry")) {
                    inItem = true;
                    title = ""; link = ""; date = ""; desc = ""; image = ""; linkHref = "";
                } else if (inItem && name.equals("link")) {
                    String href = p.getAttributeValue(null, "href");
                    String rel = p.getAttributeValue(null, "rel");
                    if (href != null && (rel == null || rel.equals("alternate"))) {
                        linkHref = href;
                    }
                } else if (inItem && (name.equals("thumbnail") || name.equals("content"))) {
                    String url = p.getAttributeValue(null, "url");
                    String type = p.getAttributeValue(null, "type");
                    if (url != null && image.isEmpty()
                            && (type == null || type.startsWith("image") || name.equals("thumbnail"))) {
                        image = url;
                    }
                } else if (inItem && name.equals("enclosure")) {
                    String url = p.getAttributeValue(null, "url");
                    String type = p.getAttributeValue(null, "type");
                    if (url != null && type != null && type.startsWith("image") && image.isEmpty()) {
                        image = url;
                    }
                }
                if (name.equals("title")) {
                    inTitle = true;
                }
            } else if (ev == XmlPullParser.TEXT) {
                text.append(p.getText());
            } else if (ev == XmlPullParser.END_TAG) {
                String t = text.toString().trim();
                if (name.equals("title")) {
                    if (inItem) {
                        title = t;
                    } else if (feedTitle.isEmpty()) {
                        feedTitle = t;
                    }
                    inTitle = false;
                } else if (inItem && name.equals("link") && !t.isEmpty()) {
                    link = t;
                } else if (inItem && (name.equals("pubDate") || name.equals("published")
                        || name.equals("updated") || name.equals("date"))) {
                    if (date.isEmpty()) {
                        date = t;
                    }
                } else if (inItem && (name.equals("description") || name.equals("summary")
                        || name.equals("content"))) {
                    if (desc.isEmpty()) {
                        desc = t;
                    }
                    if (image.isEmpty()) {
                        image = firstImage(t);
                    }
                } else if ((name.equals("item") || name.equals("entry")) && inItem) {
                    String finalLink = !link.isEmpty() ? link : linkHref;
                    if (!title.isEmpty() && !finalLink.isEmpty()) {
                        items.add(new FeedItem(title, feedTitle, finalLink, parseDate(date),
                                stripHtml(desc), image));
                    }
                    inItem = false;
                }
            }
            ev = p.next();
        }
        return items;
    }
}
