package com.mendhak.gpslogger.ping;

import android.content.Context;
import android.content.DialogInterface;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.mendhak.gpslogger.R;

/** The "Map" choice under the track sketch: no map, OpenStreetMap, or the user's own tile address. */
public final class PingMapDialog {

    private PingMapDialog() {
    }

    /** Short name for the row under the sketch. Never the address: it may hold a key. */
    public static String label(Context context) {
        String mode = PingMap.mode(context);
        if (PingMap.OSM.equals(mode)) {
            return context.getString(R.string.ping_map_osm);
        }
        if (PingMap.CUSTOM.equals(mode)) {
            return context.getString(R.string.ping_map_own);
        }
        return context.getString(R.string.ping_map_off);
    }

    public static void show(final Context context, final Runnable onChanged) {
        String mode = PingMap.mode(context);
        int checked = PingMap.OSM.equals(mode) ? 1 : (PingMap.CUSTOM.equals(mode) ? 2 : 0);
        String[] items = new String[]{
                context.getString(R.string.ping_map_off),
                context.getString(R.string.ping_map_osm),
                context.getString(R.string.ping_map_own)};
        new AlertDialog.Builder(context)
                .setTitle(R.string.ping_map_title)
                .setSingleChoiceItems(items, checked, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        dialog.dismiss();
                        if (which == 0) {
                            PingMap.set(context, PingMap.OFF, null);
                            onChanged.run();
                        } else if (which == 1) {
                            confirmOsm(context, onChanged);
                        } else {
                            askAddress(context, onChanged);
                        }
                    }
                })
                .setNegativeButton(R.string.ping_cancel, null)
                .show();
    }

    private static void confirmOsm(final Context context, final Runnable onChanged) {
        new AlertDialog.Builder(context)
                .setTitle(R.string.ping_map_osm)
                .setMessage(R.string.ping_map_osm_note)
                .setNegativeButton(R.string.ping_cancel, null)
                .setPositiveButton(R.string.ping_map_use, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        PingMap.set(context, PingMap.OSM, null);
                        onChanged.run();
                    }
                })
                .show();
    }

    private static void askAddress(final Context context, final Runnable onChanged) {
        final EditText edit = new EditText(context);
        edit.setHint(R.string.ping_map_own_hint);
        edit.setText(PingMap.customTemplate(context));
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_VARIATION_URI | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        edit.setMinLines(2);
        int pad = (int) (20 * context.getResources().getDisplayMetrics().density);
        FrameLayout box = new FrameLayout(context);
        box.setPadding(pad, 0, pad, 0);
        box.addView(edit, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        final AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.ping_map_own)
                .setMessage(R.string.ping_map_own_note)
                .setView(box)
                .setNegativeButton(R.string.ping_cancel, null)
                .setPositiveButton(R.string.ping_save, null)
                .create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface d) {
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new android.view.View.OnClickListener() {
                    @Override
                    public void onClick(android.view.View v) {
                        String t = edit.getText().toString().trim();
                        if (!PingMap.isValidTemplate(t)) {
                            Toast.makeText(context, R.string.ping_map_own_bad, Toast.LENGTH_LONG).show();
                            return;
                        }
                        PingMap.set(context, PingMap.CUSTOM, t);
                        dialog.dismiss();
                        onChanged.run();
                    }
                });
            }
        });
        dialog.show();
    }
}
