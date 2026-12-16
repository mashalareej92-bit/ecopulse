package com.ecopulse.app.ui.common;

import android.view.View;
import android.widget.GridLayout;

import androidx.annotation.NonNull;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;

import java.util.ArrayList;
import java.util.List;

/** A grid of {@link ChoiceTile}s where exactly one (or none, until chosen) is selected. */
public final class TileGroup {

    public interface OnChosen {
        void onChosen(int index);
    }

    private final GridLayout grid;
    private final List<ChoiceTile> tiles = new ArrayList<>();
    private final OnChosen listener;
    private int selected = -1;

    public TileGroup(@NonNull GridLayout grid, int columns, @NonNull OnChosen listener) {
        this.grid = grid;
        this.listener = listener;
        grid.setColumnCount(columns);
    }

    /** Adds a tile; the grid shares its width equally between the columns. */
    public void add(@NonNull ChoiceTile tile) {
        final int index = tiles.size();
        tiles.add(tile);
        GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED, 1f), GridLayout.spec(GridLayout.UNDEFINED, 1f));
        lp.width = 0;
        lp.height = GridLayout.LayoutParams.WRAP_CONTENT;
        int gap = Math.round(4 * grid.getResources().getDisplayMetrics().density);
        lp.setMargins(gap, gap, gap, gap);
        grid.addView(tile, lp);
        tile.setOnClickListener(v -> {
            select(index);
            listener.onChosen(index);
        });
        ViewCompat.setAccessibilityDelegate(tile, new androidx.core.view.AccessibilityDelegateCompat() {
            @Override
            public void onInitializeAccessibilityNodeInfo(@NonNull View host,
                                                          @NonNull AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.RadioButton");
                info.setCheckable(true);
                info.setChecked(index == selected);
            }
        });
    }

    /** Shows one tile as chosen; -1 clears. Does not call the listener. */
    public void select(int index) {
        selected = index;
        for (int i = 0; i < tiles.size(); i++) tiles.get(i).setChecked(i == index);
    }

    public int getSelected() { return selected; }

    public void setEnabled(boolean enabled) {
        for (ChoiceTile tile : tiles) tile.setEnabled(enabled);
    }
}
