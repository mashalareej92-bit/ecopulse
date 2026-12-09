package com.ecopulse.app.ui.map;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.location.Location;
import android.os.Bundle;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.ecopulse.app.BuildConfig;
import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityMapBinding;
import com.ecopulse.app.databinding.SheetReportBinding;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.ErrorParser;
import com.ecopulse.app.network.dto.ReportDto;
import com.ecopulse.app.ui.common.PakistanTime;
import com.ecopulse.app.ui.common.PhotoViewer;
import com.ecopulse.app.ui.common.ReportCategoryLabels;
import com.ecopulse.app.ui.common.UiState;
import com.ecopulse.app.ui.reports.ReportDetailActivity;
import com.ecopulse.app.ui.reports.ReportDetailViewModel;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.snackbar.Snackbar;

import org.osmdroid.api.IGeoPoint;
import org.osmdroid.config.Configuration;
import org.osmdroid.config.IConfigurationProvider;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.modules.SqlTileWriter;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Overlay;
import org.osmdroid.views.overlay.Polygon;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Locale;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Pollution reports on an OpenStreetMap map (osmdroid): one marker per report, or a heatmap of
 * coloured circles built on the device by HeatmapAggregator (the server-side M5 is not built).
 * Overlays are drawn even when tiles cannot load (offline), on the blank map.
 * Tiles are CARTO Voyager when the build has a CARTO key, otherwise OSM Mapnik.
 */
public class MapActivity extends AppCompatActivity {

    /** Roughly half the 0.01° cell, so neighbouring circles almost touch. */
    private static final double CIRCLE_RADIUS_M = 500;
    /** About 35% opacity: the streets stay readable under the circles. */
    private static final int CIRCLE_FILL_ALPHA = 90;
    private static final double LOCATION_ZOOM = 14.0;
    private static final double MIN_ZOOM = 3.0;
    private static final String TAG = "MapActivity";
    /** CARTO allows caching on the device for 30 days at most; one day of margin. */
    private static final long CARTO_TILE_LIFETIME_MS = TimeUnit.DAYS.toMillis(29);
    private static final boolean USE_CARTO = CartoVoyagerTileSource.hasKey(BuildConfig.CARTO_API_KEY);
    private static boolean warnedNoKey;

    private ActivityMapBinding binding;
    private MapViewModel viewModel;
    private MapView mapView;
    private MapPins pins;
    private ReportDetailViewModel photos;
    /** The report whose sheet is open (-1 for none) and the sheet itself. */
    private long selectedId = -1;
    @Nullable private BottomSheetDialog sheet;
    @Nullable private SheetReportBinding sheetViews;
    /** Markers on the map by report id, so a pin can change look without redrawing everything. */
    private final Map<Long, Marker> markersById = new HashMap<>();
    private FusedLocationProviderClient locationClient;
    private String[] categoryLabels;
    /** Markers or circles currently on the map, so a redraw can remove exactly these. */
    private final List<Overlay> dataOverlays = new ArrayList<>();

