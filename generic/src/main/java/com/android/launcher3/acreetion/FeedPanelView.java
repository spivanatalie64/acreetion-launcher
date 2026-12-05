/*
 * Acreetion Launcher -- feed panel (generic variant, issue #4).
 *
 * The Google-free replacement for the Discover / minus-one panel.
 *
 * HOW IT WORKS (the same explanation is in Settings and on the
 * download page -- no unexplained magic):
 * Pick a provider in Settings. The default is Acreetion News, our own
 * aggregator at news.nataliespiva.us: it gathers public RSS feeds on
 * the server and this panel asks it for the latest stories, so the
 * feed works with no setup at all. Or use a feed reader you control:
 * run (or have an account on) a Miniflux server -- open source,
 * Apache-2.0 -- and this launcher asks it for your unread articles;
 * or give the launcher RSS feed addresses and it asks those websites
 * directly. With Acreetion News the requests go only to
 * news.nataliespiva.us; in Miniflux mode only to your instance; in RSS
 * mode only to the feed sites themselves. Your API key and feed list
 * stay in this app's private storage on the phone. The last batch of
 * stories is cached on the phone so the panel still shows them with
 * no connection. Google plays no part in any of it.
 *
 * States are honest: feed off -> an off card saying the feed lives
 * here and how to turn it on, and nothing is fetched (issue #8: the
 * panel is the launcher's native minus-one surface, registered
 * whether the feed is on or off); not configured -> a setup card
 * explaining how to connect (never a fake/demo feed); fetch failure
 * -> the error plus the cached stories if there are any; no stories
 * -> an empty state.
 */
