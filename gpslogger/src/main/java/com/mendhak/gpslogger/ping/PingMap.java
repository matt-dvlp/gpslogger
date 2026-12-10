package com.mendhak.gpslogger.ping;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

/**
 * The choice of map under the track sketch: no map (default), the public OpenStreetMap tiles, or the user's own
 * tile address. The address may hold the user's own key, so it lives only here, in the app's private storage:
 * never in the code, never in the profile or settings files, never in the log, never shown in a summary.
 */
public final class PingMap {

    public static final String OFF = "off";
    public static final String OSM = "osm";
    public static final String CUSTOM = "custom";

    private static final String OSM_TEMPLATE = "https://tile.openstreetmap.org/{z}/{x}/{y}.png";

    private PingMap() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences("ping_map", Context.MODE_PRIVATE);
    }

    public static String mode(Context context) {
        String m = prefs(context).getString("mode", OFF);
        return OSM.equals(m) || CUSTOM.equals(m) ? m : OFF;
    }

    /** The saved own address, for editing. Not for display anywhere but the edit box. */
    public static String customTemplate(Context context) {
        return prefs(context).getString("template", "");
    }

    public static void set(Context context, String mode, String template) {
        SharedPreferences.Editor e = prefs(context).edit().putString("mode", mode);
        if (template != null) {
            e.putString("template", template);
        }
        e.apply();
    }

    /** An https address with the three places for zoom, column and row. */
    public static boolean isValidTemplate(String t) {
        return t != null && t.startsWith("https://") && t.contains("{z}") && t.contains("{x}") && t.contains("{y}")
                && Uri.parse(t.replace("{z}", "0").replace("{x}", "0").replace("{y}", "0")).getHost() != null;
    }

    /** The address to fetch tiles from now, or null when the map is off or the own address is not usable. */
    public static String activeTemplate(Context context) {
        String m = mode(context);
        if (OSM.equals(m)) {
            return OSM_TEMPLATE;
        }
        if (CUSTOM.equals(m)) {
            String t = customTemplate(context);
            return isValidTemplate(t) ? t : null;
        }
        return null;
    }

    /** The credit line to draw on the map. For an own address only the host is shown, never the key. */
    public static String credit(Context context) {
        String m = mode(context);
        if (OSM.equals(m)) {
            return "© OpenStreetMap contributors";
        }
        if (CUSTOM.equals(m)) {
            String t = customTemplate(context);
            if (isValidTemplate(t)) {
                String host = Uri.parse(t.replace("{z}", "0").replace("{x}", "0").replace("{y}", "0")).getHost();
                return host == null ? "" : host;
            }
        }
        return "";
    }
}
