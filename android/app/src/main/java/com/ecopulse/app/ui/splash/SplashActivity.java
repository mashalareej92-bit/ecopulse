package com.ecopulse.app.ui.splash;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.animation.LinearInterpolator;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivitySplashBinding;
import com.ecopulse.app.ui.home.MainActivity;
import com.ecopulse.app.ui.onboarding.OnboardingActivity;
import com.ecopulse.app.ui.onboarding.OnboardingPrefs;

/**
 * The animated launch screen (about 2.7 seconds) that follows the system splash, then a fade into onboarding
 * (first launch) or Home. A tap skips it. With "remove animations" it shows one still frame for under a second.
 * It does no loading of its own, so it never delays any data: Home and the ViewModels start when it ends.
 */
public class SplashActivity extends AppCompatActivity {

    private ActivitySplashBinding binding;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private ValueAnimator animator;
    private boolean left;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // The launch theme only paints the system splash window.
        setTheme(R.style.Theme_EcoPulse);
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        // The sky is light, so status bar icons are dark.
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.splashRoot.setOnClickListener(v -> leave());
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (left) return;
        if (ValueAnimator.areAnimatorsEnabled()) {
            play();
        } else {
            // One still frame, the finished scene.
            show(1f);
            handler.postDelayed(this::leave, SplashTimeline.STILL_MS);
        }
    }

    @Override
    protected void onStop() {
        // Backgrounded mid-splash: stop, and play again from the start when it comes back.
        handler.removeCallbacksAndMessages(null);
        if (animator != null) animator.cancel();
        super.onStop();
    }

    private void play() {
        show(0f);
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(SplashTimeline.DURATION_MS);
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a -> show((float) a.getAnimatedValue()));
        animator.addListener(new AnimatorListenerAdapter() {
            private boolean cancelled;

            @Override
            public void onAnimationCancel(Animator a) {
                cancelled = true;
            }

            @Override
            public void onAnimationEnd(Animator a) {
                if (!cancelled) handler.postDelayed(SplashActivity.this::leave, 250);
            }
        });
        animator.start();
    }

    /** Draws the scene at this progress and fades the name and tagline in over it. */
    private void show(float progress) {
        binding.scene.setProgress(progress);
        float brand = SplashTimeline.brand(progress);
        binding.brandMark.setAlpha(brand);
        binding.brandName.setAlpha(brand);
        binding.brandName.setTranslationY((1f - brand) * 8f * getResources().getDisplayMetrics().density);
        binding.brandTagline.setAlpha(SplashTimeline.tagline(progress));
    }

    private void leave() {
        if (left) return;
        left = true;
        handler.removeCallbacksAndMessages(null);
        if (animator != null) animator.cancel();
        Class<?> next = OnboardingPrefs.isDone(this) ? MainActivity.class : OnboardingActivity.class;
        startActivity(new Intent(this, next));
        // The theme's fade-through window animation does the cross-fade.
        finish();
    }
}
