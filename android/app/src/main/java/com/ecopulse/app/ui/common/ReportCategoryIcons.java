package com.ecopulse.app.ui.common;

import androidx.annotation.DrawableRes;
import androidx.annotation.Nullable;

import com.ecopulse.app.R;

/** The icon of each report category, shared by the map, the report form, the list and the detail. */
public final class ReportCategoryIcons {

    private ReportCategoryIcons() { }

    @DrawableRes
    public static int of(@Nullable String category) {
        if (category == null) return R.drawable.ic_ds_more;
        switch (category) {
            case "SMOKE": return R.drawable.ic_ds_smoke;
            case "WASTE_BURNING": return R.drawable.ic_ds_fire;
            case "GARBAGE_DUMPING": return R.drawable.ic_ds_trash;
            case "WATER_POLLUTION": return R.drawable.ic_ds_water;
            case "INDUSTRIAL": return R.drawable.ic_ds_factory;
            default: return R.drawable.ic_ds_more;
        }
    }
}
