package com.ecopulse.app.ui.air;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.ecopulse.app.R;
import com.ecopulse.app.ui.alerts.AlertBanner;
import com.ecopulse.app.ui.alerts.AlertBannerView;
import com.ecopulse.app.ui.alerts.AlertsActivity;
import com.ecopulse.app.ui.alerts.AlertsViewModel;
import com.ecopulse.app.databinding.ActivityAirBinding;
import com.ecopulse.app.network.dto.AirReadingDto;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.ui.common.AdviceCard;
import com.ecopulse.app.ui.common.LineChartView;
import com.ecopulse.app.ui.common.Motion;
import com.ecopulse.app.ui.common.PakistanTime;
import com.ecopulse.app.ui.common.TimeAxis;
import com.ecopulse.app.ui.common.ReadingFormat;
import com.ecopulse.app.ui.common.ReadingsScreenState;
import com.ecopulse.app.ui.common.StationPicker;
import com.ecopulse.app.ui.common.UiState;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Air quality (Q1/Q2): pick a station, see its latest PM2.5/PM10 with category and advice, and 24 h chart. */
public class AirActivity extends AppCompatActivity {

    /** Optional: the station to open on (Home passes the home station). */
    public static final String EXTRA_STATION_ID = "com.ecopulse.app.extra.STATION_ID";

    private ActivityAirBinding binding;
    private AirViewModel viewModel;
    private AlertsViewModel alerts;
    private static final int MAX_CHART_POINTS = 150;
    private StationPicker picker;
    private String[][] adviceText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivityAirBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();
        adviceText = AdviceCard.load(getResources(), AirCategoryStyle.ADVICE_ARRAYS);

        viewModel = new ViewModelProvider(this).get(AirViewModel.class);
        picker = new StationPicker(binding.station, id -> viewModel.selectStation(id));
        binding.retry.setOnClickListener(v -> viewModel.retry());
        binding.learnMore.setOnClickListener(v -> {
            boolean open = binding.aboutNumbers.getVisibility() != View.VISIBLE;
            binding.aboutNumbers.setVisibility(open ? View.VISIBLE : View.GONE);
            binding.learnMore.setText(open ? R.string.ui_show_less : R.string.ui_learn_more);
        });
        binding.historyRetry.setOnClickListener(v -> viewModel.loadHistory());

        // All three feed one render, so the screen always matches their combination.
        viewModel.getStations().observe(this, s -> { render(); renderAlertStrip(); });
        viewModel.getLatest().observe(this, s -> { render(); renderAlertStrip(); });
        viewModel.getHistory().observe(this, s -> render());
        long station = getIntent().getLongExtra(EXTRA_STATION_ID, -1);
        if (savedInstanceState == null && station >= 0) viewModel.selectStation(station);
        viewModel.start();

