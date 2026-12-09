package com.mendhak.gpslogger.ping;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * A named place the points are sent to: a snapshot of the custom URL settings (link, method, body, headers, login).
 * Stored only on the phone; nothing about a destination is ever part of the app's code.
 */
public class Destination {

    public String id = "";
    public String name = "";
    public String url = "";
    public String method = "GET";
    public String body = "";
    public String headers = "";
    public String user = "";
    public String password = "";
    /** Optional page that shows the track (for the «Open in …» link). Typed on the phone, never in the code. */
    public String mapUrl = "";

    public JSONObject toJson() throws JSONException {
        JSONObject o = new JSONObject();
        o.put("id", id);
        o.put("name", name);
        o.put("url", url);
        o.put("method", method);
        o.put("body", body);
        o.put("headers", headers);
        o.put("user", user);
        o.put("password", password);
        o.put("mapUrl", mapUrl);
        return o;
    }

    public static Destination fromJson(JSONObject o) {
        Destination d = new Destination();
        d.id = o.optString("id", "");
        d.name = o.optString("name", "");
        d.url = o.optString("url", "");
        d.method = o.optString("method", "GET");
        d.body = o.optString("body", "");
        d.headers = o.optString("headers", "");
        d.user = o.optString("user", "");
        d.password = o.optString("password", "");
        d.mapUrl = o.optString("mapUrl", "");
        return d;
    }

    /** The link without the scheme and without the query (which usually holds a key), for a list line. */
    public String shortUrl() {
        String u = url == null ? "" : url.trim();
        int scheme = u.indexOf("://");
        if (scheme >= 0) {
            u = u.substring(scheme + 3);
        }
        int query = u.indexOf('?');
        if (query >= 0) {
            u = u.substring(0, query);
        }
        return u;
    }
}
