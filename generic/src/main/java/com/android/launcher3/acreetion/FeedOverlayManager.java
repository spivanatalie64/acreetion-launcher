/*
 * Acreetion Launcher -- feed panel (generic variant, issue #4).
 *
 * Hosts FeedPanelView in the launcher's -1 (minus-one) overlay surface
 * -- the same surface the Google Discover panel uses in the platform
 * variant. The stock overlay contract (LauncherOverlayManager) is
 * fully present in the generic base, but its only implementation is
 * quickstep/Google-only and is not compiled here; this is the
 * in-process, Google-free implementation.
 *
 * The panel exists only while the user has switched it on in Settings
 * (pref_enable_feed_panel, default OFF). When off, the launcher
 * behaves exactly as it did before this feature: no overlay, no
 * fetching, nothing.
 */
package com.android.launcher3.acreetion;

import android.content.SharedPreferences;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherPrefs;
import com.android.systemui.plugins.shared.LauncherOverlayManager;

import java.io.PrintWriter;

public class FeedOverlayManager implements LauncherOverlayManager.LauncherOverlay,
        LauncherOverlayManager, SharedPreferences.OnSharedPreferenceChangeListener {

    public static final String PREF_ENABLE = "pref_enable_feed_panel";
    public static final String PREF_PROVIDER = "pref_feed_provider";
    public static final String PREF_MINIFLUX_URL = "pref_feed_miniflux_url";
    public static final String PREF_MINIFLUX_TOKEN = "pref_feed_miniflux_token";
    public static final String PREF_RSS_URLS = "pref_feed_rss_urls";
    public static final String PREF_REFRESH_MINUTES = "pref_feed_refresh_minutes";

    private static final float OPEN_THRESHOLD = 0.25f;

    private final Launcher mLauncher;
    private final SharedPreferences mPrefs;
    private LauncherOverlayCallbacks mCallbacks;
    private FeedPanelView mPanel;
    private float mProgress = 0f;
    private boolean mOverlayOpen = false;

    public FeedOverlayManager(Launcher launcher) {
        mLauncher = launcher;
        mPrefs = LauncherPrefs.getPrefs(launcher);
        mPrefs.registerOnSharedPreferenceChangeListener(this);
    }

    private boolean isEnabled() {
        return mPrefs.getBoolean(PREF_ENABLE, false);
    }

    private FeedPanelView ensurePanel() {
        if (mPanel == null) {
            mPanel = new FeedPanelView(mLauncher, () -> hideOverlay(true));
            mPanel.setVisibility(View.GONE);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            ((ViewGroup) mLauncher.getRootView()).addView(mPanel, lp);
            mPanel.post(() -> applyProgress(mOverlayOpen ? 1f : 0f));
        }
        return mPanel;
    }

    private void applyProgress(float progress) {
        if (mPanel == null) {
            return;
        }
        int width = mPanel.getWidth();
        if (width == 0) {
            width = mLauncher.getRootView().getWidth();
        }
        boolean rtl = mPanel.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        float x = (rtl ? 1 : -1) * (1f - progress) * width;
        mPanel.setTranslationX(x);
        mPanel.setVisibility(progress > 0f || mOverlayOpen ? View.VISIBLE : View.GONE);
        mProgress = progress;
        if (mCallbacks != null) {
            mCallbacks.onOverlayScrollChanged(progress);
        }
    }

    @Override
    public void onAttachedToWindow() {
        if (isEnabled()) {
            ensurePanel();
            mLauncher.setLauncherOverlay(this);
        } else {
            mLauncher.setLauncherOverlay(null);
        }
    }

    @Override
    public void onDetachedFromWindow() {
        // Panel stays attached to the root view; it is removed on destroy.
    }

    @Override
    public void openOverlay() {
        if (!isEnabled()) {
            return;
        }
        ensurePanel();
        mOverlayOpen = true;
        mPanel.setVisibility(View.VISIBLE);
        mPanel.animate().translationX(0f).setDuration(200).start();
        mProgress = 1f;
        if (mCallbacks != null) {
            mCallbacks.onOverlayScrollChanged(1f);
        }
        mPanel.onPanelShown();
    }

    @Override
    public void hideOverlay(boolean animate) {
        hideOverlay(animate ? 200 : 0);
    }

    @Override
    public void hideOverlay(int duration) {
        if (mPanel == null) {
            mOverlayOpen = false;
            return;
        }
        mOverlayOpen = false;
        int width = mPanel.getWidth();
        boolean rtl = mPanel.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        mPanel.animate().translationX((rtl ? 1 : -1) * width)
                .setDuration(duration)
                .withEndAction(() -> {
                    if (!mOverlayOpen) {
                        mPanel.setVisibility(View.GONE);
                    }
                })
                .start();
        mProgress = 0f;
        if (mCallbacks != null) {
            mCallbacks.onOverlayScrollChanged(0f);
        }
    }

    @Override
    public void onScrollInteractionBegin() {
        if (!isEnabled() || mOverlayOpen) {
            return;
        }
        ensurePanel();
        mPanel.animate().cancel();
        mPanel.setVisibility(View.VISIBLE);
    }

    @Override
    public void onScrollChange(float progress, boolean rtl) {
        if (!isEnabled() || mOverlayOpen || mPanel == null) {
            return;
        }
        applyProgress(Math.max(0f, Math.min(1f, progress)));
    }

    @Override
    public void onScrollInteractionEnd() {
        if (!isEnabled() || mOverlayOpen) {
            return;
        }
        if (mProgress >= OPEN_THRESHOLD) {
            openOverlay();
        } else {
            hideOverlay(true);
        }
    }

    @Override
    public void setOverlayCallbacks(LauncherOverlayCallbacks callbacks) {
        mCallbacks = callbacks;
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences prefs, String key) {
        if (PREF_ENABLE.equals(key)) {
            if (isEnabled()) {
                ensurePanel();
                mLauncher.setLauncherOverlay(this);
            } else {
                hideOverlay(false);
                mLauncher.setLauncherOverlay(null);
            }
        }
    }

    @Override
    public void onActivityDestroyed() {
        mPrefs.unregisterOnSharedPreferenceChangeListener(this);
        if (mPanel != null && mPanel.getParent() != null) {
            ((ViewGroup) mPanel.getParent()).removeView(mPanel);
            mPanel = null;
        }
    }

    @Override
    public void dump(String prefix, PrintWriter w) {
        w.println(prefix + "FeedOverlayManager enabled=" + isEnabled()
                + " configured=" + FeedClient.readConfig(mLauncher).isConfigured()
                + " open=" + mOverlayOpen);
    }
}
