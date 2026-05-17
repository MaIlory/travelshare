package com.example.travelshare.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.travelshare.R;
import com.example.travelshare.model.ChatTarget;

import java.util.ArrayList;
import java.util.List;

public class ChatTargetAdapter extends RecyclerView.Adapter<ChatTargetAdapter.ChatTargetViewHolder> {
    public interface OnChatTargetClickListener {
        void onChatTargetClick(ChatTarget target);
    }

    private final List<ChatTarget> targets = new ArrayList<>();
    private final OnChatTargetClickListener listener;

    public ChatTargetAdapter(OnChatTargetClickListener listener) {
        this.listener = listener;
    }

    public void setTargets(List<ChatTarget> newTargets) {
        targets.clear();
        if (newTargets != null) {
            targets.addAll(newTargets);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChatTargetViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_target, parent, false);
        return new ChatTargetViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatTargetViewHolder holder, int position) {
        holder.bind(targets.get(position));
    }

    @Override
    public int getItemCount() {
        return targets.size();
    }

    class ChatTargetViewHolder extends RecyclerView.ViewHolder {
        private final TextView textTitle;
        private final TextView textSubtitle;

        ChatTargetViewHolder(@NonNull View itemView) {
            super(itemView);
            textTitle = itemView.findViewById(R.id.textChatTargetTitle);
            textSubtitle = itemView.findViewById(R.id.textChatTargetSubtitle);
        }

        void bind(ChatTarget target) {
            textTitle.setText(target.getTitle());
            textSubtitle.setText(target.getSubtitle());
            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onChatTargetClick(target);
                }
            });
        }
    }
}
