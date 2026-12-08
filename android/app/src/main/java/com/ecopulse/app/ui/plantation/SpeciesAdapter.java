package com.ecopulse.app.ui.plantation;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.ecopulse.app.R;
import com.ecopulse.app.databinding.ItemSpeciesBinding;
import com.ecopulse.app.network.dto.SpeciesDto;

import java.util.Objects;
import java.util.function.Consumer;

/** Rows of the species list: names, scientific name and water need. */
public class SpeciesAdapter extends ListAdapter<SpeciesDto, SpeciesAdapter.Holder> {

    private final String[] waterLabels;
    private final Consumer<SpeciesDto> onClick;

    public SpeciesAdapter(@NonNull String[] waterLabels, @NonNull Consumer<SpeciesDto> onClick) {
        super(DIFF);
        this.waterLabels = waterLabels;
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
        b.getRoot().setOnClickListener(v -> onClick.accept(s));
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
                    && Objects.equals(a.getWaterNeed(), b.getWaterNeed());
        }
    };
}
