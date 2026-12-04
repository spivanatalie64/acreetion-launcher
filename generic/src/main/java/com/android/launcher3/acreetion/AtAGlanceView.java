/*
 * Acreetion Launcher -- At A Glance (generic variant, issue #2).
 *
 * A Pixel-style At A Glance row for the top of the first home screen,
 * inflated by Workspace as the first-page pinned item (the generic
 * BuildConfig sets QSB_ON_FIRST_SCREEN=true and the generic overlay
 * replaces search_container_workspace.xml with this view).
 *
 * Data is ON-DEVICE ONLY:
 *   - date/time from the system clock,
 *   - the next calendar event from the system CalendarContract provider
 *     (requires the user-granted READ_CALENDAR runtime permission),
 *   - the next alarm from AlarmManager.
 * There is no network access, no Google app / Play Services dependency,
 * and nothing is collected or sent anywhere.
 *
 * Weather is intentionally absent: generic Android has no on-device,
 * no-Google weather source. The only alternatives (a weather web API)
 * would send the user's location off the device, which issue #2 forbids
 * ("Nothing about the user is collected or sent anywhere").
 */
package com.android.launcher3.acreetion;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.android.launcher3.R;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class AtAGlanceView extends LinearLayout {

    private static final int PERMISSION_REQUEST_CODE = 9042;
    private static final long REFRESH_INTERVAL_MS = TimeUnit.MINUTES.toMillis(5);

    private final TextView mDateView;
    private final TextView mDetailView;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private boolean mAttached = false;
    private boolean mCalendarObserverRegistered = false;

    private final Runnable mRefreshRunnable = new Runnable() {
        @Override
        public void run() {
            refresh();
            if (mAttached) {
                mHandler.postDelayed(this, REFRESH_INTERVAL_MS);
            }
        }
    };

    private final BroadcastReceiver mTimeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };

    private final ContentObserver mCalendarObserver = new ContentObserver(mHandler) {
        @Override
        public void onChange(boolean selfChange) {
            refresh();
        }
    };

    public AtAGlanceView(Context context) {
        this(context, null);
    }

    public AtAGlanceView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_VERTICAL);
        int padH = (int) (20 * getResources().getDisplayMetrics().density);
        setPadding(padH, 0, padH, 0);

        mDateView = new TextView(context);
        mDateView.setTextColor(Color.WHITE);
        mDateView.setTextSize(19);
        mDateView.setShadowLayer(3, 0, 1, Color.argb(160, 0, 0, 0));
        addView(mDateView);

        mDetailView = new TextView(context);
        mDetailView.setTextColor(Color.WHITE);
        mDetailView.setTextSize(13.5f);
        mDetailView.setShadowLayer(3, 0, 1, Color.argb(160, 0, 0, 0));
        mDetailView.setPadding(0, (int) (2 * getResources().getDisplayMetrics().density), 0, 0);
        addView(mDetailView);

        setOnClickListener(v -> onGlanceClicked());
        refresh();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        mAttached = true;
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_TIME_TICK);
        filter.addAction(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        getContext().registerReceiver(mTimeReceiver, filter);
        registerCalendarObserverIfPermitted();
        mHandler.postDelayed(mRefreshRunnable, REFRESH_INTERVAL_MS);
        refresh();
    }

    @Override
    protected void onDetachedFromWindow() {
        mAttached = false;
        mHandler.removeCallbacks(mRefreshRunnable);
        try {
            getContext().unregisterReceiver(mTimeReceiver);
        } catch (IllegalArgumentException ignored) {
        }
        if (mCalendarObserverRegistered) {
            getContext().getContentResolver().unregisterContentObserver(mCalendarObserver);
            mCalendarObserverRegistered = false;
        }
        super.onDetachedFromWindow();
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        if (isVisible) {
            refresh();
        }
    }

    private boolean hasCalendarPermission() {
        return getContext().checkSelfPermission(Manifest.permission.READ_CALENDAR)
                == PackageManager.PERMISSION_GRANTED;
    }

    /**
     * Registers the calendar observer ONLY when READ_CALENDAR is already
     * granted. Registering it without the permission throws
     * SecurityException from the Calendar provider (found in emulator
     * testing 2026-12-03: crash loop on fresh install, before the user
     * could ever tap to grant). Re-checked on every refresh, so the
     * observer starts working as soon as the permission is granted.
     */
    private void registerCalendarObserverIfPermitted() {
        if (!mAttached || mCalendarObserverRegistered || !hasCalendarPermission()) {
            return;
        }
        try {
            getContext().getContentResolver().registerContentObserver(
                    CalendarContract.Events.CONTENT_URI, true, mCalendarObserver);
            mCalendarObserverRegistered = true;
        } catch (SecurityException ignored) {
            // Permission revoked between check and register; stay unregistered.
        }
    }

    /** Recomputes date + next event / next alarm from on-device sources. */
    public void refresh() {
        registerCalendarObserverIfPermitted();
        Context context = getContext();
        Date now = new Date();
        mDateView.setText(new SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now));

        if (!hasCalendarPermission()) {
            mDetailView.setText(R.string.acreetion_glance_tap_for_calendar);
            return;
        }

        String nextEvent = queryNextEvent(context, now.getTime());
        if (nextEvent != null) {
            mDetailView.setText(nextEvent);
            return;
        }

        AlarmManager alarmManager = context.getSystemService(AlarmManager.class);
        AlarmManager.AlarmClockInfo nextAlarm =
                alarmManager != null ? alarmManager.getNextAlarmClock() : null;
        if (nextAlarm != null) {
            String time = DateFormat.getTimeFormat(context)
                    .format(new Date(nextAlarm.getTriggerTime()));
            mDetailView.setText(context.getString(
                    R.string.acreetion_glance_next_alarm, time));
        } else {
            mDetailView.setText("");
        }
    }

    private String queryNextEvent(Context context, long nowMs) {
        long horizon = nowMs + TimeUnit.DAYS.toMillis(7);
        String[] projection = {
                CalendarContract.Instances.TITLE,
                CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END,
                CalendarContract.Instances.ALL_DAY,
        };
        try (Cursor cursor = CalendarContract.Instances.query(
                context.getContentResolver(), projection, nowMs, horizon)) {
            if (cursor == null) {
                return null;
            }
            while (cursor.moveToNext()) {
                String title = cursor.getString(0);
                long begin = cursor.getLong(1);
                long end = cursor.getLong(2);
                boolean allDay = cursor.getInt(3) != 0;
                if (end <= nowMs || title == null) {
                    continue;
                }
                if (allDay) {
                    String day = new SimpleDateFormat("EEE", Locale.getDefault())
                            .format(new Date(begin));
                    return context.getString(
                            R.string.acreetion_glance_event_all_day, day, title);
                }
                String time = DateFormat.getTimeFormat(context).format(new Date(begin));
                boolean today = android.text.format.DateUtils.isToday(begin);
                if (today) {
                    return context.getString(
                            R.string.acreetion_glance_event_today, time, title);
                }
                String day = new SimpleDateFormat("EEE", Locale.getDefault())
                        .format(new Date(begin));
                return context.getString(
                        R.string.acreetion_glance_event_day, day, time, title);
            }
        } catch (Exception e) {
            // Calendar provider unavailable / permission raced away: show nothing
            // rather than crashing the home screen.
            return null;
        }
        return null;
    }

    private void onGlanceClicked() {
        Context context = getContext();
        if (!hasCalendarPermission()) {
            Activity activity = findActivity(context);
            if (activity != null) {
                activity.requestPermissions(
                        new String[]{Manifest.permission.READ_CALENDAR},
                        PERMISSION_REQUEST_CODE);
            }
            return;
        }
        Intent intent = new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_APP_CALENDAR)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (intent.resolveActivity(context.getPackageManager()) == null) {
            intent = new Intent(Intent.ACTION_VIEW,
                    CalendarContract.Events.CONTENT_URI)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        }
        try {
            context.startActivity(intent);
        } catch (Exception ignored) {
        }
    }

    private static Activity findActivity(Context context) {
        Context ctx = context;
        while (ctx instanceof ContextWrapper) {
            if (ctx instanceof Activity) {
                return (Activity) ctx;
            }
            ctx = ((ContextWrapper) ctx).getBaseContext();
        }
        return null;
    }
}
