package seyran.meliqyan.agromind;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HistoryAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    public static final int TYPE_NEW_CHAT = 0;
    public static final int TYPE_HEADER = 1;
    public static final int TYPE_ITEM = 2;

    public static class HistoryItem {
        int type;
        String title;
        Object data;

        HistoryItem(int type, String title, Object data) {
            this.type = type;
            this.title = title;
            this.data = data;
        }
    }

    private List<HistoryItem> items = new ArrayList<>();
    private final OnHistoryClickListener listener;
    private final OnDeleteClickListener deleteListener;
    private final Map<Integer, Float> revealedTranslations = new HashMap<>();

    public interface OnHistoryClickListener {
        void onItemClick(HistoryItem item);
    }

    public interface OnDeleteClickListener {
        void onDeleteClick(int position, HistoryItem item);
    }

    public HistoryAdapter(OnHistoryClickListener listener, OnDeleteClickListener deleteListener) {
        this.listener = listener;
        this.deleteListener = deleteListener;
    }

    public void setItems(List<HistoryItem> newItems) {
        this.items = newItems;
        revealedTranslations.clear();
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == TYPE_HEADER) {
            View view = new TextView(parent.getContext());
            view.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            view.setPadding(40, 32, 16, 8);
            return new HeaderViewHolder(view);
        } else {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_history, parent, false);
            return new ItemViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        HistoryItem item = items.get(position);
        if (holder instanceof HeaderViewHolder) {
            HeaderViewHolder h = (HeaderViewHolder) holder;
            TextView tv = (TextView) h.itemView;
            tv.setText(item.title);
            tv.setTextSize(14);
            tv.setAllCaps(true);
            tv.setTextColor(tv.getContext().getResources().getColor(R.color.dark_green));
        } else if (holder instanceof ItemViewHolder) {
            ItemViewHolder h = (ItemViewHolder) holder;
            h.tvName.setText(item.title);
            
            if (item.type == TYPE_NEW_CHAT) {
                h.vIndicator.setBackgroundColor(h.itemView.getContext().getResources().getColor(R.color.accent_orange));
                h.ivIcon.setImageResource(android.R.drawable.ic_input_add);
            } else {
                h.vIndicator.setBackgroundColor(h.itemView.getContext().getResources().getColor(R.color.primary_green));
                h.ivIcon.setImageResource(android.R.drawable.ic_menu_send);
            }

            if (item.type == TYPE_ITEM && revealedTranslations.containsKey(position)) {
                h.mainLayout.setTranslationX(revealedTranslations.get(position));
                h.deleteLayout.setVisibility(View.VISIBLE);
            } else {
                h.mainLayout.setTranslationX(0f);
                h.deleteLayout.setVisibility(View.GONE);
            }

            h.mainLayout.setOnClickListener(v -> {
                if (revealedTranslations.containsKey(position)) {
                    hideDelete(position);
                } else {
                    listener.onItemClick(item);
                }
            });

            h.deleteLayout.setOnClickListener(v -> {
                if (deleteListener != null) {
                    deleteListener.onDeleteClick(position, item);
                }
            });
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    public void revealDelete(int position, float translationX) {
        if (items.get(position).type == TYPE_ITEM) {
            revealedTranslations.put(position, translationX);
            notifyItemChanged(position);
        }
    }

    public void hideDelete(int position) {
        revealedTranslations.remove(position);
        notifyItemChanged(position);
    }

    public static class HeaderViewHolder extends RecyclerView.ViewHolder {
        public HeaderViewHolder(@NonNull View itemView) {
            super(itemView);
        }
    }

    public static class ItemViewHolder extends RecyclerView.ViewHolder {
        TextView tvName;
        View vIndicator;
        ImageView ivIcon;
        LinearLayout mainLayout, deleteLayout;

        public ItemViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvHistoryName);
            vIndicator = itemView.findViewById(R.id.vIndicator);
            ivIcon = itemView.findViewById(R.id.ivIcon);
            mainLayout = itemView.findViewById(R.id.mainLayout);
            deleteLayout = itemView.findViewById(R.id.deleteLayout);
        }
    }

    public static List<HistoryItem> buildList(List<ChatSession> generalChats, List<SavedLocation> locations, List<SavedPlant> plants) {
        List<HistoryItem> list = new ArrayList<>();
        list.add(new HistoryItem(TYPE_NEW_CHAT, "+ New Chat", null));
        
        if (generalChats != null && !generalChats.isEmpty()) {
            list.add(new HistoryItem(TYPE_HEADER, "General AI Chats", null));
            for (ChatSession s : generalChats) {
                list.add(new HistoryItem(TYPE_ITEM, s.getTitle(), s));
            }
        }
        
        if (plants != null && !plants.isEmpty()) {
            boolean hasPlantChats = false;
            for (SavedPlant p : plants) {
                if (p.getChatHistory() != null && !p.getChatHistory().isEmpty()) {
                    hasPlantChats = true;
                    break;
                }
            }
            if (hasPlantChats) {
                list.add(new HistoryItem(TYPE_HEADER, "Plant Analysis Chats", null));
                for (SavedPlant p : plants) {
                    if (p.getChatHistory() != null && !p.getChatHistory().isEmpty()) {
                        list.add(new HistoryItem(TYPE_ITEM, p.getName() + " (" + p.getDate() + ")", p));
                    }
                }
            }
        }

        if (locations != null && !locations.isEmpty()) {
            boolean hasLocationChats = false;
            for (SavedLocation loc : locations) {
                if (loc.getChatHistory() != null && !loc.getChatHistory().isEmpty()) {
                    hasLocationChats = true;
                    break;
                }
            }
            
            if (hasLocationChats) {
                list.add(new HistoryItem(TYPE_HEADER, "Location Based Chats", null));
                for (SavedLocation loc : locations) {
                    if (loc.getChatHistory() != null && !loc.getChatHistory().isEmpty()) {
                        list.add(new HistoryItem(TYPE_ITEM, loc.getName(), loc));
                    }
                }
            }
        }
        return list;
    }
}
