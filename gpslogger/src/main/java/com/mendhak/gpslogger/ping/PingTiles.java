package com.mendhak.gpslogger.ping;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;

import com.mendhak.gpslogger.BuildConfig;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/**
 * Map tiles for the track sketch. Only the tiles on screen are fetched (no look-ahead, no pre-loading), two
 * at a time, and each is kept on disk for at least 7 days so looking again costs nothing.
 * The address is never written to the log: it can hold the user's own key.
 */
public final class PingTiles {

    private static final long KEEP_MS = 7L * 24 * 3600 * 1000;
    private static final long RETRY_MS = 60 * 1000;
    private static final int MAX_TILE_BYTES = 512 * 1024;
    private static final long MAX_DISK_BYTES = 20L * 1024 * 1024;

    private static final LruCache<String, Bitmap> MEMORY = new LruCache<>(48);
    private static final Set<String> IN_FLIGHT = java.util.Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());
    private static final ConcurrentHashMap<String, Long> FAILED = new ConcurrentHashMap<>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Runnable listener;
    private static int writes = 0;

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2, new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "ping-tiles");
            t.setDaemon(true);
            return t;
        }
    });

    private PingTiles() {
    }

    /** Called (on the main thread) whenever a tile arrives; the sketch redraws. Pass null to stop. */
    public static void setListener(Runnable onTile) {
        listener = onTile;
    }

    /**
     * The tile if it is at hand; otherwise null, and it is fetched in the background (once) and the listener
     * is told when it arrives.
     */
    public static Bitmap get(Context context, String template, int z, int x, int y) {
        final String key = Integer.toHexString(template.hashCode()) + "/" + z + "/" + x + "/" + y;
        Bitmap hit = MEMORY.get(key);
        if (hit != null) {
            return hit;
        }
        Long failedAt = FAILED.get(key);
        if (failedAt != null && System.currentTimeMillis() - failedAt < RETRY_MS) {
            return null;
        }
        if (!IN_FLIGHT.add(key)) {
            return null;
        }
        final Context app = context.getApplicationContext();
        final String url = template.replace("{z}", String.valueOf(z)).replace("{x}", String.valueOf(x)).replace("{y}", String.valueOf(y));
        final File file = new File(app.getCacheDir(), "ping_tiles/" + Integer.toHexString(template.hashCode()) + "/" + z + "/" + x + "/" + y + ".png");
        POOL.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    Bitmap bmp = null;
                    if (file.exists() && System.currentTimeMillis() - file.lastModified() < KEEP_MS) {
                        bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
                    }
                    if (bmp == null) {
                        byte[] bytes = download(url);
                        if (bytes != null) {
                            bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                            if (bmp != null) {
                                save(app, file, bytes);
                            }
                        }
                    }
                    if (bmp == null && file.exists()) {
                        // Out of date but better than nothing when the network failed.
                        bmp = BitmapFactory.decodeFile(file.getAbsolutePath());
                    }
                    if (bmp != null) {
                        MEMORY.put(key, bmp);
                        FAILED.remove(key);
                        notifyListener();
                    } else {
                        FAILED.put(key, System.currentTimeMillis());
                    }
                } catch (Throwable t) {
                    // No message and no address: either can carry the user's key.
                    FAILED.put(key, System.currentTimeMillis());
                } finally {
                    IN_FLIGHT.remove(key);
                }
            }
        });
        return null;
    }

    private static void notifyListener() {
        final Runnable l = listener;
        if (l != null) {
            MAIN.post(l);
        }
    }

    private static byte[] download(String address) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(address).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            // A name that says what this is, as the map providers ask for (never a library default).
            c.setRequestProperty("User-Agent", "Ping/" + BuildConfig.VERSION_NAME + " (Android; app.waymark.sender)");
            if (c.getResponseCode() != 200) {
                return null;
            }
            InputStream in = c.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_TILE_BYTES) {
                    return null;
                }
            }
            return out.toByteArray();
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) {
                c.disconnect();
            }
        }
    }

    private static void save(Context app, File file, byte[] bytes) {
        try {
            File dir = file.getParentFile();
            if (dir != null && !dir.exists()) {
                dir.mkdirs();
            }
            FileOutputStream out = new FileOutputStream(file);
            try {
                out.write(bytes);
            } finally {
                out.close();
            }
            boolean prune;
            synchronized (PingTiles.class) {
                prune = ++writes % 40 == 0;
            }
            if (prune) {
                prune(new File(app.getCacheDir(), "ping_tiles"));
            }
        } catch (Exception ignored) {
            // The tile still draws from memory.
        }
    }

    /** Keeps the tile folder under its limit by removing the oldest tiles. */
    private static void prune(File root) {
        final java.util.ArrayList<File> all = new java.util.ArrayList<>();
        collect(root, all);
        long total = 0;
        for (File f : all) {
            total += f.length();
        }
        if (total <= MAX_DISK_BYTES) {
            return;
        }
        File[] sorted = all.toArray(new File[0]);
        Arrays.sort(sorted, new Comparator<File>() {
            @Override
            public int compare(File a, File b) {
                return Long.compare(a.lastModified(), b.lastModified());
            }
        });
        for (File f : sorted) {
            if (total <= MAX_DISK_BYTES * 3 / 4) {
                break;
            }
            long len = f.length();
            if (f.delete()) {
                total -= len;
            }
        }
    }

    private static void collect(File dir, java.util.List<File> out) {
        File[] children = dir.listFiles();
        if (children == null) {
            return;
        }
        for (File f : children) {
            if (f.isDirectory()) {
                collect(f, out);
            } else {
                out.add(f);
            }
        }
    }
}
