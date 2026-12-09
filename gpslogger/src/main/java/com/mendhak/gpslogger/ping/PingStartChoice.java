package com.mendhak.gpslogger.ping;

import com.mendhak.gpslogger.common.PreferenceHelper;

/**
 * "How long" for the NEXT session, shared by the simple and the complete view so the choice survives switching
 * between them. It is used up when sharing starts: the next session begins from "No limit" again.
 */
public class PingStartChoice {

    private static int minutes = 0;
    private static String at = "";

    public static int minutes() {
        return minutes;
    }

    public static String at() {
        return at;
    }

    public static boolean isNoLimit() {
        return minutes == 0 && at.isEmpty();
    }

    public static void choose(int newMinutes, String newAt) {
        minutes = newMinutes;
        at = newAt == null ? "" : newAt;
    }

    /** Hands the choice to the logging service as the one-shot request, then forgets it. */
    public static void applyAndForget() {
        PreferenceHelper preferenceHelper = PreferenceHelper.getInstance();
        if (!isNoLimit()) {
            preferenceHelper.setNextAutoStopRequest(minutes, at);
        } else {
            preferenceHelper.clearNextAutoStopRequest();
        }
        minutes = 0;
        at = "";
    }
}
