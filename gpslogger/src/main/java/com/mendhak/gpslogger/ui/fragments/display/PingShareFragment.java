package com.mendhak.gpslogger.ui.fragments.display;

import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import com.mendhak.gpslogger.GpsMainActivity;
import com.mendhak.gpslogger.R;
import com.mendhak.gpslogger.common.AutoStop;
import com.mendhak.gpslogger.common.EventBusHook;
import com.mendhak.gpslogger.common.PreferenceHelper;
import com.mendhak.gpslogger.common.Session;
import com.mendhak.gpslogger.common.events.CommandEvents;
import com.mendhak.gpslogger.common.events.ServiceEvents;
import com.mendhak.gpslogger.ping.DestinationStore;
import com.mendhak.gpslogger.ping.DestinationsActivity;
import com.mendhak.gpslogger.ping.PingStartChoice;
import com.mendhak.gpslogger.ui.components.PingRingView;

import java.util.Calendar;

import de.greenrobot.event.EventBus;

/**
 * Ping's "Share" screen, simple view: am I sharing, until when, with whom.
 * Tap the ring to start, hold it to stop. The timer chips apply to the next session only (never remembered).
 */
public class PingShareFragment extends GenericViewFragment {

    private final PreferenceHelper preferenceHelper = PreferenceHelper.getInstance();
    private final Session session = Session.getInstance();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private View root;
    private PingRingView ring;
    private TextView state, ringBig, ringSmall, caption, hint, shareWith;
    private View idleChips, liveChips;
    private TextView chipNoLimit, chipOneHour, chipThreeHours, chipUntil;
    private TextView btnOnePoint, btnSendLog;

