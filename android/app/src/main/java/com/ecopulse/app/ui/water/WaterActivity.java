package com.ecopulse.app.ui.water;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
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
import com.ecopulse.app.databinding.ActivityWaterBinding;
import com.ecopulse.app.databinding.ItemWaterFlagBinding;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.network.dto.WaterReadingDto;
import com.ecopulse.app.ui.common.AdviceCard;
import com.ecopulse.app.ui.common.LineChartView;
import com.ecopulse.app.ui.common.Motion;
import com.ecopulse.app.ui.common.PakistanTime;
import com.ecopulse.app.ui.common.TimeAxis;
import com.ecopulse.app.ui.common.ReadingFormat;
import com.ecopulse.app.ui.common.ReadingsScreenState;
import com.ecopulse.app.ui.common.StationPicker;
import com.ecopulse.app.ui.common.UiState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Water quality (W1/W2): pick a station, see its latest pH, TDS and turbidity with their levels and notes,
 * and a 24 h chart of one parameter. The disclaimer is shown in every state.
 */
public class WaterActivity extends AppCompatActivity {

    /** Optional: the station to open on (Home passes the home station). */
    public static final String EXTRA_STATION_ID = "com.ecopulse.app.extra.STATION_ID";

    private ActivityWaterBinding binding;
    private WaterViewModel viewModel;
    private AlertsViewModel alerts;
    private StationPicker picker;
    private String[] levelLabels;
    private String[] parameterLabels;
    private String[][] adviceText;
    private static final int MAX_CHART_POINTS = 150;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivityWaterBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();
        levelLabels = getResources().getStringArray(R.array.ui_water_level_labels);
        parameterLabels = getResources().getStringArray(R.array.water_parameter_labels);
        adviceText = AdviceCard.load(getResources(), WaterLevelStyle.ADVICE_ARRAYS);

        viewModel = new ViewModelProvider(this).get(WaterViewModel.class);
        picker = new StationPicker(binding.station, id -> viewModel.selectStation(id));
        binding.retry.setOnClickListener(v -> viewModel.retry());
        binding.historyRetry.setOnClickListener(v -> viewModel.loadHistory());