        alerts = new ViewModelProvider(this).get(AlertsViewModel.class);
        alerts.getAlerts().observe(this, s -> renderAlertStrip());
    }

    @Override
    protected void onStart() {
        super.onStart();
        // A failed or slow alerts call only hides the strip; it never touches the screen.
        alerts.load();
    }

    /** An unread AIR alert for the selected station, if any; otherwise nothing. */
    private void renderAlertStrip() {
        String station = null;
        UiState<List<StationDto>> stations = viewModel.getStations().getValue();
        if (stations != null && stations.getData() != null) {
            for (StationDto s : stations.getData()) {
                if (s.getId() == viewModel.getStationId()) station = s.getName();
            }
        }
        AlertBanner banner = AlertBanner.of(alerts.getAlerts().getValue(), alerts.getLastPage(),
                alerts.getLocallyRead().getValue() == null ? Collections.<Long>emptySet()
                        : alerts.getLocallyRead().getValue(), AlertBanner.TYPE_AIR, station);
        AlertBannerView.bind(binding.alertStrip, banner, false,
                v -> startActivity(new Intent(this, AlertsActivity.class)));
    }

    private void render() {
        UiState<List<StationDto>> stations = viewModel.getStations().getValue();
        UiState<AirReadingDto> latest = viewModel.getLatest().getValue();
        UiState<List<AirReadingDto>> history = viewModel.getHistory().getValue();
        ReadingsScreenState state = ReadingsScreenState.of(stations, latest, history);

        picker.setEnabled(state.pickerEnabled);
        if (state.pickerEnabled && stations != null) picker.show(stations.getData(), viewModel.getStationId());

        boolean loadingMain = state.main == ReadingsScreenState.Main.LOADING;
        binding.progress.setVisibility(loadingMain ? View.VISIBLE : View.GONE);
        Motion.pulse(binding.loadingState.getRoot(), loadingMain);
        binding.messageCard.setVisibility(state.main == ReadingsScreenState.Main.MESSAGE ? View.VISIBLE : View.GONE);
        binding.currentCard.setVisibility(state.main == ReadingsScreenState.Main.READING ? View.VISIBLE : View.GONE);
        if (state.main == ReadingsScreenState.Main.MESSAGE) binding.message.setText(messageText(state));
        if (state.main == ReadingsScreenState.Main.READING && latest != null && latest.getData() != null) {
            showLatest(latest.getData());
        }
        // No card without a reading, or for a category the app does not know.
        AirReadingDto shown = state.main == ReadingsScreenState.Main.READING && latest != null ? latest.getData() : null;
        AdviceCard.show(binding.adviceCard, shown == null ? null : AirAdvice.of(shown.getCategory(), adviceText));

        binding.historyCard.setVisibility(state.history == ReadingsScreenState.History.HIDDEN ? View.GONE : View.VISIBLE);
        binding.historyProgress.setVisibility(
                state.history == ReadingsScreenState.History.LOADING ? View.VISIBLE : View.GONE);
        boolean chart = state.history == ReadingsScreenState.History.CHART;
        binding.chart.setVisibility(chart ? View.VISIBLE : View.GONE);
        binding.legend.setVisibility(chart ? View.VISIBLE : View.GONE);
        if (!chart) binding.historySummary.setVisibility(View.GONE);
        boolean empty = state.history == ReadingsScreenState.History.EMPTY;
        boolean failed = state.history == ReadingsScreenState.History.ERROR;
        binding.historyMessage.setVisibility(empty || failed ? View.VISIBLE : View.GONE);
        binding.historyMessage.setText(failed ? state.historyErrorText : getString(R.string.history_empty));
        binding.historyRetry.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (chart && history != null && history.getData() != null) showHistory(history.getData());

        showSource(AirSourceInfo.of(
                state.main == ReadingsScreenState.Main.READING && latest != null ? latest.getData() : null,
                chart && history != null ? history.getData() : null));
    }

    /** One tidy source line in the reading card, the SIMULATED tag, and the longer credits behind "Learn more". */
    private void showSource(@NonNull AirSourceInfo info) {
        binding.sourceCaption.setVisibility(info.caption == AirSourceInfo.Caption.NONE ? View.GONE : View.VISIBLE);
        if (info.caption != AirSourceInfo.Caption.NONE) {
            binding.sourceCaption.setText(info.caption == AirSourceInfo.Caption.LIVE
                    ? R.string.ui_air_source_live : R.string.ui_air_source_simulated);
        }
        binding.simulatedLabel.setVisibility(
                info.caption == AirSourceInfo.Caption.SIMULATED ? View.VISIBLE : View.GONE);

        // The chart can mix live and simulated values; say so in one short line.
        boolean mixed = info.hasSimulated && info.caption != AirSourceInfo.Caption.SIMULATED;
        binding.footnote.setVisibility(mixed ? View.VISIBLE : View.GONE);
        binding.footnote.setText(R.string.air_some_simulated);

        StringBuilder note = new StringBuilder();
        if (info.hasLive) note.append(getString(R.string.air_attribution)).append(' ');
        note.append(getString(R.string.air_categories_note));
        binding.aboutNumbers.setText(note);
    }

    @NonNull
    private String messageText(@NonNull ReadingsScreenState state) {
        switch (state.message) {
            case NO_STATIONS: return getString(R.string.stations_empty);
            case NO_READINGS: return getString(R.string.reading_none_yet);
            default: return state.errorText == null ? "" : state.errorText;
        }
    }

    private void showLatest(@NonNull AirReadingDto r) {
        Locale locale = Locale.getDefault();
        String time = PakistanTime.format(r.getRecordedAt(), PakistanTime.DATE_TIME, locale);
        binding.updated.setVisibility(time == null ? View.GONE : View.VISIBLE);
        if (time != null) binding.updated.setText(getString(R.string.reading_updated, time));

        String category = r.getCategory();
        int color = ContextCompat.getColor(this, AirCategoryStyle.color(category));
        String label = AirCategoryStyle.label(category, getResources().getStringArray(R.array.ui_air_category_labels));
        binding.category.setStatus(label, color);
        binding.statusStripe.setBackgroundColor(color);
        binding.currentCard.setContentDescription(getString(R.string.ui_air_card_description, label));

        binding.pm25.setText(getString(R.string.air_value_ugm3, ReadingFormat.oneDecimal(r.getPm25(), locale)));
        // PM10 is classified after rounding to a whole number (docs/thresholds.md), so it is shown that way.
        binding.pm10.setText(getString(R.string.air_value_ugm3, ReadingFormat.wholeNumber(r.getPm10(), locale)));
    }

    private void showHistory(@NonNull List<AirReadingDto> all) {
        Locale locale = Locale.getDefault();
        // Many readings: keep an even spread of them, so the line stays clean.
        int[] kept = TimeAxis.thin(all.size(), MAX_CHART_POINTS);
        List<AirReadingDto> rows = new java.util.ArrayList<>(kept.length);
        for (int i : kept) rows.add(all.get(i));
        long[] times = new long[rows.size()];
        for (int i = 0; i < times.length; i++) times[i] = TimeAxis.millis(rows.get(i).getRecordedAt());

        float[] pm25 = ReadingFormat.values(rows, AirReadingDto::getPm25);
        float[] pm10 = ReadingFormat.values(rows, AirReadingDto::getPm10);
        // Each point sits at its real time, so unevenly spaced readings are not stretched.
        binding.chart.setTimedData(TimeAxis.fractions(times), TimeAxis.ticks(times, locale), Arrays.asList(
                new LineChartView.Series(ContextCompat.getColor(this, R.color.chart_pm25), pm25),
                new LineChartView.Series(ContextCompat.getColor(this, R.color.chart_pm10), pm10)));

        float[] r25 = ReadingFormat.range(pm25);
        float[] r10 = ReadingFormat.range(pm10);
        binding.chart.setContentDescription(getString(R.string.air_chart_description, rows.size(),
                ReadingFormat.oneDecimal(r25[0], locale), ReadingFormat.oneDecimal(r25[1], locale),
                ReadingFormat.wholeNumber(r10[0], locale), ReadingFormat.wholeNumber(r10[1], locale)));
        binding.historySummary.setVisibility(Float.isNaN(r25[0]) ? View.GONE : View.VISIBLE);
        binding.historySummary.setText(getString(R.string.ui_air_summary,
                ReadingFormat.oneDecimal(r25[0], locale), ReadingFormat.oneDecimal(r25[1], locale),
                ReadingFormat.wholeNumber(r10[0], locale), ReadingFormat.wholeNumber(r10[1], locale)));
    }

    /** Edge-to-edge, as on Home. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.appBar.setPadding(bars.left, bars.top, bars.right, 0);
            binding.scroll.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
    }
}
