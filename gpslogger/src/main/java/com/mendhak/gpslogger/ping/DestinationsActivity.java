package com.mendhak.gpslogger.ping;

import androidx.appcompat.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.mendhak.gpslogger.R;
import com.mendhak.gpslogger.common.PreferenceHelper;
import com.mendhak.gpslogger.common.Session;


/**
 * "Share with": pick where the points go (one of the destinations, or log only), add, edit or delete destinations.
 * Built in code, so there is one file to read. Destinations live only on this phone.
 */
public class DestinationsActivity extends AppCompatActivity {

    private DestinationStore store;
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
        store = new DestinationStore(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundResource(R.drawable.ping_background);

        TextView title = new TextView(this);
        title.setText("‹  " + getString(R.string.ping_share_with));
        title.setTextColor(color(R.color.ping_text_strong));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(title.getTypeface(), android.graphics.Typeface.BOLD);
        title.setPadding(dp(20), dp(18), dp(20), dp(14));
        title.setClickable(true);
        title.setContentDescription(getString(R.string.ping_share_with));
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
        listBox.setBackgroundColor(color(R.color.ping_card));
        content.addView(listBox, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView add = new TextView(this);
        add.setText("+  " + getString(R.string.ping_add_destination));
        add.setTextColor(color(R.color.ping_text_strong));
        add.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        add.setGravity(Gravity.CENTER);
        add.setBackgroundResource(R.drawable.ping_button_bg);
        add.setClickable(true);
        add.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                edit(null);
            }
        });
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        addLp.topMargin = dp(16);
        content.addView(add, addLp);

        TextView help = new TextView(this);
        help.setText(R.string.ping_destinations_help);
        help.setTextColor(color(R.color.ping_muted));
        help.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        help.setPadding(dp(4), dp(14), dp(4), 0);
        content.addView(help);

        setContentView(root);

        // Edge to edge: keep the content clear of the status bar and the navigation buttons.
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

    private void render() {
        listBox.removeAllViews();
        Destination chosen = store.selected();
        boolean sending = PreferenceHelper.getInstance().shouldLogToCustomUrl();

        for (final Destination d : store.list()) {
            boolean isChosen = sending && chosen != null && chosen.id.equals(d.id);
            listBox.addView(row(isChosen, d.name, d.shortUrl(), true, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    choose(d);
                }
            }, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    edit(d);
                }
            }));
        }

        boolean logOnlyChosen = !sending;
        listBox.addView(row(logOnlyChosen, getString(R.string.ping_log_only), getString(R.string.ping_log_only_hint), false, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choose(null);
            }
        }, null));
    }

    private View row(boolean selected, String name, String subtitle, boolean canEdit, View.OnClickListener onPick, View.OnClickListener onEdit) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(64));
        row.setPadding(dp(16), dp(10), dp(8), dp(10));
        row.setClickable(true);
        row.setOnClickListener(onPick);

        TextView radio = new TextView(this);
        radio.setText(selected ? "◉" : "○");
        radio.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        radio.setTextColor(selected ? color(R.color.ping_text_strong) : color(R.color.ping_muted));
        radio.setContentDescription(selected ? getString(R.string.ping_selected) : "");
        row.addView(radio, new LinearLayout.LayoutParams(dp(40), ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView nameView = new TextView(this);
        nameView.setText(name);
        nameView.setTextColor(color(R.color.ping_text_strong));
        nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        nameView.setTypeface(nameView.getTypeface(), android.graphics.Typeface.BOLD);
        nameView.setSingleLine(true);
        nameView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TextView sub = new TextView(this);
        sub.setText(subtitle);
        sub.setTextColor(color(R.color.ping_muted));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(nameView);
        texts.addView(sub);
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        if (canEdit) {
            TextView edit = new TextView(this);
            edit.setText(R.string.ping_edit);
            edit.setTextColor(color(R.color.ping_text));
            edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            edit.setTypeface(edit.getTypeface(), android.graphics.Typeface.BOLD);
            edit.setGravity(Gravity.CENTER);
            edit.setPadding(dp(14), 0, dp(14), 0);
            edit.setMinimumHeight(dp(48));
            edit.setClickable(true);
            edit.setOnClickListener(onEdit);
            row.addView(edit, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
        }
        return row;
    }

    private void choose(Destination d) {
        if (Session.getInstance().isStarted()) {
            // The running session keeps sending to where it started; the screens must never say otherwise.
            Toast.makeText(this, R.string.ping_stop_to_change, Toast.LENGTH_LONG).show();
            return;
        }
        store.select(d);
        finish();
    }

    // ---- add / edit / delete -------------------------------------------------------------------

    private EditText field(LinearLayout form, int hint, String value, boolean multiline, boolean password) {
        TextView label = new TextView(this);
        label.setText(hint);
        label.setTextColor(color(R.color.ping_muted));
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        label.setPadding(0, dp(10), 0, 0);
        form.addView(label);

        EditText edit = new EditText(this);
        edit.setText(value);
        edit.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        edit.setSingleLine(!multiline);
        int type = InputType.TYPE_CLASS_TEXT;
        if (password) {
            type |= InputType.TYPE_TEXT_VARIATION_PASSWORD;
        } else if (multiline) {
            type |= InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_VARIATION_URI;
        }
        if (!password && !multiline) {
            type |= InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS;
        }
        edit.setInputType(type);
        form.addView(edit, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return edit;
    }

    private void edit(final Destination existing) {
        final Destination d = existing == null ? new Destination() : existing;

        ScrollView scroll = new ScrollView(this);
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(4), dp(20), dp(8));
        scroll.addView(form);

        final EditText name = field(form, R.string.ping_dest_name, d.name, false, false);
        final EditText url = field(form, R.string.ping_dest_url, d.url, true, false);

        TextView methodLabel = new TextView(this);
        methodLabel.setText(R.string.ping_dest_method);
        methodLabel.setTextColor(color(R.color.ping_muted));
        methodLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        methodLabel.setPadding(0, dp(10), 0, 0);
        form.addView(methodLabel);
        final Spinner method = new Spinner(this);
        final String[] methods = new String[]{"GET", "POST"};
        method.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, methods));
        method.setSelection("POST".equalsIgnoreCase(d.method) ? 1 : 0);
        form.addView(method);

        final EditText body = field(form, R.string.ping_dest_body, d.body, true, false);
        final EditText headers = field(form, R.string.ping_dest_headers, d.headers, true, false);
        final EditText user = field(form, R.string.ping_dest_user, d.user, false, false);
        final EditText password = field(form, R.string.ping_dest_password, d.password, false, true);

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(existing == null ? R.string.ping_add_destination : R.string.ping_edit)
                .setView(scroll)
                .setNegativeButton(R.string.ping_cancel, null)
                .setPositiveButton(R.string.ping_save, null);
        if (existing != null) {
            builder.setNeutralButton(R.string.ping_delete, new DialogInterface.OnClickListener() {
                @Override
                public void onClick(DialogInterface dialog, int which) {
                    confirmDelete(existing);
                }
            });
        }
        final AlertDialog dialog = builder.create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface di) {
                // Own click handler, so the dialog stays open when something is missing.
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        String n = name.getText().toString().trim();
                        String u = url.getText().toString().trim();
                        if (n.isEmpty() || u.isEmpty()) {
                            Toast.makeText(DestinationsActivity.this, R.string.ping_dest_needs_url, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        d.name = n;
                        d.url = u;
                        d.method = methods[method.getSelectedItemPosition()];
                        d.body = body.getText().toString();
                        d.headers = headers.getText().toString();
                        d.user = user.getText().toString().trim();
                        d.password = password.getText().toString();
                        store.save(d);
                        dialog.dismiss();
                        render();
                    }
                });
            }
        });
        dialog.show();
    }

    private void confirmDelete(final Destination d) {
        new AlertDialog.Builder(this)
                .setMessage(getString(R.string.ping_delete_confirm, d.name))
                .setNegativeButton(R.string.ping_cancel, null)
                .setPositiveButton(R.string.ping_delete, new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        store.delete(d.id);
                        render();
                    }
                })
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }
}
