package com.mendhak.gpslogger.ping;

import android.content.Context;
import android.content.SharedPreferences;

import com.mendhak.gpslogger.common.slf4j.Logs;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;

/**
 * A route is an ordered list of named stops. Checking in at the next stop sends a point with the stop's name as
 * its note and moves the route on. Stored only on the phone.
 */
public class PingRoute {

    public static class Stop {
        public String name = "";
        /** Time of the check-in (ms), 0 while not reached. */
        public long doneAt = 0;
    }

    private static final Logger LOG = Logs.of(PingRoute.class);
    private static final String FILE = "ping_route";
    private static final String KEY_STOPS = "stops";
    private static final String KEY_SHOW = "show";

    private final SharedPreferences prefs;

    public PingRoute(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public List<Stop> list() {
        List<Stop> result = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY_STOPS, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                Stop s = new Stop();
                s.name = o.optString("name", "");
                s.doneAt = o.optLong("doneAt", 0);
                result.add(s);
            }
        } catch (JSONException e) {
            LOG.error("Could not read the route", e);
        }
        return result;
    }

    private void save(List<Stop> stops) {
        JSONArray array = new JSONArray();
        try {
            for (Stop s : stops) {
                JSONObject o = new JSONObject();
                o.put("name", s.name);
                o.put("doneAt", s.doneAt);
                array.put(o);
            }
        } catch (JSONException e) {
            LOG.error("Could not write the route", e);
        }
        prefs.edit().putString(KEY_STOPS, array.toString()).apply();
    }

    public boolean isShown() {
        return prefs.getBoolean(KEY_SHOW, true);
    }

    public void setShown(boolean shown) {
        prefs.edit().putBoolean(KEY_SHOW, shown).apply();
    }

    /** Index of the first stop not reached yet, or -1 when all are done (or there are none). */
    public static int nextIndex(List<Stop> stops) {
        for (int i = 0; i < stops.size(); i++) {
            if (stops.get(i).doneAt == 0) {
                return i;
            }
        }
        return -1;
    }

    public void add(String name) {
        List<Stop> stops = list();
        Stop s = new Stop();
        s.name = clean(name);
        stops.add(s);
        save(stops);
    }

    public void rename(int index, String name) {
        List<Stop> stops = list();
        if (index >= 0 && index < stops.size()) {
            stops.get(index).name = clean(name);
            save(stops);
        }
    }

    public void remove(int index) {
        List<Stop> stops = list();
        if (index >= 0 && index < stops.size()) {
            stops.remove(index);
            save(stops);
        }
    }

    public void move(int index, int delta) {
        List<Stop> stops = list();
        int to = index + delta;
        if (index >= 0 && index < stops.size() && to >= 0 && to < stops.size()) {
            Stop s = stops.remove(index);
            stops.add(to, s);
            save(stops);
        }
    }

    /** Marks the next stop as reached and returns its name, or null when there is none. */
    public String checkIn() {
        List<Stop> stops = list();
        int next = nextIndex(stops);
        if (next < 0) {
            return null;
        }
        stops.get(next).doneAt = System.currentTimeMillis();
        save(stops);
        return stops.get(next).name;
    }

    /** Forgets every check-in; the route starts again from the first stop. */
    public void startOver() {
        List<Stop> stops = list();
        for (Stop s : stops) {
            s.doneAt = 0;
        }
        save(stops);
    }

    private static String clean(String name) {
        String n = name == null ? "" : name.replaceAll("\\s+", " ").trim();
        if (n.length() > 40) {
            n = n.substring(0, 40);
        }
        return n;
    }
}
