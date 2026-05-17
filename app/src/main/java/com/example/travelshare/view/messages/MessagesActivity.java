package com.example.travelshare.view.messages;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.travelshare.R;
import com.example.travelshare.adapter.ChatTargetAdapter;
import com.example.travelshare.databinding.ActivityMessagesBinding;
import com.example.travelshare.model.ChatTarget;
import com.example.travelshare.model.Group;
import com.example.travelshare.model.User;
import com.example.travelshare.repository.GroupRepository;
import com.example.travelshare.repository.MessageRepository;
import com.example.travelshare.repository.UserRepository;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.view.auth.LoginActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

public class MessagesActivity extends AppCompatActivity implements ChatTargetAdapter.OnChatTargetClickListener {
    private ActivityMessagesBinding binding;
    private ChatTargetAdapter chatAdapter;
    private final GroupRepository groupRepository = new GroupRepository();
    private final UserRepository userRepository = new UserRepository();
    private final MessageRepository messageRepository = new MessageRepository();
    private int chatLoadVersion = 0;
    private String pendingSharedPhotoId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMessagesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (!FirebaseUtil.isUserAuthenticated()) {
            Toast.makeText(this, R.string.sign_in_to_use_messaging, Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        setupToolbar();
        setupList();
        setupActions();

        pendingSharedPhotoId = getIntent().getStringExtra(Constants.EXTRA_SHARED_PHOTO_ID);
        if (pendingSharedPhotoId != null && !pendingSharedPhotoId.trim().isEmpty()) {
            Toast.makeText(this, R.string.select_conversation_to_share, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        loadAllChats();
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbarMessages);
        binding.toolbarMessages.setNavigationOnClickListener(v -> finish());
    }

    private void setupList() {
        chatAdapter = new ChatTargetAdapter(this);
        binding.recyclerChats.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerChats.setAdapter(chatAdapter);
    }

    private void setupActions() {
        binding.fabCreateGroup.setOnClickListener(v -> showMessagingActionsDialog());
    }

    private void showMessagingActionsDialog() {
        String[] actions = {
                getString(R.string.create_group),
                getString(R.string.new_message)
        };
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.messaging_actions_title)
                .setItems(actions, (dialog, which) -> {
                    if (which == 0) {
                        openCreateGroupScreen();
                    } else {
                        openNewMessageDialog();
                    }
                })
                .show();
    }

    private void openCreateGroupScreen() {
        try {
            Class<?> clazz = Class.forName("com.example.travelshare.view.groups.CreateGroupActivity");
            startActivity(new Intent(this, clazz));
        } catch (ClassNotFoundException e) {
            try {
                Class<?> clazz = Class.forName("com.example.travelshare.view.groups.GroupsActivity");
                startActivity(new Intent(this, clazz));
            } catch (ClassNotFoundException ex) {
                Toast.makeText(this, R.string.create_group_unavailable, Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void openNewMessageDialog() {
        String currentUserId = FirebaseUtil.getCurrentUserId();
        if (currentUserId == null || currentUserId.trim().isEmpty()) {
            Toast.makeText(this, R.string.sign_in_to_use_messaging, Toast.LENGTH_SHORT).show();
            return;
        }

        userRepository.getAllUsers(250, new UserRepository.UserListCallback() {
            @Override
            public void onSuccess(List<User> users) {
                List<User> candidates = new ArrayList<>();
                if (users != null) {
                    for (User user : users) {
                        if (user == null || user.getUserId() == null || user.getUserId().trim().isEmpty()) {
                            continue;
                        }
                        if (currentUserId.equals(user.getUserId())) {
                            continue;
                        }
                        candidates.add(user);
                    }
                }

                if (candidates.isEmpty()) {
                    Toast.makeText(MessagesActivity.this, R.string.no_users_available, Toast.LENGTH_SHORT).show();
                    return;
                }

                showUserPickerDialog(candidates, currentUserId);
            }

            @Override
            public void onError(Exception e) {
                String message = e != null && e.getMessage() != null && !e.getMessage().trim().isEmpty()
                        ? e.getMessage()
                        : getString(R.string.error_load_users);
                Toast.makeText(MessagesActivity.this, message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showUserPickerDialog(List<User> candidates, String currentUserId) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_invite_member, null, false);
        EditText editSearch = dialogView.findViewById(R.id.editSearchUser);
        RecyclerView recyclerUsers = dialogView.findViewById(R.id.recyclerInviteUsers);
        TextView textNoUsers = dialogView.findViewById(R.id.textNoInviteCandidates);
        textNoUsers.setText(R.string.no_users_available);

        List<User> filteredUsers = new ArrayList<>(candidates);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.new_message)
                .setView(dialogView)
                .setNegativeButton(R.string.cancel, null)
                .create();

        ChatTargetAdapter pickerAdapter = new ChatTargetAdapter(target -> {
            User selected = findUserById(filteredUsers, target.getId());
            if (selected == null) {
                return;
            }
            dialog.dismiss();
            if (pendingSharedPhotoId != null && !pendingSharedPhotoId.trim().isEmpty()) {
                String title = selected.getDisplayName() != null && !selected.getDisplayName().trim().isEmpty()
                        ? selected.getDisplayName()
                        : (selected.getEmail() != null && !selected.getEmail().trim().isEmpty()
                        ? selected.getEmail()
                        : selected.getUserId());
                String subtitle = selected.getEmail() == null ? "" : selected.getEmail();
                ChatTarget shareTarget = new ChatTarget(selected.getUserId(), title, subtitle, "direct");
                sharePhotoToTarget(shareTarget, currentUserId);
            } else {
                openDirectChat(selected, currentUserId);
            }
        });

        recyclerUsers.setLayoutManager(new LinearLayoutManager(this));
        recyclerUsers.setAdapter(pickerAdapter);
        updateCandidates(pickerAdapter, textNoUsers, filteredUsers);

        editSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s == null ? "" : s.toString().trim().toLowerCase(Locale.ROOT);
                filteredUsers.clear();
                for (User user : candidates) {
                    if (matchesSearch(user, query)) {
                        filteredUsers.add(user);
                    }
                }
                updateCandidates(pickerAdapter, textNoUsers, filteredUsers);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        dialog.show();
    }

    private void updateCandidates(ChatTargetAdapter adapter, TextView emptyView, List<User> users) {
        List<ChatTarget> targets = new ArrayList<>();
        for (User user : users) {
            String title = user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty()
                    ? user.getDisplayName()
                    : (user.getEmail() != null && !user.getEmail().trim().isEmpty() ? user.getEmail() : user.getUserId());
            String subtitle = user.getEmail() == null ? "" : user.getEmail();
            targets.add(new ChatTarget(user.getUserId(), title, subtitle, "direct"));
        }
        adapter.setTargets(targets);
        emptyView.setVisibility(targets.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private User findUserById(List<User> users, String userId) {
        if (users == null || userId == null) {
            return null;
        }
        for (User user : users) {
            if (user != null && userId.equals(user.getUserId())) {
                return user;
            }
        }
        return null;
    }

    private boolean matchesSearch(User user, String query) {
        if (query == null || query.isEmpty()) {
            return true;
        }
        String displayName = user.getDisplayName() == null ? "" : user.getDisplayName().toLowerCase(Locale.ROOT);
        String email = user.getEmail() == null ? "" : user.getEmail().toLowerCase(Locale.ROOT);
        return displayName.contains(query) || email.contains(query);
    }

    private void openDirectChat(User user, String currentUserId) {
        if (user == null || user.getUserId() == null || user.getUserId().trim().isEmpty()) {
            return;
        }

        String title = user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty()
                ? user.getDisplayName()
                : (user.getEmail() != null && !user.getEmail().trim().isEmpty() ? user.getEmail() : user.getUserId());

        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(Constants.EXTRA_CHAT_TITLE, title);
        intent.putExtra(Constants.EXTRA_CHAT_TYPE, "direct");
        intent.putExtra(Constants.EXTRA_CHAT_PEER_ID, user.getUserId());
        intent.putExtra(Constants.EXTRA_CONVERSATION_ID, buildDirectConversationId(currentUserId, user.getUserId()));
        startActivity(intent);
    }

    private void loadAllChats() {
        String currentUserId = FirebaseUtil.getCurrentUserId();
        if (currentUserId == null) {
            return;
        }

        final int requestVersion = ++chatLoadVersion;
        List<ChatTarget> allTargets = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger pendingTasks = new AtomicInteger(2);

        messageRepository.getDirectConversations(currentUserId, new MessageRepository.DirectConversationListCallback() {
            @Override
            public void onSuccess(List<MessageRepository.DirectConversationSummary> conversations) {
                if (!isLatestLoad(requestVersion)) {
                    return;
                }
                if (conversations == null || conversations.isEmpty()) {
                    checkAndSortTargets(allTargets, pendingTasks, requestVersion);
                    return;
                }

                AtomicInteger remainingUsers = new AtomicInteger(conversations.size());
                for (MessageRepository.DirectConversationSummary conversation : conversations) {
                    userRepository.getUserById(conversation.getPeerUserId(), new UserRepository.UserCallback() {
                        @Override
                        public void onSuccess(User user) {
                            if (!isLatestLoad(requestVersion)) {
                                return;
                            }
                            ChatTarget target = buildDirectTarget(user, conversation.getPeerUserId());
                            target.setTimestamp(conversation.getLastMessageTimestamp());
                            allTargets.add(target);
                            if (remainingUsers.decrementAndGet() == 0) {
                                checkAndSortTargets(allTargets, pendingTasks, requestVersion);
                            }
                        }

                        @Override
                        public void onError(Exception e) {
                            if (!isLatestLoad(requestVersion)) {
                                return;
                            }
                            ChatTarget fallbackTarget = new ChatTarget(
                                    conversation.getPeerUserId(),
                                    getString(R.string.user_not_available),
                                    conversation.getPeerUserId(),
                                    "direct"
                            );
                            fallbackTarget.setTimestamp(conversation.getLastMessageTimestamp());
                            allTargets.add(fallbackTarget);
                            if (remainingUsers.decrementAndGet() == 0) {
                                checkAndSortTargets(allTargets, pendingTasks, requestVersion);
                            }
                        }
                    });
                }
            }

            @Override
            public void onError(Exception e) {
                if (!isLatestLoad(requestVersion)) {
                    return;
                }
                checkAndSortTargets(allTargets, pendingTasks, requestVersion);
            }
        });

        groupRepository.getUserGroups(currentUserId, new GroupRepository.GroupListCallback() {
            @Override
            public void onSuccess(List<Group> groups) {
                if (!isLatestLoad(requestVersion)) {
                    return;
                }
                if (groups != null) {
                    for (Group group : groups) {
                        if (group.getGroupId() == null || group.getGroupId().trim().isEmpty()) {
                            continue;
                        }
                        String subtitle = group.getDescription() == null ? "" : group.getDescription();
                        ChatTarget target = new ChatTarget(group.getGroupId(), group.getName(), subtitle, "group");
                        if (group.getCreatedAt() != null) {
                            target.setTimestamp(group.getCreatedAt().toDate().getTime());
                        }
                        allTargets.add(target);
                    }
                }
                publishPartialTargets(allTargets, requestVersion);
                checkAndSortTargets(allTargets, pendingTasks, requestVersion);
            }

            @Override
            public void onError(Exception e) {
                if (!isLatestLoad(requestVersion)) {
                    return;
                }
                checkAndSortTargets(allTargets, pendingTasks, requestVersion);
            }
        });
    }

    private ChatTarget buildDirectTarget(User user, String fallbackId) {
        String title;
        String subtitle;
        String userId;

        if (user != null && user.getUserId() != null && !user.getUserId().trim().isEmpty()) {
            userId = user.getUserId();
            title = user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty()
                    ? user.getDisplayName()
                    : (user.getEmail() != null ? user.getEmail() : userId);
            subtitle = user.getEmail() != null ? user.getEmail() : "";
        } else {
            userId = fallbackId;
            title = fallbackId;
            subtitle = "";
        }

        return new ChatTarget(userId, title, subtitle, "direct");
    }

    private void checkAndSortTargets(List<ChatTarget> allTargets, AtomicInteger pendingTasks, int requestVersion) {
        if (pendingTasks.decrementAndGet() == 0) {
            fetchTimestampsAndSort(allTargets, requestVersion);
        }
    }

    private void fetchTimestampsAndSort(List<ChatTarget> allTargets, int requestVersion) {
        if (!isLatestLoad(requestVersion)) {
            return;
        }
        if (allTargets.isEmpty()) {
            updateUI(allTargets, requestVersion);
            return;
        }

        String currentUserId = FirebaseUtil.getCurrentUserId();
        if (currentUserId == null) {
            updateUI(allTargets, requestVersion);
            return;
        }
        AtomicInteger remainingTimestamps = new AtomicInteger(allTargets.size());

        for (ChatTarget target : allTargets) {
            if ("direct".equals(target.getType()) && target.getTimestamp() > 0L) {
                if (remainingTimestamps.decrementAndGet() == 0) {
                    finalizeList(allTargets, requestVersion);
                }
                continue;
            }

            String conversationId;
            String scopedChatType;
            String scopedGroupId = null;
            if ("group".equals(target.getType())) {
                conversationId = "group_" + target.getId();
                scopedChatType = "group";
                scopedGroupId = target.getId();
            } else {
                conversationId = buildDirectConversationId(currentUserId, target.getId());
                scopedChatType = "direct";
            }

            messageRepository.getConversationLastTimestamp(
                    conversationId,
                    scopedChatType,
                    scopedGroupId,
                    new MessageRepository.TimestampCallback() {
                        @Override
                        public void onSuccess(long timestampMs) {
                            if (!isLatestLoad(requestVersion)) {
                                return;
                            }
                            if (timestampMs > target.getTimestamp()) {
                                target.setTimestamp(timestampMs);
                            }
                            if (remainingTimestamps.decrementAndGet() == 0) {
                                finalizeList(allTargets, requestVersion);
                            }
                        }

                        @Override
                        public void onError(Exception e) {
                            if (!isLatestLoad(requestVersion)) {
                                return;
                            }
                            if (remainingTimestamps.decrementAndGet() == 0) {
                                finalizeList(allTargets, requestVersion);
                            }
                        }
                    }
            );
        }
    }

    private void finalizeList(List<ChatTarget> allTargets, int requestVersion) {
        if (!isLatestLoad(requestVersion)) {
            return;
        }
        Collections.sort(allTargets, (a, b) -> Long.compare(b.getTimestamp(), a.getTimestamp()));
        updateUI(allTargets, requestVersion);
    }

    private void publishPartialTargets(List<ChatTarget> allTargets, int requestVersion) {
        List<ChatTarget> snapshot = new ArrayList<>(allTargets);
        Collections.sort(snapshot, (a, b) -> Long.compare(b.getTimestamp(), a.getTimestamp()));
        updateUI(snapshot, requestVersion);
    }

    private boolean isLatestLoad(int requestVersion) {
        return requestVersion == chatLoadVersion;
    }

    private void updateUI(List<ChatTarget> targets, int requestVersion) {
        if (!isLatestLoad(requestVersion)) {
            return;
        }
        runOnUiThread(() -> {
            if (!isLatestLoad(requestVersion) || binding == null) {
                return;
            }
            chatAdapter.setTargets(targets);
            if (targets.isEmpty()) {
                binding.textNoChats.setVisibility(View.VISIBLE);
                binding.recyclerChats.setVisibility(View.GONE);
            } else {
                binding.textNoChats.setVisibility(View.GONE);
                binding.recyclerChats.setVisibility(View.VISIBLE);
            }
        });
    }

    @Override
    public void onChatTargetClick(ChatTarget target) {
        if (target == null) {
            return;
        }
        String currentUserId = FirebaseUtil.getCurrentUserId();
        if (currentUserId == null) {
            return;
        }

        if (pendingSharedPhotoId != null && !pendingSharedPhotoId.trim().isEmpty()) {
            sharePhotoToTarget(target, currentUserId);
            return;
        }

        openChatTarget(target, currentUserId);
    }

    private void sharePhotoToTarget(ChatTarget target, String currentUserId) {
        String photoId = pendingSharedPhotoId == null ? "" : pendingSharedPhotoId.trim();
        if (photoId.isEmpty()) {
            Toast.makeText(this, R.string.error_share_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }

        String chatType = target.getType();
        String conversationId;
        String peerUserId = null;
        String groupId = null;
        if ("group".equals(chatType)) {
            groupId = target.getId();
            conversationId = "group_" + target.getId();
        } else {
            peerUserId = target.getId();
            conversationId = buildDirectConversationId(currentUserId, target.getId());
        }

        messageRepository.sendPhotoShare(
                conversationId,
                currentUserId,
                resolveSenderName(),
                photoId,
                chatType,
                peerUserId,
                groupId,
                new MessageRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        pendingSharedPhotoId = null;
                        Toast.makeText(MessagesActivity.this, R.string.post_shared_success, Toast.LENGTH_SHORT).show();
                        openChatTarget(target, currentUserId);
                    }

                    @Override
                    public void onError(Exception e) {
                        String message = e != null && e.getMessage() != null && !e.getMessage().trim().isEmpty()
                                ? e.getMessage()
                                : getString(R.string.error_share_post);
                        Toast.makeText(MessagesActivity.this, message, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private void openChatTarget(ChatTarget target, String currentUserId) {
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(Constants.EXTRA_CHAT_TITLE, target.getTitle());
        intent.putExtra(Constants.EXTRA_CHAT_TYPE, target.getType());

        if ("group".equals(target.getType())) {
            intent.putExtra(Constants.EXTRA_GROUP_ID, target.getId());
            intent.putExtra(Constants.EXTRA_CONVERSATION_ID, "group_" + target.getId());
        } else {
            intent.putExtra(Constants.EXTRA_CHAT_PEER_ID, target.getId());
            intent.putExtra(Constants.EXTRA_CONVERSATION_ID, buildDirectConversationId(currentUserId, target.getId()));
        }

        startActivity(intent);
    }

    private String resolveSenderName() {
        FirebaseUser currentUser = FirebaseUtil.getCurrentUser();
        if (currentUser == null) {
            return "User";
        }

        String senderName = currentUser.getDisplayName();
        if (senderName == null || senderName.trim().isEmpty()) {
            senderName = currentUser.getEmail();
        }
        if (senderName == null || senderName.trim().isEmpty()) {
            senderName = "User";
        }
        return senderName;
    }

    private String buildDirectConversationId(String firstUserId, String secondUserId) {
        if (firstUserId.compareTo(secondUserId) <= 0) {
            return "direct_" + firstUserId + "_" + secondUserId;
        }
        return "direct_" + secondUserId + "_" + firstUserId;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