    private DestinationStore store;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            if (session.isStarted()) {
                handler.postDelayed(this, 1000);
            }
        }
    };

    public static PingShareFragment newInstance() {
        PingShareFragment fragment = new PingShareFragment();
        fragment.setArguments(new Bundle());
        return fragment;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_ping_share, container, false);

        // The chips already ask "how long", so the question list must not appear as well.
        skipHowLongDialog = true;
        store = new DestinationStore(getActivity());

        state = root.findViewById(R.id.pingState);
        ring = root.findViewById(R.id.pingRing);
        ringBig = root.findViewById(R.id.pingRingBig);
        ringSmall = root.findViewById(R.id.pingRingSmall);
        caption = root.findViewById(R.id.pingCaption);
        hint = root.findViewById(R.id.pingHint);
        shareWith = root.findViewById(R.id.pingShareWith);
        idleChips = root.findViewById(R.id.pingIdleChips);
        liveChips = root.findViewById(R.id.pingLiveChips);
        chipNoLimit = root.findViewById(R.id.chipNoLimit);
        chipOneHour = root.findViewById(R.id.chipOneHour);
        chipThreeHours = root.findViewById(R.id.chipThreeHours);
        chipUntil = root.findViewById(R.id.chipUntil);
        btnOnePoint = root.findViewById(R.id.btnOnePoint);
        btnSendLog = root.findViewById(R.id.btnSendLog);

        View ringBox = root.findViewById(R.id.pingRingBox);
        ringBox.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (session.isStarted()) {
                    // A tap is too easy to do by accident when taking the phone out.
                    Toast.makeText(getActivity(), R.string.ping_hold_to_stop, Toast.LENGTH_SHORT).show();
                } else {
                    startSharing();
                }
            }
        });
        ringBox.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (session.isStarted()) {
                    requestToggleLogging();
                    return true;
                }
                return false;
            }
        });

        chipNoLimit.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choose(0, "");
            }
        });
        chipOneHour.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choose(60, "");
            }
        });
        chipThreeHours.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                choose(180, "");
            }
        });
        chipUntil.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTime();
            }
        });

        root.findViewById(R.id.chipChange).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                main().changeStopTimer();
            }
        });
        root.findViewById(R.id.chipPlus30).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                extendBy(30);
            }
        });
        root.findViewById(R.id.chipPlus1h).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                extendBy(60);
            }
        });

        root.findViewById(R.id.pingShareRow).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(getActivity(), DestinationsActivity.class));
            }
        });

        root.findViewById(R.id.pingCompleteLink).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                main().showView(1);
            }
        });

        root.findViewById(R.id.btnNote).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                main().annotate();
            }
        });
        btnOnePoint.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (btnOnePoint.isEnabled()) {
                    main().logSinglePoint();
                }
            }
        });
        btnSendLog.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (btnSendLog.isEnabled()) {
                    main().forceAutoSendNow();
                }
            }
        });

        refresh();
        return root;
    }

    private GpsMainActivity main() {
        return (GpsMainActivity) getActivity();
    }

    @Override
    public void onResume() {
        super.onResume();
        handler.removeCallbacks(tick);
        refresh();
        if (session.isStarted()) {
            handler.postDelayed(tick, 1000);
        }
    }

    @Override
    public void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        handler.removeCallbacks(tick);
        super.onDestroyView();
    }

    // ---- actions -------------------------------------------------------------------------------

    private void choose(int minutes, String at) {
        PingStartChoice.choose(minutes, at);
        refresh();
    }

    private void pickTime() {
        Calendar now = Calendar.getInstance();
        TimePickerDialog dialog = new TimePickerDialog(getActivity(), new TimePickerDialog.OnTimeSetListener() {
            @Override
            public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                choose(0, AutoStop.formatTimeOfDay(hourOfDay, minute));
            }
        }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), DateFormat.is24HourFormat(getActivity()));
        dialog.show();
    }

    private void startSharing() {
        // The choice is used up by this session; the next one starts from "No limit" again.
        PingStartChoice.applyAndForget();
        requestToggleLogging();
    }

    /** Pushes the running session's deadline further out. */
    private void extendBy(int minutes) {
        if (!session.isStarted()) {
            return;
        }
        long deadline = preferenceHelper.getAutoStopDeadline();
        long now = System.currentTimeMillis();
        int total = minutes;
        if (deadline > now) {
            total += (int) Math.ceil((deadline - now) / 60000.0);
        }
        preferenceHelper.setNextAutoStopRequest(total, "");
        EventBus.getDefault().post(new CommandEvents.ApplyAutoStopRequest());
        // The service updates the stored deadline a moment later; the next tick shows it.
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                refresh();
            }
        }, 400);
    }

    // ---- events --------------------------------------------------------------------------------

    @EventBusHook
    public void onEventMainThread(ServiceEvents.LoggingStatus loggingStatus) {
        handler.removeCallbacks(tick);
        refresh();
        if (loggingStatus.loggingStarted) {
            handler.postDelayed(tick, 1000);
        }
    }

    @EventBusHook
    public void onEventMainThread(ServiceEvents.LocationUpdate locationUpdate) {
        refresh();
    }

    @EventBusHook
    public void onEventMainThread(ServiceEvents.WaitingForLocation waitingForLocation) {
        refresh();
    }

    // ---- drawing -------------------------------------------------------------------------------

    private void refresh() {
        if (!isAdded() || root == null) {
            return;
        }

        boolean started = session.isStarted();
        boolean sending = preferenceHelper.shouldLogToCustomUrl();
        long now = System.currentTimeMillis();
        long deadline = started ? preferenceHelper.getAutoStopDeadline() : 0;

        // Destination
        shareWith.setText(store.currentName(getActivity()));

        // Chips
        idleChips.setVisibility(started ? View.GONE : View.VISIBLE);
        liveChips.setVisibility(started ? View.VISIBLE : View.GONE);
        chipNoLimit.setSelected(PingStartChoice.isNoLimit());
        chipOneHour.setSelected(PingStartChoice.minutes() == 60);
        chipThreeHours.setSelected(PingStartChoice.minutes() == 180);
        boolean untilChosen = !PingStartChoice.at().isEmpty();
        chipUntil.setSelected(untilChosen);
        chipUntil.setText(untilChosen ? getString(R.string.ping_chip_until_at, PingStartChoice.at()) : getString(R.string.ping_chip_until));

        // Actions that only make sense in one state (same rules as the old bottom toolbar)
        btnOnePoint.setEnabled(!started);
        btnSendLog.setEnabled(started);

        if (!started) {
            state.setText(sending ? R.string.ping_state_not_sharing : R.string.ping_state_not_logging);
            state.setTextColor(getResources().getColor(R.color.ping_muted));
            ring.setState(false, 1f);
            ringBig.setTextSize(44);
            ringBig.setText(R.string.ping_start);
            ringSmall.setText("");
            caption.setText(R.string.ping_tap_to_start);
            hint.setText("");
            return;
        }

        state.setText(sending ? R.string.ping_state_sharing : R.string.ping_state_logging);
        state.setTextColor(getResources().getColor(R.color.ping_green));

        if (deadline > now) {
            long left = deadline - now;
            long total = Math.max(deadline - session.getStartTimeStamp(), left);
            ring.setState(true, (float) left / (float) total);

            ringBig.setTextSize(44);
            long minutesLeft = (left + 59999) / 60000;
            if (minutesLeft >= 60) {
                ringBig.setText(String.format("%d:%02d", minutesLeft / 60, minutesLeft % 60));
                ringSmall.setText(R.string.ping_left);
            } else {
                ringBig.setText(minutesLeft <= 1 ? "<1" : String.valueOf(minutesLeft));
                ringSmall.setText(R.string.ping_min_left);
            }

            int flags = DateUtils.FORMAT_SHOW_TIME;
            if (!DateUtils.isToday(deadline)) {
                flags |= DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY;
            }
            caption.setText(getString(R.string.ping_stops_at, DateUtils.formatDateTime(getActivity(), deadline, flags)));
        } else {
            // No timer: the ring is full.
            ring.setState(true, 1f);
            ringBig.setTextSize(26);
            ringBig.setText(R.string.ping_state_sharing);
            ringSmall.setText(R.string.ping_ring_no_limit);
            caption.setText(getString(R.string.ping_since,
                    DateUtils.formatDateTime(getActivity(), session.getStartTimeStamp(), DateUtils.FORMAT_SHOW_TIME)));
        }

        if (session.isWaitingForLocation()) {
            hint.setText(getString(R.string.ping_waiting_gps) + " · " + getString(R.string.ping_hold_to_stop));
        } else if (session.getLatestTimeStamp() > 0) {
            hint.setText(getString(R.string.ping_last_point,
                    DateUtils.formatDateTime(getActivity(), session.getLatestTimeStamp(), DateUtils.FORMAT_SHOW_TIME))
                    + " · " + getString(R.string.ping_hold_to_stop));
        } else {
            hint.setText(R.string.ping_hold_to_stop);
        }
    }
}
