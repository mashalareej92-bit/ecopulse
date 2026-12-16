package com.ecopulse.app.ui.home;

import com.ecopulse.app.R;

/** The greeting for an hour of the day (0-23, device time). Plain Java. */
public final class HomeGreeting {

    private HomeGreeting() { }

    public static int forHour(int hour) {
        if (hour >= 5 && hour < 12) return R.string.home_morning;
        if (hour >= 12 && hour < 17) return R.string.home_afternoon;
        return R.string.home_evening;
    }
}