    private final ActivityResultLauncher<String[]> locationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), this::onLocationPermissionResult);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Must run before the MapView is inflated.
        configureOsmdroid(getApplicationContext());
        deleteExpiredTiles();

        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
        binding = ActivityMapBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();

        viewModel = new ViewModelProvider(this).get(MapViewModel.class);
        locationClient = LocationServices.getFusedLocationProviderClient(this);
        pins = new MapPins(this);
        photos = new ViewModelProvider(this).get(ReportDetailViewModel.class);
        photos.getPhoto().observe(this, this::renderSheetPhoto);
        categoryLabels = getResources().getStringArray(R.array.report_category_labels);

        setUpMap();
        setUpControls();
        binding.retry.setOnClickListener(v -> viewModel.load());
        binding.myLocation.setOnClickListener(v -> requestLocation());

        viewModel.getReports().observe(this, this::render);
    }

    /**
     * osmdroid settings: identify the app to the tile servers (their usage policies ask for a real user
     * agent) and keep the tile cache in app-private storage, so no storage permission is needed.
     * load() first, because it reads saved settings that would otherwise overwrite ours.
     */
    public static void configureOsmdroid(Context context) {
        IConfigurationProvider config = Configuration.getInstance();
        config.load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE));
        config.setUserAgentValue(context.getPackageName());
        File base = new File(context.getFilesDir(), "osmdroid");
        config.setOsmdroidBasePath(base);
        config.setOsmdroidTileCache(new File(context.getCacheDir(), "osmdroid-tiles"));
        // The CARTO key is part of the tile URL, and these settings make osmdroid log URLs.
        config.setDebugMode(false);
        config.setDebugMapTileDownloader(false);
        config.setMapTileDownloaderFollowRedirects(true);
        // CARTO tiles expire within its 30 days; OSM tiles keep the lifetime their server sends.
        config.setExpirationOverrideDuration(USE_CARTO ? CARTO_TILE_LIFETIME_MS : null);
    }

    /**
     * osmdroid still shows an expired tile while it fetches a new one (and always when offline), so expired
     * tiles are deleted whenever the map is opened. Off the main thread: it is database work.
     */
    private static void deleteExpiredTiles() {
        new Thread(() -> {
            try {
                new SqlTileWriter().runCleanupOperation(Long.MAX_VALUE, 500, 0L, false);
            } catch (RuntimeException e) {
                Log.w(TAG, "Could not delete expired map tiles", e);
            }
        }, "tile-cleanup").start();
    }

    /** CARTO with its credit when there is a key; otherwise plain OSM, never CARTO's "key required" tiles. */
    private void setUpTileSource() {
        if (USE_CARTO) {
            mapView.setTileSource(new CartoVoyagerTileSource(BuildConfig.CARTO_API_KEY));
            binding.attribution.setText(R.string.map_attribution_carto);
            return;
        }
        if (!warnedNoKey) {
            warnedNoKey = true;
            Log.w(TAG, "No carto.apiKey in local.properties: using OpenStreetMap tiles");
        }
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        binding.attribution.setText(R.string.map_attribution);
    }

    private void setUpMap() {
        mapView = binding.map;
        setUpTileSource();
        mapView.setMultiTouchControls(true);
        mapView.setTilesScaledToDpi(true);
        mapView.setMinZoomLevel(MIN_ZOOM);

        double[] camera = viewModel.getCamera();
        if (camera != null) {
            mapView.getController().setZoom(camera[2]);
            mapView.getController().setCenter(new GeoPoint(camera[0], camera[1]));
        } else {
            mapView.getController().setZoom(MapViewModel.DEFAULT_ZOOM);
            mapView.getController().setCenter(new GeoPoint(MapViewModel.DEFAULT_LAT, MapViewModel.DEFAULT_LON));
        }

        // Bottom layer: a tap on empty map closes an open sheet. Markers and circles are above it,
        // so they still get their taps first.
        mapView.getOverlays().add(0, new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                if (sheet != null) sheet.dismiss();
                return false;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return false;
            }
        }));
    }

    /** Period and mode chips: restored from the ViewModel first, then listened to. */
    private void setUpControls() {
        binding.daysGroup.check(chipForDays(viewModel.getDays()));
        binding.daysGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (!ids.isEmpty()) viewModel.setDays(daysForChip(ids.get(0)));
        });

        binding.modeGroup.check(viewModel.getMode() == MapViewModel.Mode.HEATMAP
                ? R.id.chipHeatmap : R.id.chipMarkers);
        binding.modeGroup.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            viewModel.setMode(ids.get(0) == R.id.chipHeatmap ? MapViewModel.Mode.HEATMAP : MapViewModel.Mode.MARKERS);
            drawReports(viewModel.getLastReports());
        });
    }

    private static int chipForDays(int days) {
        if (days == 7) return R.id.chipDays7;
        if (days == 90) return R.id.chipDays90;
        return R.id.chipDays30;
    }

    private static int daysForChip(int chipId) {
        if (chipId == R.id.chipDays7) return 7;
        if (chipId == R.id.chipDays90) return 90;
        return 30;
    }

    // ---------- states ----------

    private void render(@Nullable UiState<List<ReportDto>> state) {
        if (state == null) return;
        boolean loading = state.getStatus() == UiState.Status.LOADING;
        binding.progress.setVisibility(loading ? View.VISIBLE : View.GONE);

        switch (state.getStatus()) {
            case LOADING:
                // The previous markers stay on the map until the new list arrives.
                binding.errorCard.setVisibility(View.GONE);
                binding.emptyView.setVisibility(View.GONE);
                break;
            case SUCCESS:
                binding.errorCard.setVisibility(View.GONE);
                List<ReportDto> reports = viewModel.getLastReports();
                drawReports(reports);
                binding.emptyView.setVisibility(reports.isEmpty() ? View.VISIBLE : View.GONE);
                if (viewModel.consumeAutoCenter()) centerOn(reports);
                break;
            case ERROR:
                // The map and the last successful markers stay visible under the error.
                AppError error = state.getError();
                binding.errorCard.setVisibility(View.VISIBLE);
                binding.errorMessage.setText(error != null ? error.getMessage() : ErrorParser.MSG_UNKNOWN);
                binding.emptyView.setVisibility(View.GONE);
                drawReports(viewModel.getLastReports());
                break;
        }
    }

    /** First load only: the average position of the reports, or Islamabad when there are none. */
    private void centerOn(List<ReportDto> reports) {
        double[] center = HeatmapAggregator.averageCenter(HeatmapAggregator.toPoints(reports));
        GeoPoint point = center == null
                ? new GeoPoint(MapViewModel.DEFAULT_LAT, MapViewModel.DEFAULT_LON)
                : new GeoPoint(center[0], center[1]);
        mapView.getController().setZoom(MapViewModel.DEFAULT_ZOOM);
        mapView.getController().setCenter(point);
    }

    // ---------- drawing ----------

    /** Replaces the markers or circles with the given reports in the current mode. */
    private void drawReports(List<ReportDto> reports) {
        mapView.getOverlays().removeAll(dataOverlays);
        dataOverlays.clear();
        markersById.clear();

        boolean heatmap = viewModel.getMode() == MapViewModel.Mode.HEATMAP;
        if (heatmap) {
            for (HeatmapAggregator.Cell cell : HeatmapAggregator.fromReports(reports)) {
                dataOverlays.add(circleFor(cell));
            }
        } else {
            for (ReportDto report : reports) {
                dataOverlays.add(markerFor(report));
            }
        }
        mapView.getOverlays().addAll(dataOverlays);
        mapView.invalidate();

        binding.legend.setVisibility(heatmap ? View.VISIBLE : View.GONE);
        binding.reportCount.setVisibility(viewModel.hasLoadedOnce() ? View.VISIBLE : View.GONE);
        binding.reportCount.setText(getResources().getQuantityString(
                R.plurals.map_report_count, reports.size(), reports.size()));
    }

    private Marker markerFor(ReportDto report) {
        Marker marker = new Marker(mapView);
        marker.setPosition(new GeoPoint(report.getLatitude(), report.getLongitude()));
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        marker.setTitle(ReportCategoryLabels.label(report.getCategory(), categoryLabels));
        marker.setRelatedObject(report);
        marker.setInfoWindow(null);
        marker.setIcon(pins.pin(report.getCategory(), report.getId() == selectedId));
        marker.setOnMarkerClickListener((m, map) -> {
            showReportSheet(report);
            return true;
        });
        markersById.put(report.getId(), marker);
        return marker;
    }

    private Polygon circleFor(HeatmapAggregator.Cell cell) {
        Polygon circle = new Polygon(mapView);
        circle.setPoints(Polygon.pointsAsCircle(
                new GeoPoint(cell.getCenterLat(), cell.getCenterLon()), CIRCLE_RADIUS_M));
        int color = ContextCompat.getColor(this, colorFor(cell.getIntensity()));
        circle.getFillPaint().setColor(ColorUtils.setAlphaComponent(color, CIRCLE_FILL_ALPHA));
        circle.getOutlinePaint().setColor(color);
        circle.getOutlinePaint().setStrokeWidth(dp(1.5f));
        int count = cell.getCount();
        circle.setOnClickListener((polygon, map, tapped) -> {
            Snackbar.make(binding.main,
                    getResources().getQuantityString(R.plurals.map_cell_reports, count, count),
                    Snackbar.LENGTH_SHORT).setAnchorView(binding.myLocation).show();
            return true;
        });
        return circle;
    }

    @ColorRes
    private static int colorFor(HeatmapAggregator.Intensity intensity) {
        switch (intensity) {
            case HIGH: return R.color.ds_sev_unhealthy;
            case MEDIUM: return R.color.ds_sev_sensitive;
            default: return R.color.ds_sev_moderate;
        }
    }

    // ---------- report sheet ----------

    /** Opens the sheet for a tapped marker and gives the marker its "selected" look. */
    private void showReportSheet(@NonNull ReportDto report) {
        if (sheet != null) {
            // Another marker was tapped while a sheet is open: swap it quietly.
            BottomSheetDialog old = sheet;
            sheet = null;
            old.dismiss();
        }
        setSelected(report);

        SheetReportBinding views = SheetReportBinding.inflate(getLayoutInflater());
        views.sheetCategory.setStatus(ReportCategoryLabels.label(report.getCategory(), categoryLabels),
                ContextCompat.getColor(this, R.color.ds_tide));
        views.sheetDescription.setText(report.getDescription());
        String time = PakistanTime.format(report.getCreatedAt(), PakistanTime.DATE_TIME, Locale.getDefault());
        views.sheetTime.setText(time == null ? "" : time);
        views.sheetTime.setVisibility(time == null ? View.GONE : View.VISIBLE);
        views.sheetPlace.setText(getString(R.string.report_detail_coordinates,
                String.format(Locale.US, "%.5f", report.getLatitude()),
                String.format(Locale.US, "%.5f", report.getLongitude())));
        views.sheetDetails.setOnClickListener(v -> {
            startActivity(ReportDetailActivity.intent(this, report.getId()));
            if (sheet != null) sheet.dismiss();
        });

        BottomSheetDialog dialog = new BottomSheetDialog(this);
        dialog.setContentView(views.getRoot());
        dialog.setOnDismissListener(d -> {
            if (sheet != dialog) return; // replaced by another sheet
            sheet = null;
            sheetViews = null;
            setSelected(null);
        });
        sheet = dialog;
        sheetViews = views;
        views.sheetPhotoBox.setVisibility(report.hasPhoto() ? View.VISIBLE : View.GONE);
        if (report.hasPhoto()) {
            photos.start(report.getId());
            renderSheetPhoto(photos.getPhoto().getValue());
        }
        dialog.show();
    }

    /** Marks one report's pin as chosen (null for none) and puts the previous one back. */
    private void setSelected(@Nullable ReportDto report) {
        Marker before = markersById.get(selectedId);
        selectedId = report == null ? -1 : report.getId();
        if (before != null && before.getRelatedObject() instanceof ReportDto) {
            before.setIcon(pins.pin(((ReportDto) before.getRelatedObject()).getCategory(), false));
        }
        Marker now = markersById.get(selectedId);
        if (now != null && report != null) now.setIcon(pins.pin(report.getCategory(), true));
        mapView.invalidate();
    }

    /** Photo of the open sheet: loading, the picture (tap to enlarge) or "unavailable". */
    private void renderSheetPhoto(@Nullable UiState<Bitmap> state) {
        SheetReportBinding views = sheetViews;
        if (views == null || views.sheetPhotoBox.getVisibility() != View.VISIBLE) return;
        Bitmap bitmap = state == null ? null : state.getData();
        boolean failed = state != null && state.getStatus() == UiState.Status.ERROR;
        boolean loading = !failed && bitmap == null;
        views.sheetPhotoProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        views.sheetPhotoUnavailable.setVisibility(failed ? View.VISIBLE : View.GONE);
        views.sheetPhoto.setVisibility(bitmap != null ? View.VISIBLE : View.GONE);
        views.sheetPhoto.setImageBitmap(bitmap);
        views.sheetPhoto.setOnClickListener(bitmap == null ? null : v -> PhotoViewer.show(this, bitmap, getString(R.string.report_detail_photo)));
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics());
    }

    // ---------- lifecycle (osmdroid needs these) ----------

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        // Remember the camera for rotation; onPause always runs before the activity is recreated.
        IGeoPoint center = mapView.getMapCenter();
        viewModel.saveCamera(center.getLatitude(), center.getLongitude(), mapView.getZoomLevelDouble());
        mapView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        // An open sheet would leak its window; drop it without the selection bookkeeping.
        if (sheet != null) {
            BottomSheetDialog open = sheet;
            sheet = null;
            sheetViews = null;
            open.dismiss();
        }
        // Frees tile threads and caches of this MapView.
        if (mapView != null) mapView.onDetach();
        super.onDestroy();
    }

    // ---------- location (same pattern as the Rainwater and New report screens) ----------

    private void requestLocation() {
        if (hasLocationPermission()) {
            fetchLastLocation();
        } else {
            locationPermission.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    private void onLocationPermissionResult(Map<String, Boolean> grants) {
        if (Boolean.TRUE.equals(grants.get(Manifest.permission.ACCESS_FINE_LOCATION))
                || Boolean.TRUE.equals(grants.get(Manifest.permission.ACCESS_COARSE_LOCATION))) {
            fetchLastLocation();
        } else {
            showMessage(R.string.map_location_denied);
        }
    }

    private boolean hasLocationPermission() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    // Checked by hasLocationPermission() just above; SecurityException is still caught in case it is revoked.
    @SuppressLint("MissingPermission")
    private void fetchLastLocation() {
        if (!hasLocationPermission()) {
            showMessage(R.string.map_location_denied);
            return;
        }
        try {
            locationClient.getLastLocation()
                    .addOnSuccessListener(this, this::onLocation)
                    .addOnFailureListener(this, e -> showMessage(R.string.map_location_unavailable));
        } catch (SecurityException e) {
            showMessage(R.string.map_location_denied);
        }
    }

    private void onLocation(@Nullable Location location) {
        if (location == null) {
            showMessage(R.string.map_location_unavailable);
            return;
        }
        // The user chose where to look: the first load must not move the map away again.
        viewModel.cancelAutoCenter();
        mapView.getController().setZoom(Math.max(mapView.getZoomLevelDouble(), LOCATION_ZOOM));
        mapView.getController().animateTo(new GeoPoint(location.getLatitude(), location.getLongitude()));
    }

    private void showMessage(@StringRes int message) {
        Snackbar.make(binding.main, message, Snackbar.LENGTH_LONG).setAnchorView(binding.myLocation).show();
    }

    /** Edge-to-edge, as on Home: app bar under the status bar; the map area ends above the nav bar. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.appBar.setPadding(bars.left, bars.top, bars.right, 0);
            binding.mapArea.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
    }
}
