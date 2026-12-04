/*
 * Acreetion Launcher -- local app predictions (generic variant, issue #3).
 *
 * A prediction row at the top of the app drawer, computed ENTIRELY on the
 * device by a predictor built into the launcher itself:
 *   - Source: the system's UsageStatsManager events for the last 7 days
 *     (ACTIVITY_RESUMED events only), which Android keeps on-device.
 *   - Score: launch count, weighted by time of day (events whose
 *     hour-of-day is close to the current hour count more) and by recency
 *     (events from the last 24 hours count more).
 *   - Nothing is stored anywhere except the system's own usage stats,
 *     nothing is transmitted, and there is no analytics of any kind.
 *
 * Permission: usage stats are a special-access permission. Android only
 * returns events after the user grants "Usage access" for this app in
 * system settings; until then the row shows a single tap-to-enable prompt
 * (and computes nothing).
 *
 * Off switch: Settings -> "App predictions" (pref_local_app_predictions).
 * When off, the row is GONE and this class never queries UsageStatsManager
 * at all -- collection and display are both disabled.
 */
package com.android.launcher3.acreetion;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Process;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.launcher3.BubbleTextView;
import com.android.launcher3.DeviceProfile;
import com.android.launcher3.LauncherPrefs;
import com.android.launcher3.R;
import com.android.launcher3.Utilities;
import com.android.launcher3.allapps.AllAppsStore;
import com.android.launcher3.allapps.FloatingHeaderRow;
import com.android.launcher3.allapps.FloatingHeaderView;
import com.android.launcher3.anim.AlphaUpdateListener;
import com.android.launcher3.keyboard.FocusIndicatorHelper;
import com.android.launcher3.model.data.AppInfo;
import com.android.launcher3.model.data.WorkspaceItemInfo;
import com.android.launcher3.views.ActivityContext;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class LocalPredictionRowView extends LinearLayout implements FloatingHeaderRow {

    public static final String PREF_KEY = "pref_local_app_predictions";

    private static final long WINDOW_MS = TimeUnit.DAYS.toMillis(7);
    private static final long RECENT_MS = TimeUnit.HOURS.toMillis(24);
    private static final ExecutorService sExecutor = Executors.newSingleThreadExecutor();

    private final ActivityContext mActivityContext;
    private final FocusIndicatorHelper mFocusHelper;
    private final int mVerticalPadding;
    private final int mTopRowExtraHeight;

    private FloatingHeaderView mParent;
    private List<WorkspaceItemInfo> mPredictedApps = new ArrayList<>();
    private boolean mNeedsUsageAccess = false;
    private boolean mHasContent = false;
    private boolean mRefreshInFlight = false;
    // Issue #10: last height reported to the parent via onHeightUpdated().
    private int mLastNotifiedHeight = -1;

    private final SharedPreferences.OnSharedPreferenceChangeListener mPrefListener =
            (prefs, key) -> {
                if (PREF_KEY.equals(key)) {
                    refreshPredictions();
                }
            };

    public LocalPredictionRowView(Context context) {
        this(context, null);
    }

    public LocalPredictionRowView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        mActivityContext = ActivityContext.lookupContext(context);
        mFocusHelper = new FocusIndicatorHelper.SimpleFocusIndicatorHelper(this);
        mVerticalPadding = getResources().getDimensionPixelSize(
                R.dimen.all_apps_predicted_icon_vertical_padding);
        mTopRowExtraHeight = getResources().getDimensionPixelSize(
                R.dimen.all_apps_search_top_row_extra_height);
        setVisibility(GONE);
    }

    @Override
    public void setup(FloatingHeaderView parent, FloatingHeaderRow[] allRows,
            boolean tabsHidden) {
        mParent = parent;
        refreshPredictions();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        LauncherPrefs.getPrefs(getContext())
                .registerOnSharedPreferenceChangeListener(mPrefListener);
        refreshPredictions();
    }

    @Override
    protected void onDetachedFromWindow() {
        LauncherPrefs.getPrefs(getContext())
                .unregisterOnSharedPreferenceChangeListener(mPrefListener);
        super.onDetachedFromWindow();
    }

    private boolean predictionsEnabled() {
        return LauncherPrefs.getPrefs(getContext()).getBoolean(PREF_KEY, true);
    }

    private boolean hasUsageAccess() {
        AppOpsManager appOps = getContext().getSystemService(AppOpsManager.class);
        if (appOps == null) {
            return false;
        }
        int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(), getContext().getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    /** Recomputes predictions off the main thread. No-op when switched off. */
    public void refreshPredictions() {
        if (!predictionsEnabled()) {
            // Off switch: no collection, no display.
            mPredictedApps = new ArrayList<>();
            mNeedsUsageAccess = false;
            applyState();
            return;
        }
        if (!hasUsageAccess()) {
            mPredictedApps = new ArrayList<>();
            mNeedsUsageAccess = true;
            applyState();
            return;
        }
        if (mRefreshInFlight) {
            return;
        }
        mRefreshInFlight = true;
        final Context appContext = getContext().getApplicationContext();
        sExecutor.execute(() -> {
            List<String> rankedPackages = computeRankedPackages(appContext);
            post(() -> {
                mRefreshInFlight = false;
                mNeedsUsageAccess = false;
                mPredictedApps = resolveToApps(rankedPackages);
                applyState();
            });
        });
    }

    /**
     * The predictor itself. Reads UsageStatsManager events (on-device system
     * data), scores each package by launch count weighted by time-of-day
     * proximity to now and by recency, and returns package names best-first.
     */
    static List<String> computeRankedPackages(Context context) {
        UsageStatsManager usm = context.getSystemService(UsageStatsManager.class);
        if (usm == null) {
            return Collections.emptyList();
        }
        long now = System.currentTimeMillis();
        int currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);

        Map<String, Double> scores = new HashMap<>();
        UsageEvents events = usm.queryEvents(now - WINDOW_MS, now);
        UsageEvents.Event event = new UsageEvents.Event();
        while (events != null && events.hasNextEvent()) {
            events.getNextEvent(event);
            if (event.getEventType() != UsageEvents.Event.ACTIVITY_RESUMED) {
                continue;
            }
            String pkg = event.getPackageName();
            if (pkg == null || pkg.equals(context.getPackageName())) {
                continue;
            }
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(event.getTimeStamp());
            int hourDiff = Math.abs(cal.get(Calendar.HOUR_OF_DAY) - currentHour);
            hourDiff = Math.min(hourDiff, 24 - hourDiff);
            double timeOfDayWeight = 1.0 + 2.0 * Math.max(0.0, 1.0 - hourDiff / 4.0);
            double recencyWeight = (now - event.getTimeStamp() <= RECENT_MS) ? 1.5 : 1.0;
            scores.merge(pkg, timeOfDayWeight * recencyWeight, Double::sum);
        }

        List<Map.Entry<String, Double>> entries = new ArrayList<>(scores.entrySet());
        entries.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        List<String> ranked = new ArrayList<>();
        for (Map.Entry<String, Double> e : entries) {
            ranked.add(e.getKey());
        }
        return ranked;
    }

    private List<WorkspaceItemInfo> resolveToApps(List<String> rankedPackages) {
        List<WorkspaceItemInfo> result = new ArrayList<>();
        if (mActivityContext.getAppsView() == null) {
            return result;
        }
        AllAppsStore<?> store = mActivityContext.getAppsView().getAppsStore();
        Map<String, AppInfo> byPackage = new HashMap<>();
        for (AppInfo info : store.getApps()) {
            if (info.getTargetComponent() != null) {
                byPackage.putIfAbsent(info.getTargetComponent().getPackageName(), info);
            }
        }
        int max = mActivityContext.getDeviceProfile().numShownAllAppsColumns;
        for (String pkg : rankedPackages) {
            AppInfo info = byPackage.get(pkg);
            if (info != null) {
                result.add(info.makeWorkspaceItem(getContext()));
                if (result.size() >= max) {
                    break;
                }
            }
        }
        return result;
    }

    private void applyState() {
        removeAllViews();
        boolean enabled = predictionsEnabled();
        mHasContent = enabled && (mNeedsUsageAccess || !mPredictedApps.isEmpty());

        if (enabled && mNeedsUsageAccess) {
            TextView prompt = new TextView(getContext());
            prompt.setText(R.string.acreetion_predictions_need_access);
            prompt.setTextSize(14);
            prompt.setGravity(android.view.Gravity.CENTER_VERTICAL);
            LayoutParams lp = new LayoutParams(
                    LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
            prompt.setLayoutParams(lp);
            prompt.setOnClickListener(v -> {
                try {
                    getContext().startActivity(new Intent(
                            Settings.ACTION_USAGE_ACCESS_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Exception ignored) {
                }
            });
            addView(prompt);
        } else if (enabled) {
            LayoutInflater inflater = LayoutInflater.from(getContext());
            int count = mActivityContext.getDeviceProfile().numShownAllAppsColumns;
            for (int i = 0; i < count; i++) {
                BubbleTextView icon = (BubbleTextView) inflater.inflate(
                        R.layout.all_apps_prediction_row_icon, this, false);
                icon.setOnClickListener(mActivityContext.getItemOnClickListener());
                icon.setOnLongClickListener(
                        mActivityContext.getAllAppsItemLongClickListener());
                icon.setLongPressTimeoutFactor(1f);
                icon.setOnFocusChangeListener(mFocusHelper);
                LayoutParams lp = (LayoutParams) icon.getLayoutParams();
                lp.height = mActivityContext.getDeviceProfile().allAppsCellHeightPx;
                lp.width = 0;
                lp.weight = 1;
                addView(icon);

                icon.reset();
                if (i < mPredictedApps.size()) {
                    icon.setVisibility(View.VISIBLE);
                    WorkspaceItemInfo item = mPredictedApps.get(i);
                    item.rank = i;
                    item.cellX = i;
                    item.cellY = 0;
                    icon.applyFromWorkspaceItem(item);
                } else {
                    icon.setVisibility(mPredictedApps.isEmpty() ? GONE : INVISIBLE);
                }
            }
        }

        setVisibility(mHasContent ? VISIBLE : GONE);
        if (mParent != null) {
            // Issue #10: notify ONLY when the height actually changed.
            // FloatingHeaderView.onHeightUpdated() re-runs setupHeader(),
            // which calls this row's setup() -> refreshPredictions() ->
            // applyState(); notifying unconditionally recursed until
            // StackOverflowError on fresh installs (the no-usage-access
            // branch of refreshPredictions is synchronous). A repeated
            // application with the same height must not re-enter it.
            int height = getExpectedHeight();
            if (height != mLastNotifiedHeight) {
                mLastNotifiedHeight = height;
                mParent.onHeightUpdated();
            }
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(
                getExpectedHeight(), MeasureSpec.EXACTLY));
    }

    @Override
    public int getExpectedHeight() {
        if (getVisibility() == GONE) {
            return 0;
        }
        DeviceProfile dp = mActivityContext.getDeviceProfile();
        int total = dp.allAppsIconSizePx + dp.allAppsIconDrawablePaddingPx
                + Utilities.calculateTextHeight(dp.allAppsIconTextSizePx)
                + mVerticalPadding * 2 + mTopRowExtraHeight;
        return total + getPaddingTop() + getPaddingBottom();
    }

    @Override
    public boolean shouldDraw() {
        return getVisibility() != GONE;
    }

    @Override
    public boolean hasVisibleContent() {
        return mHasContent;
    }

    @Override
    public boolean isVisible() {
        return getVisibility() == VISIBLE;
    }

    @Override
    public void setVerticalScroll(int scroll, boolean isScrolledOut) {
        if (!isScrolledOut) {
            setTranslationY(scroll);
        }
        setAlpha(isScrolledOut ? 0 : 1);
        if (getVisibility() != GONE) {
            AlphaUpdateListener.updateVisibility(this);
        }
    }

    @Override
    public Class<? extends FloatingHeaderRow> getTypeClass() {
        return LocalPredictionRowView.class;
    }

    @Override
    public View getFocusedChild() {
        return getChildAt(0);
    }
}
