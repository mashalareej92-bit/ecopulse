package com.ecopulse.app.ui.home;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.ecopulse.app.network.ApiClient;
import com.ecopulse.app.network.ApiService;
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

    @Override
    protected void onCleared() {
        if (inFlight != null) inFlight.cancel();
    }
}
