/*
 * Acreetion Launcher -- web search for the app drawer (generic variant,
 * issue #9).
 *
 * Search in this launcher is local first: typing in the drawer searches
 * installed apps on the device and nothing leaves the phone. A web search
 * exists only if the user configures it: Settings -> Search -> Web search
 * provider holds a URL template the user typed themselves, with {query}
 * where the search terms go (for example the search page of their own
 * Acreetionious instance). There is no built-in provider, no Google
 * default, and nothing pre-filled.
 *
 * The "Search the web" row appears in drawer search results only while a
 * valid template is configured, and the URL is opened -- in the user's
 * browser, via a plain ACTION_VIEW -- only when the user taps that row.
 */
package com.android.launcher3.acreetion;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;

import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;

public final class WebSearch {

    public static final String PREF_WEB_SEARCH_URL = "pref_web_search_url";

    private static final String QUERY_PLACEHOLDER = "{query}";

    private WebSearch() {
    }

    private static String getTemplate(Context context) {
        SharedPreferences prefs = LauncherPrefs.getPrefs(context);
        String template = prefs.getString(PREF_WEB_SEARCH_URL, null);
        if (template == null) {
            return null;
        }
        template = template.trim();
        return template.isEmpty() ? null : template;
    }

    /**
     * True only when the user has entered a template that can actually be
     * used: non-empty and containing the {query} placeholder. A template
     * without the placeholder would send every search to the same page, so
     * it counts as not configured and no web row is shown.
     */
    public static boolean isConfigured(Context context) {
        String template = getTemplate(context);
        return template != null && template.contains(QUERY_PLACEHOLDER);
    }

    /** Builds the search URL for a query, or null when not configured. */
    public static Uri buildUri(Context context, String query) {
        if (!isConfigured(context)) {
            return null;
        }
        String url = getTemplate(context).replace(QUERY_PLACEHOLDER, Uri.encode(query));
        Uri uri = Uri.parse(url);
        String scheme = uri.getScheme();
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            return null;
        }
        return uri;
    }

    /** Opens the configured web search for the query in the user's browser. */
    public static void open(Context context, String query) {
        Uri uri = buildUri(context, query);
        if (uri == null) {
            return;
        }
        Intent intent = new Intent(Intent.ACTION_VIEW, uri)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(context, R.string.acreetion_web_search_no_browser,
                    Toast.LENGTH_LONG).show();
        }
    }
}
