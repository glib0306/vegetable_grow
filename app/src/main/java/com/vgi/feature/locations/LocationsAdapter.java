package com.vgi.feature.locations;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import android.widget.GridLayout;
import android.widget.ImageView;
import com.vgi.R;
import com.vgi.core.utilities.Formats;
import com.vgi.domain.models.EnvironmentType;
import com.vgi.domain.models.Location;

import java.util.ArrayList;
import java.util.List;

/** Header (environment selector, SRS 9.2) followed by the user's locations. */
class LocationsAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    interface Listener {
        void onEnvironmentChosen(EnvironmentType type);
        void onLocationClicked(Location location);
    }

    private static final int TYPE_HEADER = 0;
    private static final int TYPE_ITEM = 1;

    private final Listener listener;
    private final List<Location> items = new ArrayList<>();

    LocationsAdapter(Listener listener) {
        this.listener = listener;
    }

    void submit(List<Location> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @Override public int getItemCount() { return items.size() + 1; }
    @Override public int getItemViewType(int position) { return position == 0 ? TYPE_HEADER : TYPE_ITEM; }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inf = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_HEADER) {
            View v = inf.inflate(R.layout.header_locations, parent, false);
            GridLayout grid = v.findViewById(R.id.environment_grid);
            int m = Math.round(4 * parent.getResources().getDisplayMetrics().density);
            for (EnvironmentType t : EnvironmentType.values()) {
                View tile = inf.inflate(R.layout.item_env_tile, grid, false);
                tile.setBackgroundResource(EnvStyle.tile(t));
                ((ImageView) tile.findViewById(R.id.env_icon)).setImageResource(EnvStyle.icon(t));
                ((TextView) tile.findViewById(R.id.env_label)).setText(t.getDisplayName());
                tile.setOnClickListener(c -> listener.onEnvironmentChosen(t));
                GridLayout.LayoutParams lp = new GridLayout.LayoutParams(
                        GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f));
                lp.width = 0;
                lp.height = tile.getLayoutParams().height;
                lp.setMargins(m, m, m, m);
                grid.addView(tile, lp);
            }
            return new RecyclerView.ViewHolder(v) { };
        }
        return new ItemHolder(inf.inflate(R.layout.item_location, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        if (position == 0) {
            holder.itemView.findViewById(R.id.empty_locations).setVisibility(items.isEmpty() ? View.VISIBLE : View.GONE);
            return;
        }
        Location l = items.get(position - 1);
        ItemHolder h = (ItemHolder) holder;
        h.name.setText(l.name);
        h.icon.setImageResource(EnvStyle.icon(l.environment));
        h.icon.setBackgroundResource(EnvStyle.tile(l.environment));
        h.detail.setText(l.environment.getDisplayName() + " · " + Formats.area(h.itemView.getContext(), l.areaM2));
        h.itemView.setOnClickListener(v -> listener.onLocationClicked(l));
    }

    static class ItemHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView detail;
        final ImageView icon;

        ItemHolder(View v) {
            super(v);
            name = v.findViewById(R.id.location_name);
            detail = v.findViewById(R.id.location_detail);
            icon = v.findViewById(R.id.location_icon);
        }
    }
}
