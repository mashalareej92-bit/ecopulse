package com.ecopulse.app.ui.plantation;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ActivityPlantationBinding;
import com.ecopulse.app.network.dto.RecommendationsDto;
import com.ecopulse.app.network.dto.RegionDto;
import com.ecopulse.app.ui.common.Motion;
import com.ecopulse.app.ui.common.UiState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Plantation advisor (P1, P2): pick a region and season, see what to plant; tap a species for details. */
public class PlantationActivity extends AppCompatActivity {

    /** Optional: the region to open on (Home passes the home station's). */
    public static final String EXTRA_REGION = "com.ecopulse.app.extra.REGION";

    private ActivityPlantationBinding binding;
    private PlantationViewModel viewModel;
    private SpeciesAdapter adapter;
    private String[] rainTips;
    private List<RegionDto> regions = Collections.emptyList();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);

        binding = ActivityPlantationBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
        applyInsets();

        adapter = new SpeciesAdapter(getResources().getStringArray(R.array.plantation_water_need_labels),
                getResources().getStringArray(R.array.plantation_context_labels),
                species -> startActivity(SpeciesActivity.intent(this, species)));
        binding.list.setLayoutManager(new LinearLayoutManager(this));
        binding.list.setAdapter(adapter);
        rainTips = getResources().getStringArray(RainTip.TIPS_ARRAY);

        viewModel = new ViewModelProvider(this).get(PlantationViewModel.class);
        binding.retry.setOnClickListener(v -> viewModel.retry());
        binding.learnMore.setOnClickListener(v -> {
            boolean open = binding.honesty.getVisibility() != View.VISIBLE;
            binding.honesty.setVisibility(open ? View.VISIBLE : View.GONE);
            binding.learnMore.setText(open ? R.string.ui_show_less : R.string.ui_learn_more);
        });
        binding.emptyState.stateTitle.setText(R.string.plantation_empty);
        binding.emptyState.stateHint.setText(R.string.ui_species_empty_hint);
        // Restored from the ViewModel instead: a system-restored text would filter the list to one item.
        binding.region.setSaveEnabled(false);
        binding.region.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < regions.size()) viewModel.selectRegion(regions.get(position).getCode());
        });
        // A click, not a checked-change listener: showing the server's season must not count as a choice.
        binding.chipSpring.setOnClickListener(v -> viewModel.selectSeason("SPRING"));
        binding.chipMonsoon.setOnClickListener(v -> viewModel.selectSeason("MONSOON"));
        binding.chipSoilAny.setOnClickListener(v -> viewModel.selectSoil(null));
        binding.chipSoilSandy.setOnClickListener(v -> viewModel.selectSoil("SANDY"));
        binding.chipSoilLoamy.setOnClickListener(v -> viewModel.selectSoil("LOAMY"));
        binding.chipSoilClay.setOnClickListener(v -> viewModel.selectSoil("CLAY"));
        binding.soilGroup.check(soilChip(viewModel.getSoil()));

        String homeRegion = getIntent().getStringExtra(EXTRA_REGION);
        if (savedInstanceState == null && homeRegion != null) viewModel.selectRegion(homeRegion);
        viewModel.getRegions().observe(this, s -> render());
        viewModel.getRecommendations().observe(this, s -> render());
    }

    private void render() {
        UiState<List<RegionDto>> regionState = viewModel.getRegions().getValue();
        PlantationScreenState state = PlantationScreenState.of(regionState,
                viewModel.getRecommendations().getValue());

        if (regionState != null && regionState.getData() != null) showRegions(regionState.getData());
        binding.regionLayout.setEnabled(state.filtersEnabled);
        binding.chipSpring.setEnabled(state.filtersEnabled);
        binding.chipMonsoon.setEnabled(state.filtersEnabled);
        for (int i = 0; i < binding.soilGroup.getChildCount(); i++) {
            binding.soilGroup.getChildAt(i).setEnabled(state.filtersEnabled);
        }

        boolean loadingList = state.view == PlantationScreenState.View.LOADING;
        binding.progress.setVisibility(loadingList ? View.VISIBLE : View.GONE);
        Motion.pulse(binding.loadingState.getRoot(), loadingList);
        binding.errorView.setVisibility(state.view == PlantationScreenState.View.ERROR ? View.VISIBLE : View.GONE);
        binding.errorMessage.setText(state.errorText);
        boolean list = state.view == PlantationScreenState.View.LIST;
        boolean empty = state.view == PlantationScreenState.View.EMPTY;
        binding.advice.setVisibility(list || empty ? View.VISIBLE : View.GONE);
        // Only with the advice, and only when P2 sent a rain outlook.
        String rainTip = (list || empty) && state.data != null
                ? RainTip.of(state.data.getRainOutlook(), rainTips) : null;
        binding.rainTipCard.setVisibility(rainTip == null ? View.GONE : View.VISIBLE);
        binding.rainTip.setText(rainTip);
        binding.emptyState.getRoot().setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.list.setVisibility(list ? View.VISIBLE : View.GONE);
        binding.speciesHeader.setVisibility(list ? View.VISIBLE : View.GONE);

        showSeason(state.data);
        if (state.data != null) {
            binding.advice.setText(state.data.getAdvice());
            String summary = state.data.getFeasibility() == null ? null : state.data.getFeasibility().getSummary();
            binding.feasibilityCard.setVisibility(summary == null || summary.isEmpty() ? View.GONE : View.VISIBLE);
            binding.feasibility.setText(summary);
            adapter.submitList(state.data.getSpecies());
        }
    }

    private void showRegions(@NonNull List<RegionDto> list) {
        if (list != regions) {
            regions = list;
            List<String> labels = new ArrayList<>(list.size());
            for (RegionDto r : list) labels.add(r.getLabel());
            binding.region.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, labels));
        }
        for (RegionDto r : regions) {
            if (r.getCode().equals(viewModel.getRegion())) binding.region.setText(r.getLabel(), false);
        }
    }

    private int soilChip(String soil) {
        if ("SANDY".equals(soil)) return R.id.chipSoilSandy;
        if ("LOAMY".equals(soil)) return R.id.chipSoilLoamy;
        if ("CLAY".equals(soil)) return R.id.chipSoilClay;
        return R.id.chipSoilAny;
    }

    /** The chosen season, or the one the server picked. */
    private void showSeason(RecommendationsDto data) {
        String season = viewModel.getSeason() != null ? viewModel.getSeason()
                : data == null ? null : data.getSeason();
        if (season == null) return;
        binding.seasonGroup.check("MONSOON".equals(season) ? R.id.chipMonsoon : R.id.chipSpring);
    }

    /** Edge-to-edge, as on Home. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.appBar.setPadding(bars.left, bars.top, bars.right, 0);
            binding.body.setPadding(bars.left, 0, bars.right, bars.bottom);
            return insets;
        });
    }
}
