package com.paperpilot.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.paperpilot.R;

import java.util.ArrayList;
import java.util.List;

public class CardAdapter extends RecyclerView.Adapter<CardAdapter.ViewHolder> {

    public static class CardItem {
        public final String title;
        public final String subtitle;
        public final String badge;
        public final int badgeColor;
        public final String primaryLabel;
        public final String secondaryLabel;
        public final Runnable onPrimaryClick;
        public final Runnable onSecondaryClick;

        public CardItem(
                String title,
                String subtitle,
                String badge,
                int badgeColor,
                String primaryLabel,
                String secondaryLabel,
                Runnable onPrimaryClick,
                Runnable onSecondaryClick
        ) {
            this.title = title;
            this.subtitle = subtitle;
            this.badge = badge;
            this.badgeColor = badgeColor;
            this.primaryLabel = primaryLabel;
            this.secondaryLabel = secondaryLabel;
            this.onPrimaryClick = onPrimaryClick;
            this.onSecondaryClick = onSecondaryClick;
        }
    }

    private final List<CardItem> items = new ArrayList<>();

    public void setItems(List<CardItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CardItem item = items.get(position);
        holder.tvTitle.setText(item.title);
        holder.tvSubtitle.setText(item.subtitle);
        holder.tvBadge.setText(item.badge);
        holder.tvBadge.setTextColor(item.badgeColor);

        if (item.primaryLabel != null && item.onPrimaryClick != null) {
            holder.btnPrimary.setVisibility(View.VISIBLE);
            holder.btnPrimary.setText(item.primaryLabel);
            holder.btnPrimary.setOnClickListener(v -> item.onPrimaryClick.run());
        } else {
            holder.btnPrimary.setVisibility(View.GONE);
        }

        if (item.secondaryLabel != null && item.onSecondaryClick != null) {
            holder.btnSecondary.setVisibility(View.VISIBLE);
            holder.btnSecondary.setText(item.secondaryLabel);
            holder.btnSecondary.setOnClickListener(v -> item.onSecondaryClick.run());
        } else {
            holder.btnSecondary.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView tvTitle;
        final TextView tvSubtitle;
        final TextView tvBadge;
        final Button btnPrimary;
        final Button btnSecondary;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tv_item_title);
            tvSubtitle = itemView.findViewById(R.id.tv_item_subtitle);
            tvBadge = itemView.findViewById(R.id.tv_item_badge);
            btnPrimary = itemView.findViewById(R.id.btn_item_primary);
            btnSecondary = itemView.findViewById(R.id.btn_item_secondary);
        }
    }
}

