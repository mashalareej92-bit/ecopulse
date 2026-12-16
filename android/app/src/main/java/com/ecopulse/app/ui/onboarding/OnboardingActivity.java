package com.ecopulse.app.ui.onboarding;

import android.animation.ValueAnimator;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityOnboardingBinding;
import com.ecopulse.app.ui.home.MainActivity;

/**
 * First launch only: a brief brand moment, then three swipeable pages. Skip or "Get started" remembers it
 * (OnboardingPrefs) and opens Home. There is no sign-up.
 */
public class OnboardingActivity extends AppCompatActivity {

    private static final String STATE_PAGE = "page";
    private static final long INTRO_MS = 900;

    private ActivityOnboardingBinding binding;
    private LinearLayoutManager layoutManager;
    private int page;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(true);
        binding = ActivityOnboardingBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applyInsets();

        OnboardingAdapter adapter = new OnboardingAdapter();
        layoutManager = new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false);
        binding.pages.setLayoutManager(layoutManager);
        binding.pages.setAdapter(adapter);
        PagerSnapHelper snap = new PagerSnapHelper();
        snap.attachToRecyclerView(binding.pages);
        binding.pages.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView view, int dx, int dy) {
                View centred = snap.findSnapView(layoutManager);
                if (centred != null) showPage(layoutManager.getPosition(centred));
            }
        });

        binding.skip.setOnClickListener(v -> finishOnboarding());
        binding.next.setOnClickListener(v -> {
            if (page >= adapter.getItemCount() - 1) finishOnboarding();
            else binding.pages.smoothScrollToPosition(page + 1);
        });

        page = savedInstanceState == null ? 0 : savedInstanceState.getInt(STATE_PAGE);
        binding.pages.scrollToPosition(page);
        showPage(page);
        showIntro(savedInstanceState == null);
    }

    /** The brand mark and name for a moment, then it fades to the first page. */
    private void showIntro(boolean fresh) {
        if (!fresh || !ValueAnimator.areAnimatorsEnabled()) {
            binding.intro.setVisibility(View.GONE);
            return;
        }
        binding.intro.animate().alpha(0f).setStartDelay(INTRO_MS).setDuration(300)
                .withEndAction(() -> binding.intro.setVisibility(View.GONE)).start();
    }

    private void showPage(int position) {
        page = position;
        int count = binding.dots.getChildCount();
        for (int i = 0; i < count; i++) {
            // The selected dot is a wider pill; the width is set here, as a drawable cannot resize its view.
            View dot = binding.dots.getChildAt(i);
            dot.setSelected(i == position);
            ViewGroup.LayoutParams size = dot.getLayoutParams();
            size.width = getResources().getDimensionPixelSize(i == position ? R.dimen.ds_space_6 : R.dimen.ds_space_2);
            dot.setLayoutParams(size);
        }
        binding.dots.setContentDescription(getString(R.string.onboarding_page_position, position + 1, count));
        boolean last = position == count - 1;
        binding.next.setText(last ? R.string.onboarding_start : R.string.onboarding_next);
        binding.skip.setVisibility(last ? View.INVISIBLE : View.VISIBLE);
    }

    private void finishOnboarding() {
        OnboardingPrefs.setDone(this);
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_PAGE, page);
    }

    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.content.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
    }
}
