package com.ecopulse.app.ui.home;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import com.ecopulse.app.R;
import com.ecopulse.app.network.AppError;
import com.ecopulse.app.network.dto.AirReadingDto;
import com.ecopulse.app.network.dto.UserDto;
import com.ecopulse.app.ui.common.UiState;
import com.google.gson.Gson;

import org.junit.Test;

/** Plain JVM test: the greeting and what the Home hero shows. */
public class HomeDashboardTest {

    private static final AppError NETWORK = new AppError(AppError.CODE_NETWORK, "No connection", 0, null);
    private static final AppError NOT_FOUND = new AppError("NOT_FOUND", "No readings", 404, null);
    private static final UserDto WITH_STATION = user("{\"homeStation\":{\"id\":3}}");
    private static final UserDto NO_STATION = user("{}");

    private static UserDto user(String json) {
        return new Gson().fromJson(json, UserDto.class);
    }

    private static AirReadingDto reading(long station) {
        return new Gson().fromJson("{\"id\":1,\"station\":{\"id\":" + station + "}}", AirReadingDto.class);
    }

    private static HomeHero.View view(UserDto user, UiState<AirReadingDto> latest, AirReadingDto shown) {
        return HomeHero.of(user, null, latest, shown).view;
    }

    @Test
    public void greeting_byHour() {
        assertEquals(R.string.home_evening, HomeGreeting.forHour(4));
        assertEquals(R.string.home_morning, HomeGreeting.forHour(5));
        assertEquals(R.string.home_morning, HomeGreeting.forHour(11));
        assertEquals(R.string.home_afternoon, HomeGreeting.forHour(12));
        assertEquals(R.string.home_afternoon, HomeGreeting.forHour(16));
        assertEquals(R.string.home_evening, HomeGreeting.forHour(17));
        assertEquals(R.string.home_evening, HomeGreeting.forHour(0));
    }

    @Test
    public void beforeTheProfile_loadingThenItsError() {
        assertEquals(HomeHero.View.LOADING, HomeHero.of(null, UiState.loading(), null, null).view);
        HomeHero failed = HomeHero.of(null, UiState.error(NETWORK), null, null);
        assertEquals(HomeHero.View.ERROR, failed.view);
        assertEquals("No connection", failed.errorText);
    }

    @Test
    public void noHomeStation_isThePrompt() {
        assertEquals(HomeHero.View.PROMPT, view(NO_STATION, null, reading(3)));
    }

    @Test
    public void reading_emptyAndError() {
        assertEquals(HomeHero.View.LOADING, view(WITH_STATION, UiState.loading(), null));
        assertEquals(HomeHero.View.READING, view(WITH_STATION, UiState.success(reading(3)), null));
        assertEquals(HomeHero.View.EMPTY, view(WITH_STATION, UiState.error(NOT_FOUND), null));
        assertEquals(HomeHero.View.ERROR, view(WITH_STATION, UiState.error(NETWORK), null));
    }

    @Test
    public void aRefreshKeepsTheReading_butNeverAnotherStationsOne() {
        assertEquals(HomeHero.View.READING, view(WITH_STATION, UiState.loading(), reading(3)));
        assertEquals(HomeHero.View.READING, view(WITH_STATION, UiState.error(NETWORK), reading(3)));
        assertEquals(HomeHero.View.LOADING, view(WITH_STATION, UiState.loading(), reading(9)));
        HomeHero stale = HomeHero.of(WITH_STATION, null, UiState.success(reading(9)), null);
        assertEquals(HomeHero.View.LOADING, stale.view);
        assertNull(stale.reading);
    }
}
