package com.mendhak.gpslogger.ui.fragments.display;

import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import com.mendhak.gpslogger.GpsMainActivity;
import com.mendhak.gpslogger.R;
import com.mendhak.gpslogger.common.AutoStop;
import com.mendhak.gpslogger.common.EventBusHook;
import com.mendhak.gpslogger.common.PreferenceHelper;
import com.mendhak.gpslogger.common.Session;
import com.mendhak.gpslogger.common.Strings;
import com.mendhak.gpslogger.common.events.CommandEvents;
import com.mendhak.gpslogger.common.events.ServiceEvents;
import com.mendhak.gpslogger.ping.Destination;
import com.mendhak.gpslogger.ping.DestinationStore;
import com.mendhak.gpslogger.ping.DestinationsActivity;
import com.mendhak.gpslogger.ping.PingMapDialog;
import com.mendhak.gpslogger.ping.PingRoute;
import com.mendhak.gpslogger.ping.PingStartChoice;
import com.mendhak.gpslogger.ping.PingTrack;
import com.mendhak.gpslogger.ping.StopsActivity;
import com.mendhak.gpslogger.ui.components.PingSketchView;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;

import de.greenrobot.event.EventBus;

/**
 * Ping's "Share" screen, complete view: a thin time bar, two boards (until when, sharing with), the
 * destination and how-long choices, one big Start / Stop button and the three actions.
 */
public class PingCompleteFragment extends GenericViewFragment {

    private final PreferenceHelper preferenceHelper = PreferenceHelper.getInstance();
    private final Session session = Session.getInstance();
    private final Handler handler = new Handler(Looper.getMainLooper());

