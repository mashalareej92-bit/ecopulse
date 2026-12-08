package com.ecopulse.app.ui.home;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
import com.ecopulse.app.network.dto.UnreadCountDto;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.ui.common.RetrofitCallback;
import com.ecopulse.app.ui.common.UiState;

import retrofit2.Call;

/**
 * Home screen state. Calls U1 GET /users/me once when created (this also creates the device
 * profile on the backend, as the contract requires at startup). Survives rotation.
 */
public class HomeViewModel extends AndroidViewModel {

    private final ApiService api;
    private final MutableLiveData<UiState<UserDto>> user = new MutableLiveData<>();
    private Call<UserDto> inFlight;
    private final MutableLiveData<UiState<UnreadCountDto>> unreadAlerts = new MutableLiveData<>();
    private Call<UnreadCountDto> unreadCall;

    private boolean shownOnce;

    public HomeViewModel(@NonNull Application application) {
        super(application);
        api = ApiClient.getInstance(application).getService();
        loadUser();
    }

    @NonNull
    public LiveData<UiState<UserDto>> getUser() {
        return user;
    }

    /** Also used by the Snackbar Retry action. */
    public void loadUser() {
        if (inFlight != null) inFlight.cancel();
        inFlight = RetrofitCallback.enqueue(api.getMe(), user);
    }

    /**
     * Called every time Home becomes visible. Except for the first time (the constructor has just loaded it)
     * the profile is read again, so a home station or name saved in Settings shows at once. Kept here, not in
     * the activity, because the activity may be recreated while Settings is open.
     */
    public void onHomeShown() {
        if (shownOnce) loadUser();
        shownOnce = true;
        loadUnreadAlerts();
    }

    @NonNull
    public LiveData<UiState<UnreadCountDto>> getUnreadAlerts() {
        return unreadAlerts;
    }

    /** L2, for the Alerts card badge. Separate from the user load, so its failure affects nothing else. */
    public void loadUnreadAlerts() {
        if (unreadCall != null) unreadCall.cancel();
        unreadCall = RetrofitCallback.enqueue(api.getUnreadAlertCount(), unreadAlerts);
    }

    @Override
    protected void onCleared() {
        if (unreadCall != null) unreadCall.cancel();
        if (inFlight != null) inFlight.cancel();
    }
}
