/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * Stub of the generated SystemUI statsd logging class (audit item #5).
 * The non-quickstep sources reference only these LAUNCHER_UICHANGED user
 * type constants (from ItemInfo); no SysUiStatsLog.write() calls exist in
 * the base sources, so no logging methods are needed. Generic build only.
 */

package com.android.systemui.shared.system;

/** Stats-log constants used by the launcher (generic build only). */
public final class SysUiStatsLog {
    private SysUiStatsLog() {}

    public static final int LAUNCHER_UICHANGED__USER_TYPE__TYPE_UNKNOWN = 0;
    public static final int LAUNCHER_UICHANGED__USER_TYPE__TYPE_MAIN = 1;
    public static final int LAUNCHER_UICHANGED__USER_TYPE__TYPE_WORK = 2;
    public static final int LAUNCHER_UICHANGED__USER_TYPE__TYPE_CLONED = 3;
    public static final int LAUNCHER_UICHANGED__USER_TYPE__TYPE_PRIVATE = 4;
}
