package com.example.travelshare.adapter;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.travelshare.R;
import com.example.travelshare.model.ChatMessage;
import com.example.travelshare.repository.MessageRepository;
import com.example.travelshare.utils.TimeUtils;

import java.util.ArrayList;
import java.util.List;

public class ChatMessageAdapter extends RecyclerView.Adapter<ChatMessageAdapter.ChatMessageViewHolder> {
    private final List<ChatMessage> messages = new ArrayList<>();
    private final String currentUserId;
    private final OnMessageActionListener messageActionListener;

    public interface OnMessageActionListener {
        void onJoinGroupInvitation(ChatMessage message);
        void onOpenSharedPost(ChatMessage message);
    }

    public ChatMessageAdapter(String currentUserId) {
        this(currentUserId, null);
    }

    public ChatMessageAdapter(String currentUserId, OnMessageActionListener messageActionListener) {
        this.currentUserId = currentUserId;
        this.messageActionListener = messageActionListener;
    }

    public void setMessages(List<ChatMessage> newMessages) {
        messages.clear();
        if (newMessages != null) {
            messages.addAll(newMessages);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ChatMessageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_chat_message, parent, false);
        return new ChatMessageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ChatMessageViewHolder holder, int position) {
        holder.bind(messages.get(position));
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    class ChatMessageViewHolder extends RecyclerView.ViewHolder {
        private final LinearLayout layoutRow;
        private final TextView textMessage;
        private final TextView textTime;
        private final Button buttonJoinGroupInvitation;

        ChatMessageViewHolder(@NonNull View itemView) {
            super(itemView);
            layoutRow = itemView.findViewById(R.id.layoutMessageRow);
            textMessage = itemView.findViewById(R.id.textMessageBody);
            textTime = itemView.findViewById(R.id.textMessageTime);
            buttonJoinGroupInvitation = itemView.findViewById(R.id.buttonJoinGroupInvitation);
        }

        void bind(ChatMessage message) {
            String messageBody = message.getText();
            if (MessageRepository.MESSAGE_TYPE_GROUP_INVITATION.equals(message.getMessageType())
                    && (messageBody == null || messageBody.trim().isEmpty())) {
                String groupName = message.getInvitationGroupName() == null ? "group" : message.getInvitationGroupName();
                messageBody = itemView.getContext().getString(R.string.group_invitation_message, groupName);
            } else if (MessageRepository.MESSAGE_TYPE_PHOTO_SHARE.equals(message.getMessageType())
                    && (messageBody == null || messageBody.trim().isEmpty())) {
                messageBody = itemView.getContext().getString(R.string.shared_post_message);
            }
            textMessage.setText(messageBody);
            textTime.setText(TimeUtils.getRelativeTimeString(message.getCreatedAt()));

            boolean isMine = currentUserId != null && currentUserId.equals(message.getSenderId());
            layoutRow.setGravity(isMine ? Gravity.END : Gravity.START);
            textMessage.setBackgroundResource(isMine ? R.drawable.bg_chat_bubble_mine : R.drawable.bg_chat_bubble_other);

            if (MessageRepository.MESSAGE_TYPE_GROUP_INVITATION.equals(message.getMessageType())
                    && !isMine
                    && message.getInvitationGroupId() != null
                    && !message.getInvitationGroupId().trim().isEmpty()) {
                buttonJoinGroupInvitation.setVisibility(View.VISIBLE);
                buttonJoinGroupInvitation.setText(R.string.join_group);
                buttonJoinGroupInvitation.setOnClickListener(v -> {
                    if (messageActionListener != null) {
                        messageActionListener.onJoinGroupInvitation(message);
                    }
                });
            } else if (MessageRepository.MESSAGE_TYPE_PHOTO_SHARE.equals(message.getMessageType())
                    && message.getSharedPhotoId() != null
                    && !message.getSharedPhotoId().trim().isEmpty()) {
                buttonJoinGroupInvitation.setVisibility(View.VISIBLE);
                buttonJoinGroupInvitation.setText(R.string.view_post);
                buttonJoinGroupInvitation.setOnClickListener(v -> {
                    if (messageActionListener != null) {
                        messageActionListener.onOpenSharedPost(message);
                    }
                });
            } else {
                buttonJoinGroupInvitation.setVisibility(View.GONE);
                buttonJoinGroupInvitation.setOnClickListener(null);
            }
        }
    }
}
