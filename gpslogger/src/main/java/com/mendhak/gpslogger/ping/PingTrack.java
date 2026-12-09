package com.mendhak.gpslogger.ping;

import android.location.Location;

import com.mendhak.gpslogger.common.AppSettings;
import com.mendhak.gpslogger.common.slf4j.Logs;

import org.slf4j.Logger;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * The points of the current (or last) track, kept in a small file so the Share screen can sketch them.
 * The logging service adds every point it records; a new share clears it. One line per point: time,lat,lon.
 */
public class PingTrack {

    private static final Logger LOG = Logs.of(PingTrack.class);
    private static final long MAX_BYTES = 300000;

    private static File file() {
        return new File(AppSettings.getInstance().getApplicationContext().getFilesDir(), "ping_track.csv");
    }

    public static synchronized void add(Location loc) {
        if (loc == null) {
            return;
        }
        try {
            File f = file();
            if (f.length() > MAX_BYTES) {
                trimToLastHalf(f);
            }
            FileWriter w = new FileWriter(f, true);
            try {
                w.write(loc.getTime() + "," + loc.getLatitude() + "," + loc.getLongitude() + "\n");
            } finally {
                w.close();
            }
        } catch (IOException e) {
            LOG.error("Could not save the track point", e);
        }
    }

    public static synchronized void clear() {
        File f = file();
        if (f.exists() && !f.delete()) {
            LOG.warn("Could not clear the track file");
        }
    }

    /** Each entry is {time (ms), latitude, longitude}, oldest first. */
    public static synchronized List<double[]> read() {
        List<double[]> points = new ArrayList<>();
        File f = file();
        if (!f.exists()) {
            return points;
        }
        try {
            BufferedReader r = new BufferedReader(new FileReader(f));
            try {
                String line;
                while ((line = r.readLine()) != null) {
                    String[] p = line.split(",");
                    if (p.length == 3) {
                        try {
                            points.add(new double[]{Double.parseDouble(p[0]), Double.parseDouble(p[1]), Double.parseDouble(p[2])});
                        } catch (NumberFormatException ignored) {
                            // a half-written last line: skip it
                        }
                    }
                }
            } finally {
                r.close();
            }
        } catch (IOException e) {
            LOG.error("Could not read the track file", e);
        }
        return points;
    }

    private static void trimToLastHalf(File f) throws IOException {
        List<double[]> all = read();
        int from = all.size() / 2;
        FileWriter w = new FileWriter(f, false);
        try {
            for (int i = from; i < all.size(); i++) {
                double[] p = all.get(i);
                w.write((long) p[0] + "," + p[1] + "," + p[2] + "\n");
            }
        } finally {
            w.close();
        }
    }
}
