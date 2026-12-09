package com.mendhak.gpslogger.ping;

import android.content.Context;
import android.content.SharedPreferences;

import com.mendhak.gpslogger.R;
import com.mendhak.gpslogger.common.PreferenceHelper;
import com.mendhak.gpslogger.common.slf4j.Logs;

import org.json.JSONArray;
import org.json.JSONException;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The list of destinations and which one is chosen. The chosen one is copied into the custom URL settings, which is
 * what the logging service reads, so a change applies from the next start (a running session keeps its own).
 */
public class DestinationStore {

    private static final Logger LOG = Logs.of(DestinationStore.class);
    private static final String FILE = "ping_destinations";
    private static final String KEY_LIST = "list";
    private static final String KEY_SELECTED = "selected";
    private static final String KEY_MIGRATED = "migrated";

    private final SharedPreferences prefs;
    private final PreferenceHelper preferenceHelper = PreferenceHelper.getInstance();

    public DestinationStore(Context context) {
        this.prefs = context.getApplicationContext().getSharedPreferences(FILE, Context.MODE_PRIVATE);
        migrateOnce();
    }

    /** A custom URL typed before destinations existed becomes the first destination, already chosen. */
    private void migrateOnce() {
        if (prefs.getBoolean(KEY_MIGRATED, false)) {
            return;
        }
        SharedPreferences.Editor editor = prefs.edit().putBoolean(KEY_MIGRATED, true);
        String url = preferenceHelper.getCustomLoggingUrl();
        boolean wasSending = preferenceHelper.shouldLogToCustomUrl();
        boolean isDefaultUrl = url == null || url.trim().isEmpty() || url.startsWith("http://localhost/log?");
        if (wasSending && !isDefaultUrl) {
            Destination d = new Destination();
            d.id = UUID.randomUUID().toString();
            d.name = "Custom URL";
            d.url = url;
            d.method = preferenceHelper.getCustomLoggingHTTPMethod();
            d.body = preferenceHelper.getCustomLoggingHTTPBody();
            d.headers = preferenceHelper.getCustomLoggingHTTPHeaders();
            d.user = preferenceHelper.getCustomLoggingBasicAuthUsername();
            d.password = preferenceHelper.getCustomLoggingBasicAuthPasswordForService();
            List<Destination> list = new ArrayList<>();
            list.add(d);
            editor.putString(KEY_LIST, serialize(list));
            editor.putString(KEY_SELECTED, d.id);
        }
        editor.apply();
    }

    public List<Destination> list() {
        List<Destination> result = new ArrayList<>();
        String raw = prefs.getString(KEY_LIST, "[]");
        try {
            JSONArray array = new JSONArray(raw);
            for (int i = 0; i < array.length(); i++) {
                result.add(Destination.fromJson(array.getJSONObject(i)));
            }
        } catch (JSONException e) {
            LOG.error("Could not read the destinations", e);
        }
        return result;
    }

    private String serialize(List<Destination> list) {
        JSONArray array = new JSONArray();
        try {
            for (Destination d : list) {
                array.put(d.toJson());
            }
        } catch (JSONException e) {
            LOG.error("Could not write the destinations", e);
        }
        return array.toString();
    }

    public Destination get(String id) {
        for (Destination d : list()) {
            if (d.id.equals(id)) {
                return d;
            }
        }
        return null;
    }

    /** The chosen destination, or null for "Log only". */
    public Destination selected() {
        String id = prefs.getString(KEY_SELECTED, "");
        if (id.isEmpty()) {
            return null;
        }
        return get(id);
    }

    /** Adds a new destination (empty id) or replaces the one with the same id. Returns its id. */
    public String save(Destination d) {
        List<Destination> list = list();
        if (d.id == null || d.id.isEmpty()) {
            d.id = UUID.randomUUID().toString();
            list.add(d);
        } else {
            boolean found = false;
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).id.equals(d.id)) {
                    list.set(i, d);
                    found = true;
                    break;
                }
            }
            if (!found) {
                list.add(d);
            }
        }
        prefs.edit().putString(KEY_LIST, serialize(list)).apply();
        Destination chosen = selected();
        if (chosen != null && chosen.id.equals(d.id)) {
            apply(d);
        }
        return d.id;
    }

    public void delete(String id) {
        List<Destination> list = list();
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).id.equals(id)) {
                list.remove(i);
                break;
            }
        }
        SharedPreferences.Editor editor = prefs.edit().putString(KEY_LIST, serialize(list));
        Destination chosen = selected();
        if (chosen != null && chosen.id.equals(id)) {
            editor.putString(KEY_SELECTED, "");
            preferenceHelper.setShouldLogToCustomUrl(false);
        }
        editor.apply();
    }

    /** Chooses a destination, or "Log only" when d is null. */
    public void select(Destination d) {
        prefs.edit().putString(KEY_SELECTED, d == null ? "" : d.id).apply();
        if (d == null) {
            preferenceHelper.setShouldLogToCustomUrl(false);
        } else {
            apply(d);
        }
    }

    /** Copies the destination into the custom URL settings the service reads. */
    private void apply(Destination d) {
        preferenceHelper.setCustomLoggingUrl(d.url);
        preferenceHelper.setCustomLoggingHTTPMethod(d.method);
        preferenceHelper.setCustomLoggingHTTPBody(d.body);
        preferenceHelper.setCustomLoggingHTTPHeaders(d.headers);
        preferenceHelper.setCustomLoggingBasicAuthUsername(d.user);
        preferenceHelper.setCustomLoggingBasicAuthPassword(d.password);
        preferenceHelper.setShouldLogToCustomUrl(true);
    }

    /** What the Share screen calls the current destination. */
    public String currentName(Context context) {
        if (!preferenceHelper.shouldLogToCustomUrl()) {
            return context.getString(R.string.ping_log_only);
        }
        Destination d = selected();
        return d != null ? d.name : context.getString(R.string.ping_custom_url);
    }

    /** True when this destination is the one in use (sending, and chosen). */
    public boolean isCurrent(Destination d) {
        Destination chosen = selected();
        return preferenceHelper.shouldLogToCustomUrl() && chosen != null && chosen.id.equals(d.id);
    }
}
