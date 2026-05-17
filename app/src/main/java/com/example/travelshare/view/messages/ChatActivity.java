package com.example.travelshare.view.messages;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.travelshare.R;
import com.example.travelshare.adapter.ChatMessageAdapter;
import com.example.travelshare.adapter.ChatTargetAdapter;
import com.example.travelshare.databinding.ActivityChatBinding;
import com.example.travelshare.model.ChatMessage;
import com.example.travelshare.model.ChatTarget;
import com.example.travelshare.model.Group;
import com.example.travelshare.model.User;
import com.example.travelshare.repository.GroupRepository;
import com.example.travelshare.repository.MessageRepository;
import com.example.travelshare.repository.UserRepository;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.view.feed.PhotoDetailActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ChatActivity extends AppCompatActivity implements ChatMessageAdapter.OnMessageActionListener {
    private ActivityChatBinding binding;
    private ChatMessageAdapter adapter;
    private final MessageRepository messageRepository = new MessageRepository();
    private final GroupRepository groupRepository = new GroupRepository();
    private final UserRepository userRepository = new UserRepository();

    private String conversationId;
    private String chatType;
    private String peerUserId;
    private String groupId;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        conversationId = getIntent().getStringExtra(Constants.EXTRA_CONVERSATION_ID);
        chatType = getIntent().getStringExtra(Constants.EXTRA_CHAT_TYPE);
        peerUserId = getIntent().getStringExtra(Constants.EXTRA_CHAT_PEER_ID);
        groupId = getIntent().getStringExtra(Constants.EXTRA_GROUP_ID);
        String title = getIntent().getStringExtra(Constants.EXTRA_CHAT_TITLE);

        if (conversationId == null || conversationId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_load_messages, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        normalizeChatContext();
        setupToolbar(title);
        setupRecycler();
        setupActions();
        loadMessages();
    }

    private void normalizeChatContext() {
        if (chatType == null || chatType.trim().isEmpty()) {
            chatType = conversationId.startsWith("group_") ? "group" : "direct";
        }

        if ("group".equalsIgnoreCase(chatType)
                && (groupId == null || groupId.trim().isEmpty())
                && conversationId.startsWith("group_")
                && conversationId.length() > 6) {
            groupId = conversationId.substring("group_".length());
        }
    }

    private void setupToolbar(String title) {
        setSupportActionBar(binding.toolbarChat);
        if (title != null && !title.trim().isEmpty()) {
            binding.toolbarChat.setTitle(title);
        }
        binding.toolbarChat.setNavigationOnClickListener(v -> finish());
    }

    private void setupRecycler() {
        String currentUserId = FirebaseUtil.getCurrentUserId();
        adapter = new ChatMessageAdapter(currentUserId, this);
        binding.recyclerMessages.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerMessages.setAdapter(adapter);
    }

    private void setupActions() {
        binding.buttonSendMessage.setOnClickListener(v -> sendMessage());
        binding.editMessage.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage();
                return true;
            }
            return false;
        });
    }

    private void loadMessages() {
        messageRepository.getMessages(conversationId, chatType, groupId, new MessageRepository.MessagesCallback() {
            @Override
            public void onSuccess(List<ChatMessage> messages) {
                adapter.setMessages(messages);
                if (messages != null && !messages.isEmpty()) {
                    binding.recyclerMessages.scrollToPosition(messages.size() - 1);
                }
            }

            @Override
            public void onError(Exception e) {
                String msg = (e != null && e.getMessage() != null && !e.getMessage().isEmpty())
                        ? e.getMessage()
                        : getString(R.string.error_load_messages);
                Toast.makeText(ChatActivity.this, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sendMessage() {
        FirebaseUser currentUser = FirebaseUtil.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, R.string.sign_in_to_use_messaging, Toast.LENGTH_SHORT).show();
            return;
        }

        String text = binding.editMessage.getText() == null ? "" : binding.editMessage.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }

        String senderName = resolveSenderName(currentUser);

        messageRepository.sendMessage(
                conversationId,
                currentUser.getUid(),
                senderName,
                text,
                chatType == null ? "direct" : chatType,
                peerUserId,
                groupId,
                new MessageRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        binding.editMessage.setText("");
                        loadMessages();
                    }

                    @Override
                    public void onError(Exception e) {
                        String msg = (e != null && e.getMessage() != null && !e.getMessage().isEmpty())
                                ? e.getMessage()
                                : getString(R.string.error_send_message);
                        Toast.makeText(ChatActivity.this, msg, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private String resolveSenderName(FirebaseUser currentUser) {
        String senderName = currentUser.getDisplayName();
        if (senderName == null || senderName.trim().isEmpty()) {
            senderName = currentUser.getEmail();
        }
        if (senderName == null || senderName.trim().isEmpty()) {
            senderName = "User";
        }
        return senderName;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if ("group".equalsIgnoreCase(chatType)) {
            getMenuInflater().inflate(R.menu.menu_chat, menu);
            return true;
        }
        return super.onCreateOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == R.id.action_invite_member) {
            openInviteMemberDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void openInviteMemberDialog() {
        if (!"group".equalsIgnoreCase(chatType) || groupId == null || groupId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_group_not_available, Toast.LENGTH_SHORT).show();
            return;
        }

        String currentUserId = FirebaseUtil.getCurrentUserId();
        if (currentUserId == null) {
            Toast.makeText(this, R.string.sign_in_to_use_messaging, Toast.LENGTH_SHORT).show();
            return;
        }

        groupRepository.getGroupById(groupId, new GroupRepository.GroupCallback() {
            @Override
            public void onSuccess(Group group) {
                loadInviteCandidates(group, currentUserId);
            }

            @Override
            public void onError(Exception e) {
                Group fallbackGroup = buildFallbackGroupForInvite(currentUserId);
                loadInviteCandidates(fallbackGroup, currentUserId);
            }
        });
    }

    private Group buildFallbackGroupForInvite(String currentUserId) {
        Group fallbackGroup = new Group();
        fallbackGroup.setGroupId(groupId);
        String title = binding != null && binding.toolbarChat != null && binding.toolbarChat.getTitle() != null
                ? binding.toolbarChat.getTitle().toString().trim()
                : "";
        if (title.isEmpty()) {
            title = getString(R.string.group_default_name);
        }
        fallbackGroup.setName(title);
        List<String> memberIds = new ArrayList<>();
        if (currentUserId != null && !currentUserId.trim().isEmpty()) {
            memberIds.add(currentUserId);
        }
        fallbackGroup.setMemberIds(memberIds);
        return fallbackGroup;
    }

    private void loadInviteCandidates(Group group, String currentUserId) {
        userRepository.getAllUsers(200, new UserRepository.UserListCallback() {
            @Override
            public void onSuccess(List<User> users) {
                Set<String> excludedIds = new HashSet<>();
                excludedIds.add(currentUserId);
                if (group.getMemberIds() != null) {
                    excludedIds.addAll(group.getMemberIds());
                }

                List<User> candidates = new ArrayList<>();
                if (users != null) {
                    for (User user : users) {
                        if (user == null || user.getUserId() == null || user.getUserId().trim().isEmpty()) {
                            continue;
                        }
                        if (excludedIds.contains(user.getUserId())) {
                            continue;
                        }
                        candidates.add(user);
                    }
                }

                if (candidates.isEmpty()) {
                    Toast.makeText(ChatActivity.this, R.string.no_invite_candidates, Toast.LENGTH_SHORT).show();
                    return;
                }
                showInviteCandidatesDialog(group, candidates, currentUserId);
            }

            @Override
            public void onError(Exception e) {
                String msg = e != null && e.getMessage() != null && !e.getMessage().trim().isEmpty()
                        ? e.getMessage()
                        : getString(R.string.error_load_users);
                Toast.makeText(ChatActivity.this, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showInviteCandidatesDialog(Group group, List<User> candidates, String currentUserId) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_invite_member, null, false);
        EditText editSearch = dialogView.findViewById(R.id.editSearchUser);
        RecyclerView recyclerUsers = dialogView.findViewById(R.id.recyclerInviteUsers);
        TextView textNoUsers = dialogView.findViewById(R.id.textNoInviteCandidates);

        List<User> filteredUsers = new ArrayList<>(candidates);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.invite_member_title)
                .setView(dialogView)
                .setNegativeButton(R.string.cancel, null)
                .create();

        ChatTargetAdapter inviteAdapter = new ChatTargetAdapter(target -> {
            User selected = findUserById(filteredUsers, target.getId());
            if (selected == null) {
                return;
            }
            dialog.dismiss();
            sendGroupInvitationToUser(group, selected, currentUserId);
        });

        recyclerUsers.setLayoutManager(new LinearLayoutManager(this));
        recyclerUsers.setAdapter(inviteAdapter);
        updateInviteCandidatesList(inviteAdapter, textNoUsers, filteredUsers);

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
                updateInviteCandidatesList(inviteAdapter, textNoUsers, filteredUsers);
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        dialog.show();
    }

    private void updateInviteCandidatesList(ChatTargetAdapter adapter, TextView textNoUsers, List<User> users) {
        List<ChatTarget> targets = new ArrayList<>();
        for (User user : users) {
            String title = user.getDisplayName() != null && !user.getDisplayName().trim().isEmpty()
                    ? user.getDisplayName()
                    : (user.getEmail() != null && !user.getEmail().trim().isEmpty() ? user.getEmail() : user.getUserId());
            String subtitle = user.getEmail() == null ? "" : user.getEmail();
            targets.add(new ChatTarget(user.getUserId(), title, subtitle, "direct"));
        }
        adapter.setTargets(targets);
        textNoUsers.setVisibility(targets.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private boolean matchesSearch(User user, String query) {
        if (query == null || query.isEmpty()) {
            return true;
        }
        String displayName = user.getDisplayName() == null ? "" : user.getDisplayName().toLowerCase(Locale.ROOT);
        String email = user.getEmail() == null ? "" : user.getEmail().toLowerCase(Locale.ROOT);
        return displayName.contains(query) || email.contains(query);
    }

    private User findUserById(List<User> users, String userId) {
        if (userId == null || users == null) {
            return null;
        }
        for (User user : users) {
            if (user != null && userId.equals(user.getUserId())) {
                return user;
            }
        }
        return null;
    }

    private void sendGroupInvitationToUser(Group group, User targetUser, String currentUserId) {
        FirebaseUser currentUser = FirebaseUtil.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, R.string.sign_in_to_use_messaging, Toast.LENGTH_SHORT).show();
            return;
        }

        String groupName = group.getName() == null || group.getName().trim().isEmpty()
                ? getString(R.string.group_default_name)
                : group.getName();
        String senderName = resolveSenderName(currentUser);
        String targetUserId = targetUser.getUserId();

        messageRepository.sendGroupInvitation(
                currentUserId,
                senderName,
                targetUserId,
                group.getGroupId(),
                groupName,
                new MessageRepository.ActionCallback() {
                    @Override
                    public void onSuccess() {
                        String targetName = targetUser.getDisplayName() != null && !targetUser.getDisplayName().trim().isEmpty()
                                ? targetUser.getDisplayName()
                                : (targetUser.getEmail() == null ? targetUserId : targetUser.getEmail());
                        Toast.makeText(
                                ChatActivity.this,
                                getString(R.string.invitation_sent_to, targetName),
                                Toast.LENGTH_SHORT
                        ).show();
                    }

                    @Override
                    public void onError(Exception e) {
                        String msg = e != null && e.getMessage() != null && !e.getMessage().trim().isEmpty()
                                ? e.getMessage()
                                : getString(R.string.error_send_invitation);
                        Toast.makeText(ChatActivity.this, msg, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    @Override
    public void onJoinGroupInvitation(ChatMessage message) {
        String currentUserId = FirebaseUtil.getCurrentUserId();
        if (currentUserId == null) {
            Toast.makeText(this, R.string.sign_in_to_use_messaging, Toast.LENGTH_SHORT).show();
            return;
        }
        if (message == null || message.getInvitationGroupId() == null || message.getInvitationGroupId().trim().isEmpty()) {
            Toast.makeText(this, R.string.error_invalid_group_invitation, Toast.LENGTH_SHORT).show();
            return;
        }

        groupRepository.joinGroup(message.getInvitationGroupId(), currentUserId, new GroupRepository.ActionCallback() {
            @Override
            public void onSuccess(Group group) {
                String joinedGroupName;
                if (group != null && group.getName() != null && !group.getName().trim().isEmpty()) {
                    joinedGroupName = group.getName();
                } else if (message.getInvitationGroupName() != null && !message.getInvitationGroupName().trim().isEmpty()) {
                    joinedGroupName = message.getInvitationGroupName();
                } else {
                    joinedGroupName = getString(R.string.group_default_name);
                }
                Toast.makeText(ChatActivity.this, getString(R.string.group_joined_success, joinedGroupName), Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                String msg = e != null && e.getMessage() != null && !e.getMessage().trim().isEmpty()
                        ? e.getMessage()
                        : getString(R.string.error_join_group);
                Toast.makeText(ChatActivity.this, msg, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onOpenSharedPost(ChatMessage message) {
        if (message == null || message.getSharedPhotoId() == null || message.getSharedPhotoId().trim().isEmpty()) {
            Toast.makeText(this, R.string.error_share_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }

        Intent intent = new Intent(this, PhotoDetailActivity.class);
        intent.putExtra(Constants.EXTRA_PHOTO_ID, message.getSharedPhotoId().trim());
        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