    private DestinationStore store;
    private View root, topBar, boardWith, idleWith, idleHowLong, changeTimer;
    private TextView boardTimeLabel, boardTimeValue, boardWithLabel, boardWithValue, mainButton;
    private TextView cNoLimit, c30, c1h, c3h, c6h, cUntil;
    private TextView btnOnePoint, btnSendLog;
    private LinearLayout withChips, routeCard, sketchCard;
    private TextView routeLine, checkIn, openMap, mapSetting, statsLine, freqLine;
    /** Satellites in view, from the service (-1 = not heard yet). */
    private int satellites = -1;
    private PingSketchView sketch;
    private PingRoute route;
    private boolean checkInPending = false;
    private final Runnable clearPending = new Runnable() {
        @Override
        public void run() {
            checkInPending = false;
            refresh();
        }
    };

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            refresh();
            if (session.isStarted()) {
                handler.postDelayed(this, 1000);
            }
        }
    };

    public static PingCompleteFragment newInstance() {
        PingCompleteFragment fragment = new PingCompleteFragment();
        fragment.setArguments(new Bundle());
        return fragment;
    }

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_ping_complete, container, false);
        skipHowLongDialog = true;
        store = new DestinationStore(getActivity());
        route = new PingRoute(getActivity());

        topBar = root.findViewById(R.id.pingTopBar);
        boardWith = root.findViewById(R.id.pingBoardWith);
        idleWith = root.findViewById(R.id.pingIdleWith);
        idleHowLong = root.findViewById(R.id.pingIdleHowLong);
        changeTimer = root.findViewById(R.id.pingChangeTimer);
        boardTimeLabel = root.findViewById(R.id.pingBoardTimeLabel);
        boardTimeValue = root.findViewById(R.id.pingBoardTimeValue);
        boardWithLabel = root.findViewById(R.id.pingBoardWithLabel);
        boardWithValue = root.findViewById(R.id.pingBoardWithValue);
        mainButton = root.findViewById(R.id.pingMainButton);
        withChips = root.findViewById(R.id.pingWithChips);
        cNoLimit = root.findViewById(R.id.cNoLimit);
        c30 = root.findViewById(R.id.c30);
        c1h = root.findViewById(R.id.c1h);
        c3h = root.findViewById(R.id.c3h);
        c6h = root.findViewById(R.id.c6h);
        cUntil = root.findViewById(R.id.cUntil);
        btnOnePoint = root.findViewById(R.id.cbtnOnePoint);
        btnSendLog = root.findViewById(R.id.cbtnSendLog);
        routeCard = root.findViewById(R.id.pingRouteCard);
        routeLine = root.findViewById(R.id.pingRouteLine);
        checkIn = root.findViewById(R.id.pingCheckIn);
        sketchCard = root.findViewById(R.id.pingSketchCard);
        sketch = root.findViewById(R.id.pingSketch);
        openMap = root.findViewById(R.id.pingOpenMap);
        mapSetting = root.findViewById(R.id.pingMapSetting);
        statsLine = root.findViewById(R.id.pingStatsLine);
        freqLine = root.findViewById(R.id.pingFreqLine);

        bindChoice(cNoLimit, 0);
        bindChoice(c30, 30);
        bindChoice(c1h, 60);
        bindChoice(c3h, 180);
        bindChoice(c6h, 360);
        cUntil.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pickTime();
            }
        });

        mainButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (session.isStarted()) {
                    Toast.makeText(getActivity(), R.string.ping_hold_to_stop, Toast.LENGTH_SHORT).show();
                } else {
                    PingStartChoice.applyAndForget();
                    requestToggleLogging();
                }
            }
        });
        mainButton.setOnLongClickListener(new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                if (session.isStarted()) {
                    requestToggleLogging();
                    return true;
                }
                return false;
            }
        });

        changeTimer.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                main().changeStopTimer();
            }
        });
        root.findViewById(R.id.pingEditDestinations).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(getActivity(), DestinationsActivity.class));
            }
        });
        root.findViewById(R.id.pingSimpleLink).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                main().showView(0);
            }
        });

        root.findViewById(R.id.cbtnNote).setOnClickListener(new View.OnClickListener() {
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

        root.findViewById(R.id.cbtnStops).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(getActivity(), StopsActivity.class));
            }
        });
        checkIn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (checkInPending) {
                    return;
                }
                String name = route.checkIn();
                if (name != null && !name.isEmpty()) {
                    // The stop's name travels as the note of one point.
                    EventBus.getDefault().post(new CommandEvents.Annotate(name));
                    Destination d = store.selected();
                    boolean sending = preferenceHelper.shouldLogToCustomUrl() && d != null;
                    int message = R.string.ping_checked_in;
                    if (!sending) {
                        message = R.string.ping_checked_in_local;
                    } else if (!d.url.contains("%DESC") && !d.body.contains("%DESC")) {
                        message = R.string.ping_checked_in_no_note;
                    }
                    Toast.makeText(getActivity(), getString(message, name), Toast.LENGTH_LONG).show();
                    // One check-in at a time: a second tap before the point is written would replace the note.
                    checkInPending = true;
                    handler.removeCallbacks(clearPending);
                    handler.postDelayed(clearPending, 60000);
                }
                refresh();
            }
        });
        openMap.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openInMaps();
            }
        });
        mapSetting.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PingMapDialog.show(getActivity(), new Runnable() {
                    @Override
                    public void run() {
                        drawSketch();
                    }
                });
            }
        });

        drawFrequency();
        refresh();
        drawSketch();
        return root;
    }

    private GpsMainActivity main() {
        return (GpsMainActivity) getActivity();
    }

    private void bindChoice(TextView chip, final int minutes) {
        chip.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PingStartChoice.choose(minutes, "");
                refresh();
            }
        });
    }

    private void pickTime() {
        Calendar now = Calendar.getInstance();
        new TimePickerDialog(getActivity(), new TimePickerDialog.OnTimeSetListener() {
            @Override
            public void onTimeSet(TimePicker view, int hourOfDay, int minute) {
                PingStartChoice.choose(0, AutoStop.formatTimeOfDay(hourOfDay, minute));
                refresh();
            }
        }, now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE), DateFormat.is24HourFormat(getActivity())).show();
    }

    @Override
    public void onResume() {
        super.onResume();
        handler.removeCallbacks(tick);
        drawFrequency();
        refresh();
        drawSketch();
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
        handler.removeCallbacks(clearPending);
        super.onDestroyView();
    }

    // ---- events --------------------------------------------------------------------------------

    @EventBusHook
    public void onEventMainThread(ServiceEvents.LoggingStatus loggingStatus) {
        handler.removeCallbacks(tick);
        refresh();
        drawSketch();
        if (loggingStatus.loggingStarted) {
            handler.postDelayed(tick, 1000);
        }
    }

    @EventBusHook
    public void onEventMainThread(ServiceEvents.LocationUpdate locationUpdate) {
        if (checkInPending) {
            checkInPending = false;
            handler.removeCallbacks(clearPending);
        }
        refresh();
        drawSketch();
    }

    @EventBusHook
    public void onEventMainThread(ServiceEvents.SatellitesVisible satellitesVisible) {
        satellites = satellitesVisible.satelliteCount;
        refresh();
    }

    @EventBusHook
    public void onEventMainThread(ServiceEvents.WaitingForLocation waitingForLocation) {
        refresh();
    }

    // ---- drawing -------------------------------------------------------------------------------

    private String clock(long time) {
        int flags = DateUtils.FORMAT_SHOW_TIME;
        if (!DateUtils.isToday(time)) {
            flags |= DateUtils.FORMAT_SHOW_WEEKDAY | DateUtils.FORMAT_ABBREV_WEEKDAY;
        }
        return DateUtils.formatDateTime(getActivity(), time, flags);
    }

    private String describeChoice() {
        if (!PingStartChoice.at().isEmpty()) {
            return getString(R.string.ping_chip_until_at, PingStartChoice.at());
        }
        int m = PingStartChoice.minutes();
        if (m == 0) {
            return getString(R.string.ping_no_limit);
        }
        if (m % 60 == 0) {
            return (m / 60) + " h";
        }
        return m + " min";
    }

    private String formatLeft(long leftMillis) {
        long minutes = (leftMillis + 59999) / 60000;
        if (minutes >= 60) {
            long h = minutes / 60;
            long m = minutes % 60;
            return m == 0 ? getString(R.string.ping_left_h, h) : getString(R.string.ping_left_hm, h, m);
        }
        return minutes <= 1 ? getString(R.string.ping_left_less_than_min) : getString(R.string.ping_left_m, minutes);
    }

    private String formatDistance(double meters) {
        if (meters < 1000) {
            return Math.round(meters) + " m";
        }
        return String.format("%.1f km", meters / 1000.0);
    }

    private void fillDestinationChips() {
        withChips.removeAllViews();
        float density = getResources().getDisplayMetrics().density;
        boolean sending = preferenceHelper.shouldLogToCustomUrl();

        for (final Destination d : store.list()) {
            addChip(d.name, store.isCurrent(d), density, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    store.select(d);
                    refresh();
                    drawSketch();
                }
            });
        }
        addChip(getString(R.string.ping_log_only), !sending, density, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.select(null);
                refresh();
                drawSketch();
            }
        });
    }

    private void addChip(String text, boolean selected, float density, View.OnClickListener onClick) {
        TextView chip = new TextView(getActivity(), null, 0, R.style.PingChip);
        chip.setText(text);
        chip.setSelected(selected);
        chip.setPadding((int) (16 * density), 0, (int) (16 * density), 0);
        chip.setOnClickListener(onClick);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (int) (48 * density));
        lp.setMargins((int) (3 * density), (int) (4 * density), (int) (3 * density), (int) (4 * density));
        withChips.addView(chip, lp);
    }

    private void drawRoute() {
        List<PingRoute.Stop> stops = route.list();
        if (stops.isEmpty()) {
            routeCard.setVisibility(View.GONE);
            return;
        }
        routeCard.setVisibility(View.VISIBLE);
        int next = PingRoute.nextIndex(stops);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < stops.size(); i++) {
            PingRoute.Stop stop = stops.get(i);
            if (i > 0) {
                sb.append("  ›  ");
            }
            // State is in the symbol, not only the colour.
            sb.append(stop.doneAt > 0 ? "✓ " : (i == next ? "● " : "○ "));
            sb.append(stop.name.isEmpty() ? getString(R.string.ping_stop_unnamed) : stop.name);
        }
        routeLine.setText(sb.toString());
        if (next < 0) {
            checkIn.setText(R.string.ping_route_done);
            checkIn.setEnabled(false);
            checkIn.setAlpha(0.5f);
        } else {
            checkIn.setText(getString(R.string.ping_check_in, stops.get(next).name));
            checkIn.setEnabled(!checkInPending);
            checkIn.setAlpha(checkInPending ? 0.5f : 1f);
        }
    }

    /** Opens the phone's own map app on the last known position (a point only). */
    private void openInMaps() {
        double lat;
        double lon;
        if (session.isStarted() && session.hasValidLocation()) {
            lat = session.getCurrentLatitude();
            lon = session.getCurrentLongitude();
        } else {
            List<double[]> points = PingTrack.read();
            if (points.isEmpty()) {
                return;
            }
            double[] last = points.get(points.size() - 1);
            lat = last[1];
            lon = last[2];
        }
        // Locale.US keeps the decimal point a point whatever the phone's language.
        String ll = String.format(Locale.US, "%.6f,%.6f", lat, lon);
        Uri uri = Uri.parse("geo:" + ll + "?q=" + ll + "(" + Uri.encode("Ping") + ")");
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(getActivity(), R.string.ping_no_map_app, Toast.LENGTH_LONG).show();
        }
    }

    /** "A point every 60 s · at least 10 m apart" - how often the phone records, for reference. */
    private void drawFrequency() {
        int seconds = preferenceHelper.getMinimumLoggingInterval();
        String text;
        if (seconds <= 0) {
            text = getString(R.string.ping_freq_always);
        } else if (seconds >= 120 && seconds % 60 == 0) {
            text = getString(R.string.ping_freq_minutes, seconds / 60);
        } else {
            text = getString(R.string.ping_freq_seconds, seconds);
        }
        int meters = preferenceHelper.getMinimumDistanceInterval();
        if (meters > 0) {
            text += " · " + getString(R.string.ping_freq_distance,
                    Strings.getDistanceDisplay(getActivity(), meters, preferenceHelper.shouldDisplayImperialUnits(), true));
        }
        freqLine.setText(text);
    }

    /** "15 satellites · 78.9 m high · 12 min 07 s" while sharing; only the facts that are known. */
    private void drawStats(boolean started) {
        if (!started) {
            statsLine.setVisibility(View.GONE);
            return;
        }
        StringBuilder sb = new StringBuilder();
        if (satellites >= 0) {
            sb.append(getResources().getQuantityString(R.plurals.ping_stat_satellites, satellites, satellites));
        }
        android.location.Location loc = session.getCurrentLocationInfo();
        if (loc != null && loc.hasAltitude()) {
            double altitude = Math.round(loc.getAltitude() * 10) / 10.0;
            if (sb.length() > 0) {
                sb.append(" · ");
            }
            sb.append(getString(R.string.ping_stat_altitude,
                    Strings.getDistanceDisplay(getActivity(), altitude, preferenceHelper.shouldDisplayImperialUnits(), false)));
        }
        long seconds = Math.max(0, (System.currentTimeMillis() - session.getStartTimeStamp()) / 1000);
        if (sb.length() > 0) {
            sb.append(" · ");
        }
        if (seconds < 60) {
            sb.append(getString(R.string.ping_dur_s, seconds));
        } else if (seconds < 3600) {
            sb.append(getString(R.string.ping_dur_ms, seconds / 60, seconds % 60));
        } else {
            sb.append(getString(R.string.ping_dur_hm, seconds / 3600, (seconds % 3600) / 60));
        }
        statsLine.setText(sb.toString());
        statsLine.setVisibility(View.VISIBLE);
    }

    private void drawSketch() {
        if (!isAdded() || root == null) {
            return;
        }
        List<double[]> points = PingTrack.read();
        if (points.isEmpty()) {
            sketchCard.setVisibility(View.GONE);
            return;
        }
        sketchCard.setVisibility(View.VISIBLE);
        sketch.setPoints(points);
        openMap.setVisibility(View.VISIBLE);
        mapSetting.setText(getString(R.string.ping_map_row, PingMapDialog.label(getActivity())));
    }

    private void refresh() {
        if (!isAdded() || root == null) {
            return;
        }

        boolean started = session.isStarted();
        boolean sending = preferenceHelper.shouldLogToCustomUrl();
        long now = System.currentTimeMillis();
        long deadline = started ? preferenceHelper.getAutoStopDeadline() : 0;
        String destination = store.currentName(getActivity());

        btnOnePoint.setEnabled(!started);
        btnSendLog.setEnabled(started);
        idleWith.setVisibility(started ? View.GONE : View.VISIBLE);
        idleHowLong.setVisibility(started ? View.GONE : View.VISIBLE);
        changeTimer.setVisibility(started ? View.VISIBLE : View.GONE);
        boardWith.setVisibility(started ? View.VISIBLE : View.GONE);
        drawRoute();
        drawStats(started);

        // The time bar: share of the time that is left, full with no limit, nothing when not sharing.
        float fraction = 0f;
        if (started) {
            fraction = 1f;
            if (deadline > now) {
                long total = Math.max(deadline - session.getStartTimeStamp(), deadline - now);
                fraction = (float) (deadline - now) / (float) total;
            }
        }
        LinearLayout.LayoutParams barLp = (LinearLayout.LayoutParams) topBar.getLayoutParams();
        float weight = Math.round(fraction * 1000f);
        if (barLp.weight != weight) {
            barLp.weight = weight;
            topBar.setLayoutParams(barLp);
        }

        if (!started) {
            cNoLimit.setSelected(PingStartChoice.isNoLimit());
            c30.setSelected(PingStartChoice.minutes() == 30);
            c1h.setSelected(PingStartChoice.minutes() == 60);
            c3h.setSelected(PingStartChoice.minutes() == 180);
            c6h.setSelected(PingStartChoice.minutes() == 360);
            boolean untilChosen = !PingStartChoice.at().isEmpty();
            cUntil.setSelected(untilChosen);
            cUntil.setText(untilChosen ? getString(R.string.ping_chip_until_at, PingStartChoice.at()) : getString(R.string.ping_chip_until));
            fillDestinationChips();

            boardTimeLabel.setText(sending ? R.string.ping_state_not_sharing : R.string.ping_state_not_logging);
            boardTimeLabel.setTextColor(getResources().getColor(R.color.ping_muted));
            long last = session.getLatestTimeStamp();
            boardTimeValue.setText(last > 0 ? getString(R.string.ping_last_point, clock(last)) : "");
            mainButton.setText("▶  " + getString(R.string.ping_start) + " · " + describeChoice());
            return;
        }

        boardTimeLabel.setTextColor(getResources().getColor(R.color.ping_green));
        if (deadline > now) {
            boardTimeLabel.setText(R.string.ping_until);
            boardTimeValue.setText(clock(deadline) + " · " + formatLeft(deadline - now));
        } else {
            boardTimeLabel.setText(R.string.ping_since_label);
            boardTimeValue.setText(DateUtils.formatDateTime(getActivity(), session.getStartTimeStamp(), DateUtils.FORMAT_SHOW_TIME)
                    + " · " + getString(R.string.ping_ring_no_limit));
        }

        boardWithLabel.setText(sending ? R.string.ping_sharing_with : R.string.ping_logging_to);
        String value = destination;
        double travelled = session.getTotalTravelled();
        if (travelled > 0) {
            value += " · " + formatDistance(travelled);
        }
        boardWithValue.setText(value);

        mainButton.setText("■  " + getString(R.string.ping_hold_to_stop));
    }
}
