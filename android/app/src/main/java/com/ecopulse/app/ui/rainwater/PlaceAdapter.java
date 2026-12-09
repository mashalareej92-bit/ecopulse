package com.ecopulse.app.ui.rainwater;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.ecopulse.app.R;

import java.util.ArrayList;
import java.util.List;

/** Dropdown rows (name, coordinates) filtered by "contains", not by prefix like ArrayAdapter. */
final class PlaceAdapter extends BaseAdapter implements Filterable {

    private final LayoutInflater inflater;
    private List<Place> all = new ArrayList<>();
    private List<Place> shown = new ArrayList<>();

    PlaceAdapter(@NonNull Context context) {
        inflater = LayoutInflater.from(context);
    }

    void setPlaces(@NonNull List<Place> places) {
        all = new ArrayList<>(places);
        shown = new ArrayList<>(places);
        notifyDataSetChanged();
    }

    @Override public int getCount() { return shown.size(); }
    @Override public Place getItem(int position) { return shown.get(position); }
    @Override public long getItemId(int position) { return position; }

    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View row = convertView != null ? convertView : inflater.inflate(R.layout.item_place, parent, false);
        Place place = getItem(position);
        ((TextView) row.findViewById(R.id.placeName)).setText(place.name);
        ((TextView) row.findViewById(R.id.placeCoordinates)).setText(
                PlaceCatalog.coordinates(place.latitude, place.longitude));
        return row;
    }

    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                List<Place> hits = PlaceCatalog.filter(all, constraint == null ? null : constraint.toString());
                FilterResults results = new FilterResults();
                results.values = hits;
                results.count = hits.size();
                return results;
            }

            @Override
            @SuppressWarnings("unchecked")
            protected void publishResults(CharSequence constraint, FilterResults results) {
                shown = results.values == null ? new ArrayList<>() : (List<Place>) results.values;
                notifyDataSetChanged();
            }

            @Override
            public CharSequence convertResultToString(Object resultValue) {
                return resultValue == null ? "" : resultValue.toString();
            }
        };
    }
}
