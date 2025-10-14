package com.example.plantapp;

import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class HistoryAdapter extends RecyclerView.Adapter<HistoryAdapter.ViewHolder> {
    private List<HistoryItem> historyList;
    private OnItemClickListener listener;

    public interface OnItemClickListener {
        void onItemClick(HistoryItem item);
    }

    public HistoryAdapter(List<HistoryItem> historyList, OnItemClickListener listener) {
        this.historyList = historyList;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_history, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        HistoryItem item = historyList.get(position);
        holder.bind(item, listener);
    }

    @Override
    public int getItemCount() {
        return historyList.size();
    }

    public void updateData(List<HistoryItem> newItems) {
        historyList.clear();
        historyList.addAll(newItems);
        notifyDataSetChanged();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private TextView txtLeaf;
        private TextView txtDisease;
        private TextView txtDate;
        private TextView txtRemedies;
        private View statusIndicator;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            txtLeaf = itemView.findViewById(R.id.txt_leaf);
            txtDisease = itemView.findViewById(R.id.txt_disease);
            txtDate = itemView.findViewById(R.id.txt_date);
            txtRemedies = itemView.findViewById(R.id.txt_remedies);
            statusIndicator = itemView.findViewById(R.id.status_indicator);
        }

        public void bind(final HistoryItem item, final OnItemClickListener listener) {
            // Set leaf name with emoji
            txtLeaf.setText("🌿 " + item.getLeafName());
            
            // Set disease name with appropriate emoji
            String disease = item.getDiseaseName();
            if (disease != null && !disease.equals("Healthy")) {
                txtDisease.setText("⚠️ " + disease);
                statusIndicator.setBackgroundResource(R.drawable.bg_status_warning);
            } else {
                txtDisease.setText("✅ Healthy");
                statusIndicator.setBackgroundResource(R.drawable.bg_status_healthy);
            }
            
            // Format the date from ISO 8601 format (e.g., 2025-08-23T07:33:35.000Z)
            try {
                String dateString = item.getCheckedAt();
                // Remove milliseconds and 'Z' if present
                dateString = dateString.split("\\.")[0].replace("Z", "");
                
                SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault());
                SimpleDateFormat outputFormat = new SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault());
                
                Date date = inputFormat.parse(dateString);
                String formattedDate = outputFormat.format(date);
                txtDate.setText(formattedDate);
            } catch (ParseException e) {
                Log.e("HistoryAdapter", "Error parsing date: " + item.getCheckedAt(), e);
                txtDate.setText(item.getCheckedAt());
            }
            
            // Truncate remedies if too long
            String remedies = item.getRemedies();
            if (remedies != null && remedies.length() > 100) {
                remedies = remedies.substring(0, 100) + "...";
            }
            txtRemedies.setText(remedies);

            itemView.setOnClickListener(v -> listener.onItemClick(item));
        }
    }
}
