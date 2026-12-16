package com.ecopulse.app.ui.home;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityMainBinding;
import com.ecopulse.app.network.dto.AirReadingDto;
import com.ecopulse.app.network.dto.AlertPageDto;
import com.ecopulse.app.network.dto.RecommendationsDto;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.network.dto.WaterReadingDto;
import com.ecopulse.app.notify.AlertWork;
import com.ecopulse.app.notify.NotificationPrefs;
import com.ecopulse.app.notify.NotificationRules;
import com.ecopulse.app.ui.air.AirActivity;
import com.ecopulse.app.ui.air.AirAdvice;
import com.ecopulse.app.ui.air.AirCategoryStyle;
import com.ecopulse.app.ui.air.AirSourceInfo;
import com.ecopulse.app.ui.air.AirViewModel;
import com.ecopulse.app.ui.alerts.AlertBanner;
import com.ecopulse.app.ui.alerts.AlertBannerView;
import com.ecopulse.app.ui.alerts.AlertsActivity;
import com.ecopulse.app.ui.alerts.AlertsViewModel;
import com.ecopulse.app.ui.common.AdviceCard;
import com.ecopulse.app.ui.common.Motion;
import com.ecopulse.app.ui.common.ReadingAdvice;
import com.ecopulse.app.ui.common.PakistanTime;
import com.ecopulse.app.ui.common.ReadingFormat;
import com.ecopulse.app.ui.common.UiState;
import com.ecopulse.app.ui.map.MapActivity;
import com.ecopulse.app.ui.onboarding.OnboardingActivity;
import com.ecopulse.app.ui.onboarding.OnboardingPrefs;
import com.ecopulse.app.ui.plantation.PlantationActivity;
import com.ecopulse.app.ui.plantation.PlantationViewModel;
import com.ecopulse.app.ui.rainwater.RainwaterActivity;
import com.ecopulse.app.ui.reports.ReportsActivity;
import com.ecopulse.app.ui.settings.SettingsActivity;
import com.ecopulse.app.ui.water.WaterActivity;
import com.ecopulse.app.ui.water.WaterLevelStyle;
import com.ecopulse.app.ui.water.WaterViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Home, the hub: the home station's air up front, then water and alerts, actions and the planting season.
 * It reads the same ViewModels as the feature screens, so every value shown is a real one.
 */
public class MainActivity extends AppCompatActivity {

    private ActivityMainBinding binding;
    private HomeViewModel home;
    private AirViewModel air;
    private WaterViewModel water;
    private AlertsViewModel alerts;
    private PlantationViewModel planting;

