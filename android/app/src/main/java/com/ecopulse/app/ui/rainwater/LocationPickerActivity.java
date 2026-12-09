package com.ecopulse.app.ui.rainwater;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.ecopulse.app.BuildConfig;
import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityLocationPickerBinding;
import com.ecopulse.app.ui.map.CartoVoyagerTileSource;
import com.ecopulse.app.ui.map.MapActivity;

import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Marker;

/**
 * Pick a point on the map for the Rainwater calculator: tap to place the pin, Confirm returns it, Back cancels.
 * Same osmdroid settings, tile source and attribution as the Map screen.
 */
public class LocationPickerActivity extends AppCompatActivity {

    public static final String EXTRA_LATITUDE = "com.ecopulse.app.extra.PICK_LATITUDE";
    public static final String EXTRA_LONGITUDE = "com.ecopulse.app.extra.PICK_LONGITUDE";
    private static final String STATE_LAT = "pin_lat";
    private static final String STATE_LON = "pin_lon";
    private static final double START_ZOOM = 11.0;
    private static final double MIN_ZOOM = 3.0;

    private ActivityLocationPickerBinding binding;
    private MapView mapView;
    private Marker pin;
    @Nullable private GeoPoint picked;

    /** The intent that opens the picker centred on a point. */
    @NonNull
    public static Intent intent(@NonNull Context context, double latitude, double longitude) {
        return new Intent(context, LocationPickerActivity.class)
                .putExtra(EXTRA_LATITUDE, latitude).putExtra(EXTRA_LONGITUDE, longitude);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Must run before the MapView is inflated.
        MapActivity.configureOsmdroid(getApplicationContext());
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
        binding = ActivityLocationPickerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();

        double lat = getIntent().getDoubleExtra(EXTRA_LATITUDE, PlaceCatalog.ISLAMABAD.latitude);
        double lon = getIntent().getDoubleExtra(EXTRA_LONGITUDE, PlaceCatalog.ISLAMABAD.longitude);
        if (!PlaceCatalog.validPoint(lat, lon)) {
            lat = PlaceCatalog.ISLAMABAD.latitude;
            lon = PlaceCatalog.ISLAMABAD.longitude;
        }
        setUpMap(lat, lon);
        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_LAT)) {
            pinAt(new GeoPoint(savedInstanceState.getDouble(STATE_LAT), savedInstanceState.getDouble(STATE_LON)));
        }
        binding.confirm.setOnClickListener(v -> confirm());
    }

    private void setUpMap(double lat, double lon) {
        mapView = binding.map;
        if (CartoVoyagerTileSource.hasKey(BuildConfig.CARTO_API_KEY)) {
            mapView.setTileSource(new CartoVoyagerTileSource(BuildConfig.CARTO_API_KEY));
            binding.attribution.setText(R.string.map_attribution_carto);
        } else {
            mapView.setTileSource(TileSourceFactory.MAPNIK);
            binding.attribution.setText(R.string.map_attribution);
        }
        mapView.setMultiTouchControls(true);
        mapView.setTilesScaledToDpi(true);
        mapView.setMinZoomLevel(MIN_ZOOM);
        mapView.getController().setZoom(START_ZOOM);
        mapView.getController().setCenter(new GeoPoint(lat, lon));

        pin = new Marker(mapView);
        pin.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        pin.setInfoWindow(null);
        mapView.getOverlays().add(new MapEventsOverlay(new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
                pinAt(p);
                return true;
            }

            @Override
            public boolean longPressHelper(GeoPoint p) {
                return false;
            }
        }));
    }

    private void pinAt(@NonNull GeoPoint point) {
        picked = point;
        pin.setPosition(point);
        if (!mapView.getOverlays().contains(pin)) mapView.getOverlays().add(pin);
        mapView.invalidate();
        binding.pickedCoordinates.setText(getString(R.string.picker_coordinates,
                PlaceCatalog.coordinates(point.getLatitude(), point.getLongitude())));
        binding.confirm.setEnabled(true);
    }

    private void confirm() {
        if (picked == null) return;
        setResult(RESULT_OK, new Intent()
                .putExtra(EXTRA_LATITUDE, picked.getLatitude())
                .putExtra(EXTRA_LONGITUDE, picked.getLongitude()));
        finish();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (picked != null) {
            outState.putDouble(STATE_LAT, picked.getLatitude());
            outState.putDouble(STATE_LON, picked.getLongitude());
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        mapView.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        mapView.onDetach();
        super.onDestroy();
    }

    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.appBar.setPadding(bars.left, bars.top, bars.right, 0);
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) binding.panel.getLayoutParams();
            lp.bottomMargin = bars.bottom;
            binding.panel.setLayoutParams(lp);
            return insets;
        });
    }
}
