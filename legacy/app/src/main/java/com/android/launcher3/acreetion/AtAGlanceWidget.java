package com.android.launcher3.acreetion;

import android.app.AlarmManager;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract;
import android.widget.RemoteViews;

import com.android.launcher3.R;

import java.text.DateFormat;
import java.util.Calendar;
import java.util.Date;

/** At A Glance Lite for the legacy launcher: date + next calendar event + next
 *  alarm, all read on-device (CalendarContract / AlarmManager, both API 21).
 *  No network, no Google services. */
public class AtAGlanceWidget extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) {
            RemoteViews v = new RemoteViews(context.getPackageName(), R.layout.at_a_glance_widget);
            v.setTextViewText(R.id.aag_date,
                    DateFormat.getDateInstance(DateFormat.FULL).format(new Date()));
            v.setTextViewText(R.id.aag_event, nextEvent(context));
            v.setTextViewText(R.id.aag_alarm, nextAlarm(context));
            mgr.updateAppWidget(id, v);
        }
    }

    private String nextEvent(Context context) {
        try {
            long now = System.currentTimeMillis();
            Uri.Builder b = CalendarContract.Instances.CONTENT_URI.buildUpon();
            ContentUris.appendId(b, now);
            ContentUris.appendId(b, now + 7L * 24 * 3600 * 1000);
            Cursor c = context.getContentResolver().query(b.build(),
                    new String[]{CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN},
                    null, null, CalendarContract.Instances.BEGIN + " ASC");
            if (c != null) {
                try {
                    if (c.moveToFirst()) {
                        return c.getString(0) + " -- " + DateFormat.getDateTimeInstance(
                                DateFormat.SHORT, DateFormat.SHORT).format(new Date(c.getLong(1)));
                    }
                } finally { c.close(); }
            }
        } catch (Exception e) { /* permission or provider absent: fall through */ }
        return "No upcoming events";
    }

    private String nextAlarm(Context context) {
        try {
            AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            AlarmManager.AlarmClockInfo info = am.getNextAlarmClock();
            if (info != null) {
                return "Alarm: " + DateFormat.getTimeInstance(DateFormat.SHORT)
                        .format(new Date(info.getTriggerTime()));
            }
        } catch (Exception e) { /* fall through */ }
        return "No alarm set";
    }
}
