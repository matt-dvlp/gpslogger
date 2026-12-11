package com.mendhak.gpslogger.ping;

import android.content.DialogInterface;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.mendhak.gpslogger.R;

import java.util.List;

/**
 * "Stops": a short list of named places in the order you will pass them. On the Share screen,
 * "Check in at …" sends a point with the stop's name and moves on to the next one. Stored only on this phone.
 */
public class StopsActivity extends AppCompatActivity {

    private PingRoute route;
    private LinearLayout listBox;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Back goes through the back dispatcher (manifest opts in to the new back handling): close this screen.
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finish();
            }
        });
        route = new PingRoute(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.ping_background);

        TextView title = new TextView(this);
        title.setText("‹  " + getString(R.string.ping_stops));
        title.setTextColor(color(R.color.ping_text_strong));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setPadding(dp(20), dp(18), dp(20), dp(14));
        title.setClickable(true);
        title.setContentDescription(getString(R.string.ping_stops));
        title.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        root.addView(title, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), 0, dp(16), dp(24));
        scroll.addView(content, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(listBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        content.addView(button("+  " + getString(R.string.ping_add_stop), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editName(-1, "");
            }
        }), buttonLp(16));
        content.addView(button(getString(R.string.ping_start_over), new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                route.startOver();
                render();
            }
        }), buttonLp(8));

        TextView help = new TextView(this);
        help.setText(R.string.ping_stops_help);
        help.setTextColor(color(R.color.ping_muted));
        help.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        help.setPadding(dp(4), dp(14), dp(4), 0);
        content.addView(help);

        setContentView(root);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        render();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private int color(int res) {
        return getResources().getColor(res);
    }

    private TextView button(String text, View.OnClickListener onClick) {
        TextView b = new TextView(this);
        b.setText(text);
        b.setTextColor(color(R.color.ping_text_strong));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        b.setGravity(Gravity.CENTER);
        b.setBackgroundResource(R.drawable.ping_button_bg);
        b.setClickable(true);
        b.setOnClickListener(onClick);
        return b;
    }

    private LinearLayout.LayoutParams buttonLp(int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        lp.topMargin = dp(topDp);
        return lp;
    }

    private void render() {
        listBox.removeAllViews();
        List<PingRoute.Stop> stops = route.list();
        int next = PingRoute.nextIndex(stops);

        if (stops.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText(R.string.ping_stops_empty);
            empty.setTextColor(color(R.color.ping_muted));
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            empty.setPadding(dp(4), dp(8), dp(4), dp(8));
            listBox.addView(empty);
            return;
        }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(color(R.color.ping_card));
        for (int i = 0; i < stops.size(); i++) {
            card.addView(row(i, stops.get(i), i == next, i == 0, i == stops.size() - 1));
        }
        listBox.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private View row(final int index, final PingRoute.Stop stop, boolean isNext, boolean first, boolean last) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(16), dp(4), dp(4), dp(4));
        row.setClickable(true);
        row.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                editName(index, stop.name);
            }
        });

        boolean done = stop.doneAt > 0;
        TextView mark = new TextView(this);
        // State is in the shape as well as the colour: ✓ reached, ● next, ○ still to come.
        mark.setText(done ? "✓" : (isNext ? "●" : "○"));
        mark.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        mark.setTextColor(done ? color(R.color.ping_green) : (isNext ? color(R.color.ping_text_strong) : color(R.color.ping_muted)));
        row.addView(mark, new LinearLayout.LayoutParams(dp(34), ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView name = new TextView(this);
        name.setText(stop.name.isEmpty() ? getString(R.string.ping_stop_unnamed) : stop.name);
        name.setTextColor(done ? color(R.color.ping_muted) : color(R.color.ping_text_strong));
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (!first) {
            row.addView(small("▲", getString(R.string.ping_move_up), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    route.move(index, -1);
                    render();
                }
            }));
        }
        if (!last) {
            row.addView(small("▼", getString(R.string.ping_move_down), new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    route.move(index, 1);
                    render();
                }
            }));
        }
        return row;
    }

    private TextView small(String glyph, String description, View.OnClickListener onClick) {
        TextView t = new TextView(this);
        t.setText(glyph);
        t.setContentDescription(description);
        t.setTextColor(color(R.color.ping_text));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        t.setGravity(Gravity.CENTER);
        t.setClickable(true);
        t.setOnClickListener(onClick);
        t.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return t;
    }

    /** Add (index -1) or rename; an empty name on an existing stop offers to delete it. */
    private void editName(final int index, String current) {
        final EditText input = new EditText(this);
        input.setText(current);
        input.setSelection(current.length());
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setHint(R.string.ping_stop_name);
        FrameHolder holder = new FrameHolder(this, input, dp(20));

        AlertDialog.Builder b = new AlertDialog.Builder(this)
                .setTitle(index < 0 ? R.string.ping_add_stop : R.string.ping_stop_name)
                .setView(holder.view)
                .setNegativeButton(R.string.ping_cancel, null)
                .setPositiveButton(R.string.ping_save, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String name = input.getText().toString().trim();
                        if (name.isEmpty()) {
                            return;
                        }
                        if (index < 0) {
                            route.add(name);
                        } else {
                            route.rename(index, name);
                        }
                        render();
                    }
                });
        if (index >= 0) {
            b.setNeutralButton(R.string.ping_delete, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    route.remove(index);
                    render();
                }
            });
        }
        b.show();
    }

    /** Pads the text field so it does not touch the dialog edges. */
    private static class FrameHolder {
        final LinearLayout view;

        FrameHolder(android.content.Context c, EditText input, int pad) {
            view = new LinearLayout(c);
            view.setPadding(pad, pad / 2, pad, 0);
            view.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }
}
