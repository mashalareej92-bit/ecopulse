package com.ecopulse.app.ui.common;

import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.network.dto.StationDto;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.LongConsumer;

/** The station drop-down of the Air and Water screens (an exposed dropdown, like Rainwater's roof type). */
public final class StationPicker {

    private final MaterialAutoCompleteTextView view;
    private List<StationDto> stations = Collections.emptyList();

    public StationPicker(@NonNull MaterialAutoCompleteTextView view, @NonNull LongConsumer onSelected) {
        this.view = view;
        // Restored from the ViewModel instead: a system-restored text would filter the list to one item.
        view.setSaveEnabled(false);
        view.setOnItemClickListener((parent, item, position, id) -> {
            if (position >= 0 && position < stations.size()) onSelected.accept(stations.get(position).getId());
        });
    }

    /** Shows the list (only rebuilt when it is a new list) and the selected station's name. */
    public void show(@Nullable List<StationDto> list, long selectedId) {
        List<StationDto> newList = list == null ? Collections.emptyList() : list;
        if (newList != stations) {
            stations = newList;
            List<String> names = new ArrayList<>(stations.size());
            for (StationDto s : stations) names.add(s.getName());
            view.setAdapter(new ArrayAdapter<>(view.getContext(), android.R.layout.simple_list_item_1, names));
        }
        int index = StationSelection.indexOf(stations, selectedId);
        view.setText(index >= 0 ? stations.get(index).getName() : "", false);
    }

    public void setEnabled(boolean enabled) {
        view.setEnabled(enabled);
    }
}
