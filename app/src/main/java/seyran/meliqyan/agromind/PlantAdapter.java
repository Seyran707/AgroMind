package seyran.meliqyan.agromind;

import android.text.Html;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PlantAdapter extends RecyclerView.Adapter<PlantAdapter.ViewHolder> {

    private List<SavedPlant> plantList;
    private final OnPlantClickListener listener;
    private final OnDeleteClickListener deleteListener;
    private final Map<Integer, Float> revealedTranslations = new HashMap<>();

    public interface OnPlantClickListener {
        void onPlantClick(SavedPlant plant);
    }

    public interface OnDeleteClickListener {
        void onDeleteClick(int position);
    }

    public PlantAdapter(List<SavedPlant> plantList, OnPlantClickListener listener, OnDeleteClickListener deleteListener) {
        this.plantList = plantList;
        this.listener = listener;
        this.deleteListener = deleteListener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_saved_plant, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        SavedPlant plant = plantList.get(position);
        holder.tvName.setText(plant.getName());
        holder.tvDate.setText(plant.getDate());
        
        if (plant.getAnalysis() != null) {
            holder.tvAnalysis.setText(Html.fromHtml(plant.getAnalysis(), Html.FROM_HTML_MODE_LEGACY));
        }

        String imagePath = plant.getImagePath();
        Object loadTarget = imagePath;
        if (imagePath != null && !imagePath.startsWith("http") && !imagePath.startsWith("content")) {
            loadTarget = new File(imagePath);
        }

        Glide.with(holder.itemView.getContext())
                .load(loadTarget)
                .centerCrop()
                .placeholder(android.R.drawable.ic_menu_gallery)
                .error(android.R.drawable.ic_menu_report_image) // Սխալի դեպքում ցույց կտա այս նշանը
                .into(holder.ivImage);

        if (revealedTranslations.containsKey(position)) {
            holder.mainLayout.setTranslationX(revealedTranslations.get(position));
            holder.deleteLayout.setVisibility(View.VISIBLE);
        } else {
            holder.mainLayout.setTranslationX(0f);
            holder.deleteLayout.setVisibility(View.GONE);
        }

        holder.btnShowAnalysis.setOnClickListener(v -> {
            if (listener != null) {
                listener.onPlantClick(plant);
            }
        });

        holder.itemView.setOnClickListener(v -> {
            if (revealedTranslations.containsKey(position)) {
                hideDelete(position);
            }
        });

        holder.deleteLayout.setOnClickListener(v -> {
            if (deleteListener != null) {
                deleteListener.onDeleteClick(holder.getBindingAdapterPosition());
            }
        });
    }

    @Override
    public int getItemCount() {
        return plantList.size();
    }

    public void updateList(List<SavedPlant> newList) {
        this.plantList = newList;
        revealedTranslations.clear();
        notifyDataSetChanged();
    }

    public void revealDelete(int position, float translationX) {
        revealedTranslations.put(position, translationX);
        notifyItemChanged(position);
    }

    public void hideDelete(int position) {
        revealedTranslations.remove(position);
        notifyItemChanged(position);
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivImage;
        TextView tvName, tvDate, tvAnalysis;
        LinearLayout mainLayout, deleteLayout;
        ImageButton btnShowAnalysis;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.ivPlantImage);
            tvName = itemView.findViewById(R.id.tvPlantName);
            tvDate = itemView.findViewById(R.id.tvPlantDate);
            tvAnalysis = itemView.findViewById(R.id.tvPlantAnalysisShort);
            mainLayout = itemView.findViewById(R.id.mainLayout);
            deleteLayout = itemView.findViewById(R.id.deleteLayout);
            btnShowAnalysis = itemView.findViewById(R.id.btnShowPlantAnalysis);
        }
    }
}
