package com.example.travelshare.view.notifications;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.travelshare.R;
import com.example.travelshare.adapter.NotificationAdapter;
import com.example.travelshare.databinding.ActivityNotificationsBinding;
import com.example.travelshare.model.AppNotification;
import com.example.travelshare.repository.NotificationRepository;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.view.auth.LoginActivity;
import com.example.travelshare.view.feed.PhotoDetailActivity;
import com.example.travelshare.view.profile.UserProfileActivity;

import java.util.ArrayList;
import java.util.List;

public class NotificationsActivity extends AppCompatActivity implements NotificationAdapter.OnNotificationClickListener {

    private ActivityNotificationsBinding binding;
    private NotificationRepository notificationRepository;
    private NotificationAdapter notificationAdapter;
    private List<AppNotification> notifications = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityNotificationsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        notificationRepository = new NotificationRepository();
        setupToolbar();
        setupRecyclerView();
        setupActions();
        loadNotifications();
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupRecyclerView() {
        notificationAdapter = new NotificationAdapter(this);
        binding.recyclerNotifications.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerNotifications.setAdapter(notificationAdapter);
    }

    private void setupActions() {
        binding.swipeRefresh.setOnRefreshListener(this::loadNotifications);
        binding.buttonSignIn.setOnClickListener(v -> startActivity(new Intent(this, LoginActivity.class)));
    }

    private void loadNotifications() {
        String userId = FirebaseUtil.getCurrentUserId();
        if (userId == null) {
            binding.swipeRefresh.setRefreshing(false);
            binding.layoutAuthRequired.setVisibility(View.VISIBLE);
            binding.recyclerNotifications.setVisibility(View.GONE);
            binding.layoutEmptyState.setVisibility(View.GONE);
            return;
        }

        binding.layoutAuthRequired.setVisibility(View.GONE);
        notificationRepository.getUserNotifications(userId, new NotificationRepository.NotificationListCallback() {
            @Override
            public void onSuccess(List<AppNotification> items) {
                binding.swipeRefresh.setRefreshing(false);
                notifications = items == null ? new ArrayList<>() : new ArrayList<>(items);
                notificationAdapter.setNotifications(notifications);
                boolean empty = notifications.isEmpty();
                binding.layoutEmptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
                binding.recyclerNotifications.setVisibility(empty ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onError(Exception e) {
                binding.swipeRefresh.setRefreshing(false);
                Toast.makeText(NotificationsActivity.this, R.string.error_load_notifications, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onNotificationClick(AppNotification notification) {
        if (notification == null) {
            return;
        }

        notificationRepository.markAsRead(notification.getNotificationId(), new NotificationRepository.ActionCallback() {
            @Override
            public void onSuccess() {
                loadNotifications();
            }

            @Override
            public void onError(Exception e) {
                // Ignore visual update failure
            }
        });

        if (notification.getPhotoId() != null && !notification.getPhotoId().trim().isEmpty()) {
            Intent intent = new Intent(this, PhotoDetailActivity.class);
            intent.putExtra(Constants.EXTRA_PHOTO_ID, notification.getPhotoId());
            startActivity(intent);
        } else if (notification.getFromUserId() != null && !notification.getFromUserId().trim().isEmpty()) {
            Intent intent = new Intent(this, UserProfileActivity.class);
            intent.putExtra(Constants.EXTRA_USER_ID, notification.getFromUserId());
            startActivity(intent);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
