package com.ecopulse.app.ui.onboarding;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/** Whether the first-launch introduction has been finished or skipped. */
public final class OnboardingPrefs {

    private static final String FILE = "ui";
    private static final String DONE = "onboardingDone";

    private OnboardingPrefs() { }

    public static boolean isDone(@NonNull Context context) {
        return prefs(context).getBoolean(DONE, false);
    }

    public static void setDone(@NonNull Context context) {
        prefs(context).edit().putBoolean(DONE, true).apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }
}
