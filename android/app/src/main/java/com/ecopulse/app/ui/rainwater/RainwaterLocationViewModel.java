package com.ecopulse.app.ui.rainwater;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.StationDto;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import java.util.ArrayList;
import java.util.List;

import retrofit2.Call;

/**
 * The Rainwater location: the chosen place (survives rotation, remembered between visits) and the stations and
 * home station that fill the chooser. Nothing here can block the calculator: if the stations or the profile do
 * not load, the bundled places and Islamabad are still there.
 */
public class RainwaterLocationViewModel extends AndroidViewModel {

    private static final String PREFS = "rainwater_location";
    private static final String KEY_NAME = "name";
    private static final String KEY_LAT = "lat";
    private static final String KEY_LON = "lon";

    private final SharedPreferences prefs;
    private final MutableLiveData<Place> selection = new MutableLiveData<>();
    private final MutableLiveData<UiState<List<StationDto>>> stations = new MutableLiveData<>();
    private final MutableLiveData<UiState<UserDto>> user = new MutableLiveData<>();
    private final boolean hadRemembered;
    private boolean chosen;
    private final Call<List<StationDto>> stationsCall;
    private final Call<UserDto> userCall;

    public RainwaterLocationViewModel(@NonNull Application application) {
        super(application);
        prefs = application.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Place remembered = readRemembered();
        hadRemembered = remembered != null;
        selection.setValue(PlaceCatalog.initial(remembered, null));

        ApiService api = ApiClient.getInstance(application).getService();
        stationsCall = RetrofitCallback.enqueue(api.getStations(), stations);
        userCall = RetrofitCallback.enqueue(api.getMe(), user);
    }

    @NonNull public LiveData<Place> getSelection() { return selection; }
    @NonNull public LiveData<UiState<List<StationDto>>> getStations() { return stations; }
    @NonNull public LiveData<UiState<UserDto>> getUser() { return user; }

    @NonNull
    public Place current() {
        Place place = selection.getValue();
        return place == null ? PlaceCatalog.ISLAMABAD : place;
    }

    /** The user chose this place (list, map or device): use it and remember it. */
    public void choose(@NonNull Place place) {
        chosen = true;
        selection.setValue(place);
        SharedPreferences.Editor edit = prefs.edit();
        if (place.name == null) edit.remove(KEY_NAME); else edit.putString(KEY_NAME, place.name);
        edit.putString(KEY_LAT, Double.toString(place.latitude))
                .putString(KEY_LON, Double.toString(place.longitude))
                .apply();
    }

    /** The home station, once the profile is in; it replaces the default only, never a remembered or chosen place. */
    public void onUserLoaded(@Nullable UserDto profile) {
        if (chosen || hadRemembered || profile == null || profile.getHomeStation() == null) return;
        StationDto s = profile.getHomeStation();
        Place home = new Place(s.getName(), s.getLatitude(), s.getLongitude(), Place.Kind.STATION);
        if (PlaceCatalog.validPoint(home.latitude, home.longitude)) selection.setValue(PlaceCatalog.initial(null, home));
    }

    /** The stations as places, in the order the API gave them. */
    @NonNull
    public List<Place> stationPlaces() {
        List<Place> out = new ArrayList<>();
        UiState<List<StationDto>> state = stations.getValue();
        if (state == null || state.getData() == null) return out;
        for (StationDto s : state.getData()) {
            if (s.getName() != null && PlaceCatalog.validPoint(s.getLatitude(), s.getLongitude())) {
                out.add(new Place(s.getName(), s.getLatitude(), s.getLongitude(), Place.Kind.STATION));
            }
        }
        return out;
    }

    @Nullable
    private Place readRemembered() {
        String lat = prefs.getString(KEY_LAT, null);
        String lon = prefs.getString(KEY_LON, null);
        if (lat == null || lon == null) return null;
        try {
            double la = Double.parseDouble(lat);
            double lo = Double.parseDouble(lon);
            if (!PlaceCatalog.validPoint(la, lo)) return null;
            String name = prefs.getString(KEY_NAME, null);
            return new Place(name, la, lo, name == null ? Place.Kind.PIN : Place.Kind.CITY);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    @Override
    protected void onCleared() {
        stationsCall.cancel();
        userCall.cancel();
    }
}