package com.android.launcher3.acreetion;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.text.format.DateUtils;
import android.util.LruCache;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.settings.SettingsActivity;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FeedPanelView extends FrameLayout {

    private static final int COLOR_BG = Color.rgb(18, 18, 20);
    private static final int COLOR_CARD = Color.rgb(34, 34, 40);
    private static final int COLOR_ACCENT = Color.rgb(124, 58, 237);
    private static final int COLOR_TEXT = Color.rgb(245, 245, 247);
    private static final int COLOR_MUTED = Color.rgb(170, 170, 180);

    private static final ExecutorService sExecutor = Executors.newSingleThreadExecutor();
    private static final LruCache<String, Bitmap> sImageCache = new LruCache<>(24);

    private final LinearLayout mList;
    private final TextView mStatus;
    private final Runnable mCloseAction;
    private boolean mFetchInFlight = false;

    public FeedPanelView(Context context, Runnable closeAction) {
        super(context);
        mCloseAction = closeAction;
        setBackgroundColor(COLOR_BG);

        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        addView(root, new LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // Header: title, refresh, close.
        LinearLayout header = new LinearLayout(context);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        int pad = dp(16);
        header.setPadding(pad, dp(20), pad, dp(8));

        TextView title = new TextView(context);
        title.setText("Your feed");
        title.setTextColor(COLOR_TEXT);
        title.setTextSize(24);
        title.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(title);

        Button refresh = new Button(context);
        refresh.setText("Refresh");
        refresh.setOnClickListener(v -> refresh(true));
        header.addView(refresh);

        Button close = new Button(context);
        close.setText("Close");
        close.setOnClickListener(v -> {
            if (mCloseAction != null) {
                mCloseAction.run();
            }
        });
        header.addView(close);
        root.addView(header);

        mStatus = new TextView(context);
        mStatus.setTextColor(COLOR_MUTED);
        mStatus.setTextSize(13);
        mStatus.setPadding(pad, 0, pad, dp(8));
        root.addView(mStatus);

        ScrollView scroll = new ScrollView(context);
        mList = new LinearLayout(context);
        mList.setOrientation(LinearLayout.VERTICAL);
        mList.setPadding(pad, dp(4), pad, dp(24));
        scroll.addView(mList);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private boolean isFeedEnabled() {
        return LauncherPrefs.getPrefs(getContext())
                .getBoolean(FeedOverlayManager.PREF_ENABLE, false);
    }

    /** Called when the panel becomes visible. Shows cache, fetches if stale. */
    public void onPanelShown() {
        if (!isFeedEnabled()) {
            renderOff();
            return;
        }
        FeedCache.Cached cached = FeedCache.load(getContext());
        if (!cached.items.isEmpty()) {
            renderItems(cached.items);
            mStatus.setText("Saved stories from "
                    + DateUtils.getRelativeTimeSpanString(cached.fetchedAtMs));
        }
        FeedClient.Config config = FeedClient.readConfig(getContext());
        if (!config.isConfigured()) {
            renderSetup();
            return;
        }
        // A cache written by a different provider is not this
        // provider's saved batch (issue #11): show it while fetching,
        // but always fetch fresh rather than trusting its age.
        boolean providerChanged = !cached.items.isEmpty()
                && !cached.provider.isEmpty()
                && !cached.provider.equals(config.provider);
        long ageMs = System.currentTimeMillis() - cached.fetchedAtMs;
        if (cached.items.isEmpty() || providerChanged
                || ageMs > config.refreshMinutes * 60000L) {
            refresh(false);
        }
    }

    public void refresh(boolean force) {
        if (!isFeedEnabled()) {
            renderOff();
            return;
        }
        FeedClient.Config config = FeedClient.readConfig(getContext());
        if (!config.isConfigured()) {
            renderSetup();
            return;
        }
        if (mFetchInFlight) {
            return;
        }
        ConnectivityManager cm = (ConnectivityManager)
                getContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
        if (ni == null || !ni.isConnected()) {
            FeedCache.Cached cached = FeedCache.load(getContext());
            if (!cached.items.isEmpty()) {
                renderItems(cached.items);
                mStatus.setText("No connection -- showing saved stories from "
                        + DateUtils.getRelativeTimeSpanString(cached.fetchedAtMs));
            } else {
                renderMessage("No connection, and no saved stories yet. "
                        + "Connect and tap Refresh.");
            }
            return;
        }
        mFetchInFlight = true;
        mStatus.setText("Fetching your stories\u2026");
        sExecutor.execute(() -> {
            try {
                List<FeedItem> items = FeedClient.fetch(config);
                FeedCache.save(getContext(), items, config.provider);
                post(() -> {
                    mFetchInFlight = false;
                    if (items.isEmpty()) {
                        renderMessage("No stories right now. "
                                + "New ones will appear here after the sources update.");
                    } else {
                        renderItems(items);
                    }
                    mStatus.setText("Updated just now from "
                            + providerLabel(config.provider));
                });
            } catch (Exception e) {
                post(() -> {
                    mFetchInFlight = false;
                    FeedCache.Cached cached = FeedCache.load(getContext());
                    if (!cached.items.isEmpty()) {
                        renderItems(cached.items);
                    }
                    renderError(e.getMessage());
                });
            }
        });
    }

    private static String providerLabel(String provider) {
        if (FeedClient.PROVIDER_NEWS.equals(provider)) {
            return "Acreetion News";
        }
        if (FeedClient.PROVIDER_MINIFLUX.equals(provider)) {
            return "your Miniflux server";
        }
        return "your RSS feeds";
    }

    private void renderError(String message) {
        mStatus.setText("Could not update: " + message);
    }

    private void renderSetup() {
        mList.removeAllViews();
        mStatus.setText("");
        TextView card = makeCardText(
                "This is your feed panel -- the Google-free version of the "
                + "Discover screen.\n\n"
                + "How it works: your stories come from a feed reader you "
                + "control. Connect a Miniflux server (open source, you can "
                + "run your own) and this panel shows your unread articles "
                + "from it. Or skip the server: give the launcher RSS feed "
                + "addresses and it fetches those sites directly.\n\n"
                + "Requests go only to your Miniflux instance, or to the "
                + "feed sites themselves. Your API key and feed list stay "
                + "in this app's private storage on the phone. The last "
                + "batch of stories is saved on the phone so they are still "
                + "here with no connection. Google plays no part in it.\n\n"
                + "Nothing is fetched until you set this up.");
        mList.addView(card);
        addSettingsButton();
    }

    private void addSettingsButton() {
        Button settings = new Button(getContext());
        settings.setText("Open feed settings");
        settings.setOnClickListener(v -> {
            Intent intent = new Intent(getContext(), SettingsActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            getContext().startActivity(intent);
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        mList.addView(settings, lp);
    }

    /**
     * The off state (issue #8). The minus-one slot is part of the
     * launcher and always answers the swipe; while the feed is off the
     * panel says so, explains what lives here, and fetches nothing.
     * The user can turn the feed on right here, or open Settings.
     */
    private void renderOff() {
        mList.removeAllViews();
        mStatus.setText("");
        TextView card = makeCardText(
                "Your feed is off.\n\n"
                + "This screen -- the one left of your home screen -- is "
                + "your feed panel, the Google-free version of the "
                + "Discover screen. While the feed is off, this panel "
                + "fetches nothing and nothing leaves the phone.\n\n"
                + "Turn it on and it fills with stories. The built-in "
                + "source is Acreetion News, our own aggregator: it "
                + "gathers public news feeds on our server, so there is "
                + "nothing to set up. In Settings you can switch to a "
                + "feed reader you control instead -- a Miniflux server "
                + "(open source, you can run your own), or RSS feed "
                + "addresses the launcher fetches directly. Google "
                + "plays no part in any of it.");
        mList.addView(card);
        Button enable = new Button(getContext());
        enable.setText("Turn on the feed");
        enable.setOnClickListener(v -> {
            LauncherPrefs.getPrefs(getContext()).edit()
                    .putBoolean(FeedOverlayManager.PREF_ENABLE, true)
                    .apply();
            // The overlay manager also listens for this change and
            // re-renders; calling onPanelShown here keeps the tap
            // responsive even if that callback lands a beat later.
            onPanelShown();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        mList.addView(enable, lp);
        addSettingsButton();
    }

    private void renderMessage(String message) {
        mList.removeAllViews();
        mList.addView(makeCardText(message));
    }

    private TextView makeCardText(String text) {
        TextView tv = new TextView(getContext());
        tv.setText(text);
        tv.setTextColor(COLOR_TEXT);
        tv.setTextSize(15);
        tv.setBackgroundColor(COLOR_CARD);
        tv.setPadding(dp(14), dp(12), dp(14), dp(12));
        return tv;
    }

    private void renderItems(List<FeedItem> items) {
        mList.removeAllViews();
        for (FeedItem item : items) {
            mList.addView(makeCard(item));
        }
    }

    private View makeCard(FeedItem item) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(COLOR_CARD);
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(10);
        card.setLayoutParams(cardLp);

        String meta = item.source;
        if (item.publishedMs > 0) {
            String age = DateUtils.getRelativeTimeSpanString(item.publishedMs).toString();
            meta = meta.isEmpty() ? age : meta + "  \u00b7  " + age;
        }
        TextView metaView = new TextView(getContext());
        metaView.setText(meta);
        metaView.setTextColor(COLOR_ACCENT);
        metaView.setTextSize(12);
        card.addView(metaView);

        TextView title = new TextView(getContext());
        title.setText(item.title);
        title.setTextColor(COLOR_TEXT);
        title.setTextSize(17);
        card.addView(title);

        if (!item.excerpt.isEmpty()) {
            TextView excerpt = new TextView(getContext());
            excerpt.setText(item.excerpt);
            excerpt.setTextColor(COLOR_MUTED);
            excerpt.setTextSize(14);
            excerpt.setMaxLines(3);
            card.addView(excerpt);
        }

        if (!item.imageUrl.isEmpty()) {
            ImageView image = new ImageView(getContext());
            image.setAdjustViewBounds(true);
            image.setMaxHeight(dp(180));
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ilp.topMargin = dp(8);
            card.addView(image, ilp);
            loadImage(image, item.imageUrl);
        }

        card.setOnClickListener(v -> {
            if (!item.link.isEmpty()) {
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(item.link));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                getContext().startActivity(intent);
            }
        });
        return card;
    }

    private void loadImage(ImageView view, String url) {
        Bitmap cached = sImageCache.get(url);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setTag(url);
        sExecutor.execute(() -> {
            try {
                HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(10000);
                conn.setRequestProperty("User-Agent", "AcreetionLauncher/1.7 (feed panel)");
                try (InputStream in = conn.getInputStream()) {
                    Bitmap bmp = BitmapFactory.decodeStream(in);
                    if (bmp != null) {
                        sImageCache.put(url, bmp);
                        view.post(() -> {
                            if (url.equals(view.getTag())) {
                                view.setImageBitmap(bmp);
                            }
                        });
                    }
                }
            } catch (Exception ignored) {
                view.post(() -> {
                    if (url.equals(view.getTag())) {
                        view.setVisibility(GONE);
                    }
                });
            }
        });
    }
}