    /** The last values that loaded, so a refresh does not blank the screen. */
    @Nullable private UserDto user;
    @Nullable private AirReadingDto airShown;
    @Nullable private WaterReadingDto waterShown;
    private long animatedReading = -1;
    private String[][] adviceText;
    private NotificationPrefs notificationPrefs;
    private boolean askingNotifications;

    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), granted -> {
                askingNotifications = false;
                if (!granted) {
                    Snackbar.make(binding.main, R.string.notif_permission_denied, Snackbar.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // The launch theme only paints the splash window.
        setTheme(R.style.Theme_EcoPulse);
        super.onCreate(savedInstanceState);
        if (!OnboardingPrefs.isDone(this)) {
            startActivity(new Intent(this, OnboardingActivity.class));
            finish();
            return;
        }
        WindowCompat.enableEdgeToEdge(getWindow());
        // The header is ink, so status bar icons must be light.
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applyInsets();
        setUpNavigation();
        adviceText = AdviceCard.load(getResources(), AirCategoryStyle.ADVICE_ARRAYS);

        ViewModelProvider provider = new ViewModelProvider(this);
        home = provider.get(HomeViewModel.class);
        air = provider.get(AirViewModel.class);
        water = provider.get(WaterViewModel.class);
        alerts = provider.get(AlertsViewModel.class);
        planting = provider.get(PlantationViewModel.class);

        home.getUser().observe(this, this::onUser);
        air.getLatest().observe(this, state -> renderHero());
        water.getLatest().observe(this, state -> renderWater());
        alerts.getAlerts().observe(this, this::renderAlerts);
        alerts.getLocallyRead().observe(this, read -> renderAlerts(alerts.getAlerts().getValue()));
        planting.getRecommendations().observe(this, state -> renderRain());

        notificationPrefs = new NotificationPrefs(this);

        if (savedInstanceState == null) {
            // Short and staggered; nothing moves when the system has animations switched off.
            Motion.enter(binding.heroContainer, 0);
            Motion.enter(binding.cardsRow, 1);
            Motion.enter(binding.actions, 2);
            Motion.enter(binding.footerLink, 3);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Refreshed every time Home comes back: readings and alerts move on, and Settings may have changed.
        home.onHomeShown();
        alerts.load();
        air.loadLatest();
        water.loadLatest();
        int greeting = HomeGreeting.forHour(LocalTime.now().getHour());
        binding.greeting.setTag(greeting);
        showHeader();
    }

    private void setUpNavigation() {
        binding.stationRow.setOnClickListener(v -> open(SettingsActivity.class));
        binding.footerLink.setOnClickListener(v -> open(SettingsActivity.class));
        binding.rainCard.setOnClickListener(v -> open(RainwaterActivity.class));
        binding.promptAction.setOnClickListener(v -> open(SettingsActivity.class));
        binding.heroCard.setOnClickListener(v -> openAtHomeStation(AirActivity.class, AirActivity.EXTRA_STATION_ID));
        binding.waterRow.setOnClickListener(v ->
                openAtHomeStation(WaterActivity.class, WaterActivity.EXTRA_STATION_ID));
        binding.alertsBell.setOnClickListener(v -> open(AlertsActivity.class));
        binding.actionRainwater.setOnClickListener(v -> open(RainwaterActivity.class));
        binding.actionReport.setOnClickListener(v -> open(ReportsActivity.class));
        binding.actionMap.setOnClickListener(v -> open(MapActivity.class));
        binding.actionPlantation.setOnClickListener(v -> openPlantation());
        binding.heroError.stateRetry.setOnClickListener(v -> {
            if (user == null) home.loadUser();
            else air.loadLatest();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // So a new alert shows up without waiting for the 15-minute job; at most once a minute.
        AlertWork.checkNowIfDue(this);
    }

    /**
     * Android 13+: once the user has a home station (alerts only exist for one), one line of why, then the
     * system question. Asked once; a refusal is not repeated, Settings explains how to change it.
     */
    private void maybeAskForNotifications(UserDto user) {
        boolean granted = Build.VERSION.SDK_INT < NotificationRules.RUNTIME_PERMISSION_SDK
                || ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        if (askingNotifications || user == null || !NotificationRules.shouldAskPermission(Build.VERSION.SDK_INT,
                granted, notificationPrefs.wasPermissionAsked(), notificationPrefs.isEnabled(),
                user.getHomeStation() != null)) {
            return;
        }
        askingNotifications = true;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.notif_permission_title)
                .setMessage(R.string.notif_permission_message)
                .setCancelable(false)
                .setPositiveButton(R.string.notif_permission_allow, (dialog, which) -> {
                    notificationPrefs.setPermissionAsked();
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
                })
                .setNegativeButton(R.string.notif_permission_later, (dialog, which) -> {
                    notificationPrefs.setPermissionAsked();
                    askingNotifications = false;
                })
                .show();
    }

    private void open(Class<?> screen) {
        startActivity(new Intent(this, screen));
    }

    /** Opens a station screen on the home station, so it matches what Home just showed. */
    private void openAtHomeStation(Class<?> screen, String extra) {
        Intent intent = new Intent(this, screen);
        if (user != null && user.getHomeStation() != null) intent.putExtra(extra, user.getHomeStation().getId());
        startActivity(intent);
    }

    private void openPlantation() {
        Intent intent = new Intent(this, PlantationActivity.class);
        if (user != null && user.getHomeStation() != null) {
            intent.putExtra(PlantationActivity.EXTRA_REGION, user.getHomeStation().getRegion());
        }
        startActivity(intent);
    }

    // ---------- profile ----------

    private void onUser(@Nullable UiState<UserDto> state) {
        if (state != null && state.getStatus() == UiState.Status.SUCCESS && state.getData() != null) {
            user = state.getData();
            maybeAskForNotifications(user);
            StationDto station = user.getHomeStation();
            if (station != null) {
                air.selectStation(station.getId());
                water.selectStation(station.getId());
                if (station.getRegion() != null) planting.selectRegion(station.getRegion());
            }
        }
        showHeader();
        renderHero();
        renderWater();
        renderRain();
    }

    private void showHeader() {
        Object greeting = binding.greeting.getTag();
        String hello = getString(greeting instanceof Integer ? (Integer) greeting : R.string.home_evening);
        String name = user == null ? null : user.getDisplayName();
        binding.greeting.setText(name == null || name.trim().isEmpty()
                ? hello : getString(R.string.home_greeting_with_name, hello, name.trim()));

        StationDto station = user == null ? null : user.getHomeStation();
        binding.stationRow.setVisibility(user == null ? View.INVISIBLE : View.VISIBLE);
        binding.stationName.setText(station == null ? getString(R.string.home_no_station) : station.getName());
        binding.stationRow.setContentDescription(station == null
                ? getString(R.string.ui_area_open_none)
                : getString(R.string.ui_area_open, station.getName()));
    }

    // ---------- hero: air ----------

    private void renderHero() {
        UiState<AirReadingDto> latest = air.getLatest().getValue();
        HomeHero hero = HomeHero.of(user, home.getUser().getValue(), latest, airShown);

        Motion.pulse(binding.heroLoading.getRoot(), hero.view == HomeHero.View.LOADING);
        binding.promptCard.setVisibility(hero.view == HomeHero.View.PROMPT ? View.VISIBLE : View.GONE);
        binding.heroCard.setVisibility(hero.view == HomeHero.View.READING ? View.VISIBLE : View.GONE);
        binding.heroEmpty.getRoot().setVisibility(hero.view == HomeHero.View.EMPTY ? View.VISIBLE : View.GONE);
        binding.heroError.getRoot().setVisibility(hero.view == HomeHero.View.ERROR ? View.VISIBLE : View.GONE);
        if (hero.view == HomeHero.View.EMPTY) {
            binding.heroEmpty.stateTitle.setText(R.string.home_air_empty_title);
            binding.heroEmpty.stateHint.setText(R.string.home_air_empty_hint);
        }
        binding.heroError.stateMessage.setText(hero.errorText);
        if (hero.reading != null) showReading(hero.reading);
    }

    private void showReading(@NonNull AirReadingDto r) {
        airShown = r;
        Locale locale = Locale.getDefault();
        String category = AirCategoryStyle.label(r.getCategory(),
                getResources().getStringArray(R.array.ui_air_category_labels));
        int color = ContextCompat.getColor(this, AirCategoryStyle.color(r.getCategory()));

        // A pale wash of the severity colour, with a stripe at full strength.
        binding.heroCard.setCardBackgroundColor(ColorUtils.compositeColors(
                ColorUtils.setAlphaComponent(color, 20), ContextCompat.getColor(this, R.color.ds_surface)));
        binding.heroStripe.setBackgroundColor(color);
        binding.heroChip.setStatus(category, color);

        if (animatedReading != r.getId()) {
            animatedReading = r.getId();
            Motion.countUp(binding.pm25, r.getPm25(), v -> ReadingFormat.oneDecimal(v, locale));
        }
        binding.heroGauge.setFraction(AirGauge.fraction(r.getPm25(), r.getCategory()));
        ReadingAdvice tip = AirAdvice.of(r.getCategory(), adviceText);
        List<String> advice = r.getHealthAdvice();
        String line = tip != null ? tip.headline : advice.isEmpty() ? null : advice.get(0);
        binding.heroAdvice.setText(line);
        binding.heroAdvice.setVisibility(line == null ? View.GONE : View.VISIBLE);

        AirSourceInfo source = AirSourceInfo.of(r, null);
        String sourceText = source.caption == AirSourceInfo.Caption.LIVE ? getString(R.string.ui_tag_live)
                : source.caption == AirSourceInfo.Caption.SIMULATED ? getString(R.string.ui_tag_simulated) : "";
        binding.heroSource.setText(sourceText);
        binding.heroSource.setVisibility(sourceText.isEmpty() ? View.GONE : View.VISIBLE);
        String time = PakistanTime.format(r.getRecordedAt(), PakistanTime.DATE_TIME, locale);
        binding.heroUpdated.setText(time == null ? "" : getString(R.string.home_air_updated, time));
        binding.heroAttribution.setVisibility(source.hasLive ? View.VISIBLE : View.GONE);
        binding.heroCard.setContentDescription(getString(R.string.ui_home_air_description, category,
                ReadingFormat.oneDecimal(r.getPm25(), locale), sourceText));
    }

    private boolean profileFailed() {
        UiState<UserDto> state = home.getUser().getValue();
        return state != null && state.getStatus() == UiState.Status.ERROR;
    }

    // ---------- water ----------

    private void renderWater() {
        UiState<WaterReadingDto> state = water.getLatest().getValue();
        StationDto station = user == null ? null : user.getHomeStation();
        if (state != null && state.getStatus() == UiState.Status.SUCCESS && state.getData() != null) {
            waterShown = state.getData();
        }
        WaterReadingDto r = station != null && waterShown != null && waterShown.getStation() != null
                && waterShown.getStation().getId() == station.getId() ? waterShown : null;

        boolean waiting = r == null && !(user != null && station == null) && !(user == null && profileFailed())
                && !(state != null && state.getStatus() == UiState.Status.ERROR);
        Motion.pulse(binding.waterSkeleton, waiting);
        binding.waterLine.setVisibility(waiting ? View.GONE : View.VISIBLE);
        binding.waterChip.setVisibility(r == null ? View.GONE : View.VISIBLE);
        if (r != null) {
            binding.waterChip.setStatus(WaterLevelStyle.levelLabel(r.getStatus(),
                            getResources().getStringArray(R.array.water_level_labels)),
                    ContextCompat.getColor(this, WaterLevelStyle.color(r.getStatus())));
            // Water is always simulated, and says so.
            binding.waterLine.setText(getString(R.string.home_water_line,
                    getString(R.string.home_water_simulated), waterSummary(r)));
        } else if (user != null && station == null) {
            binding.waterLine.setText(R.string.home_water_no_station);
        } else if (user == null && profileFailed()) {
            // Without the profile there is no station to ask about, so nothing is "loading".
            binding.waterLine.setText(R.string.home_water_failed);
        } else if (state != null && state.getStatus() == UiState.Status.ERROR) {
            boolean none = state.getError() != null && state.getError().getHttpStatus() == 404;
            binding.waterLine.setText(none ? R.string.home_water_none : R.string.home_water_failed);
        } else {
            binding.waterLine.setText(R.string.home_water_loading);
        }
    }

    /** Which measurements are outside their limits, from the reading's own flags. */
    private String waterSummary(@NonNull WaterReadingDto r) {
        String[] labels = getResources().getStringArray(R.array.ui_water_param_plain);
        List<String> outside = new ArrayList<>();
        for (WaterReadingDto.Flag flag : r.getFlags()) {
            if (WaterLevelStyle.levelIndex(flag.getLevel()) > 0) {
                outside.add(WaterLevelStyle.parameterLabel(flag.getParameter(), labels));
            }
        }
        return outside.isEmpty()
                ? getString(R.string.home_water_all_normal)
                : getString(R.string.home_water_outside, String.join(", ", outside));
    }

    // ---------- alerts ----------

    /**
     * The banner and the bell badge; both hide on loading-without-data, errors and nothing unread.
     * The banner shows the MOST SEVERE unread alert (the newest among equals), not simply the newest one;
     * see {@link AlertBanner#of}.
     */
    private void renderAlerts(@Nullable UiState<AlertPageDto> state) {
        AlertBanner banner = AlertBanner.of(state, alerts.getLastPage(), alerts.getLocallyRead().getValue() == null
                ? Collections.<Long>emptySet() : alerts.getLocallyRead().getValue(), null, null);
        AlertBannerView.bind(binding.alertBanner, banner, true, v -> open(AlertsActivity.class));
        binding.alertsBadge.setVisibility(banner == null ? View.GONE : View.VISIBLE);
        if (banner == null) {
            binding.alertsBell.setContentDescription(getString(R.string.ui_alerts_bell));
        } else {
            String count = AlertBanner.countText(banner.unread);
            binding.alertsBadge.setText(count);
            binding.alertsBell.setContentDescription(getString(R.string.ui_alerts_bell_unread, count));
        }
    }

    // ---------- rain ----------

    /**
     * The Rain card. Its only data is the rain outlook of the plantation advice (P2) for the home station;
     * without one it is an action card that opens the Rainwater calculator. Nothing is made up.
     */
    private void renderRain() {
        UiState<RecommendationsDto> state = planting.getRecommendations().getValue();
        StationDto station = user == null ? null : user.getHomeStation();
        boolean waiting = station != null
                ? station.getRegion() != null && (state == null || state.getStatus() == UiState.Status.LOADING)
                : user == null && !profileFailed();
        Motion.pulse(binding.rainSkeleton, waiting);
        binding.rainTitle.setVisibility(waiting ? View.GONE : View.VISIBLE);
        binding.rainLine.setVisibility(waiting ? View.GONE : View.VISIBLE);
        if (waiting) return;

        HomeRainCard card = HomeRainCard.of(station != null && state != null && state.getData() != null
                ? state.getData().getRainOutlook() : null);
        if (card.kind == HomeRainCard.Kind.OUTLOOK) {
            String[] phrases = getResources().getStringArray(R.array.ui_rain_short);
            binding.rainTitle.setText(phrases[Math.min(card.level, phrases.length - 1)]);
            binding.rainLine.setText(getString(R.string.ui_rain_mm, ReadingFormat.wholeNumber(card.mm,
                    Locale.getDefault())));
            binding.rainCard.setContentDescription(getString(R.string.ui_rain_card_description,
                    binding.rainTitle.getText(), binding.rainLine.getText()));
        } else {
            binding.rainTitle.setText(R.string.ui_rain_action);
            binding.rainLine.setText(R.string.ui_rain_action_hint);
            binding.rainCard.setContentDescription(getString(R.string.ui_rain_action_description));
        }
    }

    /** Edge-to-edge: the ink header runs under the status bar, with a strip that stays when scrolled. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            ViewGroup.LayoutParams strip = binding.statusStrip.getLayoutParams();
            strip.height = bars.top;
            binding.statusStrip.setLayoutParams(strip);
            binding.header.setPadding(binding.header.getPaddingLeft(), bars.top,
                    binding.header.getPaddingRight(), binding.header.getPaddingBottom());
            binding.scroll.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
    }
}
