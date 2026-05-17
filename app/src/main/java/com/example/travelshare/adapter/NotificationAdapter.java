package com.example.travelshare.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.travelshare.R;
import com.example.travelshare.model.AppNotification;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.TimeUtils;

import java.util.ArrayList;
import java.util.List;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.NotificationViewHolder> {

    public interface OnNotificationClickListener {
        void onNotificationClick(AppNotification notification);
    }

    private final List<AppNotification> notifications = new ArrayList<>();
    private final OnNotificationClickListener listener;

    public NotificationAdapter(OnNotificationClickListener listener) {
        this.listener = listener;
    }

    public void setNotifications(List<AppNotification> newNotifications) {
        notifications.clear();
        if (newNotifications != null) {
            notifications.addAll(newNotifications);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public NotificationViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_notification, parent, false);
        return new NotificationViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NotificationViewHolder holder, int position) {
        holder.bind(notifications.get(position));
    }

    @Override
    public int getItemCount() {
        return notifications.size();
    }

    class NotificationViewHolder extends RecyclerView.ViewHolder {
        private final ImageView imageType;
        private final TextView textMessage;
        private final TextView textTime;
        private final View unreadDot;

        NotificationViewHolder(@NonNull View itemView) {
            super(itemView);
            imageType = itemView.findViewById(R.id.imageNotificationType);
            textMessage = itemView.findViewById(R.id.textNotificationMessage);
            textTime = itemView.findViewById(R.id.textNotificationTime);
            unreadDot = itemView.findViewById(R.id.viewUnreadDot);
        }

        void bind(AppNotification notification) {
            textMessage.setText(notification.getMessage());
            textTime.setText(TimeUtils.getRelativeTimeString(notification.getCreatedAt()));
            unreadDot.setVisibility(notification.isRead() ? View.GONE : View.VISIBLE);

            int iconRes = android.R.drawable.ic_menu_info_details;
            if (Constants.NOTIFICATION_TYPE_NEW_LIKE.equals(notification.getType())) {
                iconRes = android.R.drawable.btn_star_big_on;
            } else if (Constants.NOTIFICATION_TYPE_NEW_COMMENT.equals(notification.getType())) {
                iconRes = android.R.drawable.ic_menu_edit;
            } else if (Constants.NOTIFICATION_TYPE_NEW_FOLLOWER.equals(notification.getType())) {
                iconRes = android.R.drawable.ic_menu_myplaces;
            } else if (Constants.NOTIFICATION_TYPE_NEW_PHOTO.equals(notification.getType())) {
                iconRes = android.R.drawable.ic_menu_camera;
            }
            imageType.setImageResource(iconRes);

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onNotificationClick(notification);
                }
            });
        }
    }
}