        // Chart parameter: restored from the ViewModel first, then listened to. Only redraws, no reload.
        binding.parameterGroup.check(chipFor(viewModel.getChartParameter()));
        binding.parameterGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            viewModel.setChartParameter(parameterFor(ids.get(0)));
            render();
        });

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

    /** An unread WATER alert for the selected station, if any; otherwise nothing. */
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
                        : alerts.getLocallyRead().getValue(), AlertBanner.TYPE_WATER, station);
        AlertBannerView.bind(binding.alertStrip, banner, false,
                v -> startActivity(new Intent(this, AlertsActivity.class)));
    }

    private void render() {
        UiState<List<StationDto>> stations = viewModel.getStations().getValue();
        UiState<WaterReadingDto> latest = viewModel.getLatest().getValue();
        UiState<List<WaterReadingDto>> history = viewModel.getHistory().getValue();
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
        // No card without a reading, or for a status the app does not know.
        WaterReadingDto shown = state.main == ReadingsScreenState.Main.READING && latest != null ? latest.getData() : null;
        AdviceCard.show(binding.adviceCard, shown == null ? null : WaterAdvice.of(shown.getStatus(), adviceText));

        binding.historyCard.setVisibility(state.history == ReadingsScreenState.History.HIDDEN ? View.GONE : View.VISIBLE);
        binding.historyProgress.setVisibility(
                state.history == ReadingsScreenState.History.LOADING ? View.VISIBLE : View.GONE);
        boolean chart = state.history == ReadingsScreenState.History.CHART;
        binding.chart.setVisibility(chart ? View.VISIBLE : View.GONE);
        binding.parameterGroup.setVisibility(chart ? View.VISIBLE : View.GONE);
        if (!chart) binding.historySummary.setVisibility(View.GONE);
        boolean empty = state.history == ReadingsScreenState.History.EMPTY;
        boolean failed = state.history == ReadingsScreenState.History.ERROR;
        binding.historyMessage.setVisibility(empty || failed ? View.VISIBLE : View.GONE);
        binding.historyMessage.setText(failed ? state.historyErrorText : getString(R.string.history_empty));
        binding.historyRetry.setVisibility(failed ? View.VISIBLE : View.GONE);
        if (chart && history != null && history.getData() != null) showHistory(history.getData());
    }

    @NonNull
    private String messageText(@NonNull ReadingsScreenState state) {
        switch (state.message) {
            case NO_STATIONS: return getString(R.string.stations_empty);
            case NO_READINGS: return getString(R.string.reading_none_yet);
            default: return state.errorText == null ? "" : state.errorText;
        }
    }

    private void showLatest(@NonNull WaterReadingDto r) {
        Locale locale = Locale.getDefault();
        String time = PakistanTime.format(r.getRecordedAt(), PakistanTime.DATE_TIME, locale);
        binding.updated.setVisibility(time == null ? View.GONE : View.VISIBLE);
        if (time != null) binding.updated.setText(getString(R.string.reading_updated, time));

        int statusColor = ContextCompat.getColor(this, WaterLevelStyle.color(r.getStatus()));
        String statusLabel = WaterLevelStyle.levelLabel(r.getStatus(), levelLabels);
        binding.status.setStatus(statusLabel, statusColor);
        binding.statusStripe.setBackgroundColor(statusColor);
        binding.currentCard.setContentDescription(getString(R.string.ui_water_card_description, statusLabel));

        List<WaterReadingDto.Flag> flags = r.getFlags();
        showFlag(binding.flagPh, flags, "PH", R.string.water_value_ph, R.string.ui_water_explain_ph, locale);
        showFlag(binding.flagTds, flags, "TDS", R.string.water_value_tds, R.string.ui_water_explain_tds, locale);
        showFlag(binding.flagTurbidity, flags, "TURBIDITY", R.string.water_value_turbidity,
                R.string.ui_water_explain_turbidity, locale);

        // The server's text wins when present; the layout already shows the same text from strings.xml.
        String disclaimer = r.getDisclaimer();
        if (disclaimer != null && !disclaimer.trim().isEmpty()) binding.disclaimer.setText(disclaimer);
    }

    private void showFlag(@NonNull ItemWaterFlagBinding row, @NonNull List<WaterReadingDto.Flag> flags,
                          @NonNull String parameter, @StringRes int valueFormat, @StringRes int explanation,
                          @NonNull Locale locale) {
        WaterReadingDto.Flag flag = WaterLevelStyle.flagFor(flags, parameter);
        row.getRoot().setVisibility(flag == null ? View.GONE : View.VISIBLE);
        if (flag == null) return;
        row.parameter.setText(WaterLevelStyle.parameterLabel(parameter, parameterLabels));
        row.value.setText(getString(valueFormat, formatValue(parameter, flag.getValue(), locale)));
        row.explain.setText(explanation);
        row.level.setStatus(WaterLevelStyle.levelLabel(flag.getLevel(), levelLabels),
                ContextCompat.getColor(this, WaterLevelStyle.color(flag.getLevel())));
        String note = flag.getNote();
        row.note.setVisibility(note == null || note.isEmpty() ? View.GONE : View.VISIBLE);
        row.note.setText(note);
    }

    private void showHistory(@NonNull List<WaterReadingDto> all) {
        Locale locale = Locale.getDefault();
        String parameter = viewModel.getChartParameter();
        int[] kept = TimeAxis.thin(all.size(), MAX_CHART_POINTS);
        List<WaterReadingDto> rows = new ArrayList<>(kept.length);
        for (int i : kept) rows.add(all.get(i));
        long[] times = new long[rows.size()];
        for (int i = 0; i < times.length; i++) times[i] = TimeAxis.millis(rows.get(i).getRecordedAt());

        float[] values = ReadingFormat.values(rows, r -> WaterLevelStyle.valueOf(r, parameter));
        binding.chart.setTimedData(TimeAxis.fractions(times), TimeAxis.ticks(times, locale),
                Collections.singletonList(
                        new LineChartView.Series(ContextCompat.getColor(this, R.color.chart_water), values)));

        float[] range = ReadingFormat.range(values);
        @StringRes int unit = valueFormatFor(parameter);
        binding.chart.setContentDescription(getString(R.string.water_chart_description,
                WaterLevelStyle.parameterLabel(parameter, parameterLabels), rows.size(),
                getString(unit, formatValue(parameter, range[0], locale)),
                getString(unit, formatValue(parameter, range[1], locale))));
        binding.historySummary.setVisibility(Float.isNaN(range[0]) ? View.GONE : View.VISIBLE);
        binding.historySummary.setText(getString(R.string.ui_water_summary,
                getString(unit, formatValue(parameter, range[0], locale)),
                getString(unit, formatValue(parameter, range[1], locale))));
    }

    /** TDS in whole mg/L, pH and turbidity with one decimal. */
    @NonNull
    private static String formatValue(@NonNull String parameter, double value, @NonNull Locale locale) {
        return "TDS".equals(parameter)
                ? ReadingFormat.wholeNumber(value, locale)
                : ReadingFormat.oneDecimal(value, locale);
    }

    @StringRes
    private static int valueFormatFor(@NonNull String parameter) {
        if ("TDS".equals(parameter)) return R.string.water_value_tds;
        if ("TURBIDITY".equals(parameter)) return R.string.water_value_turbidity;
        return R.string.water_value_ph;
    }

    private static int chipFor(@NonNull String parameter) {
        if ("TDS".equals(parameter)) return R.id.chipTds;
        if ("TURBIDITY".equals(parameter)) return R.id.chipTurbidity;
        return R.id.chipPh;
    }

    @NonNull
    private static String parameterFor(int chipId) {
        if (chipId == R.id.chipTds) return "TDS";
        if (chipId == R.id.chipTurbidity) return "TURBIDITY";
        return "PH";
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
