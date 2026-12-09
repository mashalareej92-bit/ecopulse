package com.ecopulse.app.ui.plantation;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ItemSpeciesBinding;
import com.ecopulse.app.network.dto.SpeciesDto;
import com.ecopulse.app.ui.common.ReadingFormat;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Rows of the species list: names, scientific name and water need. */
public class SpeciesAdapter extends ListAdapter<SpeciesDto, SpeciesAdapter.Holder> {

    private final String[] waterLabels;
    private final String[] contextLabels;
    private final Consumer<SpeciesDto> onClick;

    public SpeciesAdapter(@NonNull String[] waterLabels, @NonNull String[] contextLabels,
                          @NonNull Consumer<SpeciesDto> onClick) {
        super(DIFF);
        this.waterLabels = waterLabels;
        this.contextLabels = contextLabels;
        this.onClick = onClick;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(ItemSpeciesBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        SpeciesDto s = getItem(position);
        ItemSpeciesBinding b = holder.binding;
        b.name.setText(PlantationFormat.title(s.getCommonName(), s.getUrduName()));
        b.scientificName.setText(s.getScientificName());
        b.water.setText(b.getRoot().getContext().getString(R.string.plantation_water_need,
                PlantationFormat.waterNeed(s.getWaterNeed(), waterLabels)));
        bindFit(b, s);
        b.getRoot().setOnClickListener(v -> onClick.accept(s));
    }

    /** Fit chip, reasons and "best planted in". Each part is left out when the server did not send it. */
    private void bindFit(@NonNull ItemSpeciesBinding b, @NonNull SpeciesDto s) {
        Context context = b.getRoot().getContext();
        int label = FitText.verdictLabel(s.getFit());
        b.fitChip.setVisibility(label == 0 ? View.GONE : View.VISIBLE);
        if (label != 0) {
            b.fitChip.setText(label);
            b.fitChip.setBackgroundTintList(ColorStateList.valueOf(
                    ContextCompat.getColor(context, FitText.verdictColor(s.getFit()))));
            b.fitChip.setTextColor(ContextCompat.getColor(context, FitText.verdictTextColor(s.getFit())));
        }
        List<String> reasons = new ArrayList<>();
        for (int res : FitText.reasonStrings(s.getFitReasons())) reasons.add(context.getString(res));
        b.fitReasons.setVisibility(reasons.isEmpty() ? View.GONE : View.VISIBLE);
        b.fitReasons.setText(ReadingFormat.bullets(reasons));
        String places = FitText.contexts(s.getPlantingContext(), contextLabels);
        b.bestIn.setVisibility(places.isEmpty() ? View.GONE : View.VISIBLE);
        b.bestIn.setText(context.getString(R.string.plantation_best_in, places));
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemSpeciesBinding binding;

        Holder(ItemSpeciesBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }

    private static final DiffUtil.ItemCallback<SpeciesDto> DIFF = new DiffUtil.ItemCallback<SpeciesDto>() {
        @Override
        public boolean areItemsTheSame(@NonNull SpeciesDto a, @NonNull SpeciesDto b) {
            return a.getId() == b.getId();
        }

        @Override
        public boolean areContentsTheSame(@NonNull SpeciesDto a, @NonNull SpeciesDto b) {
            return Objects.equals(a.getCommonName(), b.getCommonName())
                    && Objects.equals(a.getUrduName(), b.getUrduName())
                    && Objects.equals(a.getScientificName(), b.getScientificName())
                    && Objects.equals(a.getWaterNeed(), b.getWaterNeed())
                    && Objects.equals(a.getFit(), b.getFit())
                    && a.getFitReasons().equals(b.getFitReasons())
                    && a.getPlantingContext().equals(b.getPlantingContext());
        }
    };
}
