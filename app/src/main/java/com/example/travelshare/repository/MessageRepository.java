package com.example.travelshare.repository;

import com.example.travelshare.model.ChatMessage;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class MessageRepository {
    public static final String MESSAGE_TYPE_TEXT = "text";
    public static final String MESSAGE_TYPE_GROUP_INVITATION = "group_invitation";
    public static final String MESSAGE_TYPE_PHOTO_SHARE = "photo_share";

    private final FirebaseFirestore firestore;

    public MessageRepository() {
        this.firestore = FirebaseUtil.getFirestore();
    }

    public interface MessagesCallback {
        void onSuccess(List<ChatMessage> messages);
        void onError(Exception e);
    }

    public interface ActionCallback {
        void onSuccess();
        void onError(Exception e);
    }

    public interface TimestampCallback {
        void onSuccess(long timestampMs);
        void onError(Exception e);
    }

    public interface DirectConversationListCallback {
        void onSuccess(List<DirectConversationSummary> conversations);
        void onError(Exception e);
    }

    public static class DirectConversationSummary {
        private final String peerUserId;
        private final String conversationId;
        private final long lastMessageTimestamp;

        public DirectConversationSummary(String peerUserId, String conversationId, long lastMessageTimestamp) {
            this.peerUserId = peerUserId;
            this.conversationId = conversationId;
            this.lastMessageTimestamp = lastMessageTimestamp;
        }

        public String getPeerUserId() {
            return peerUserId;
        }

        public String getConversationId() {
            return conversationId;
        }

        public long getLastMessageTimestamp() {
            return lastMessageTimestamp;
        }
    }

    public void getMessages(String conversationId, MessagesCallback callback) {
        getMessages(conversationId, null, null, callback);
    }

    public void getMessages(String conversationId, String chatType, String groupId, MessagesCallback callback) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Conversation ID is required"));
            return;
        }

        Query orderedQuery = applyChatScopeFilters(firestore.collection(Constants.COLLECTION_MESSAGES)
                .whereEqualTo("conversationId", conversationId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(300), chatType, groupId);

        Query fallbackQuery = applyChatScopeFilters(firestore.collection(Constants.COLLECTION_MESSAGES)
                .whereEqualTo("conversationId", conversationId)
                .limit(300), chatType, groupId);

        orderedQuery.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<ChatMessage> messages = parseMessages(queryDocumentSnapshots.getDocuments());
                    callback.onSuccess(messages);
                })
                .addOnFailureListener(e -> fallbackQuery.get()
                        .addOnSuccessListener(queryDocumentSnapshots -> {
                            List<ChatMessage> messages = parseMessages(queryDocumentSnapshots.getDocuments());
                            sortMessagesByCreatedAtAsc(messages);
                            callback.onSuccess(messages);
                        })
                        .addOnFailureListener(callback::onError));
    }

    public void sendMessage(String conversationId, String senderId, String senderName, String text,
                            String chatType, String peerUserId, String groupId, ActionCallback callback) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Conversation ID is required"));
            return;
        }
        if (senderId == null || senderId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Sender ID is required"));
            return;
        }
        if (text == null || text.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Message cannot be empty"));
            return;
        }

        Map<String, Object> messageData = new HashMap<>();
        messageData.put("text", text.trim());
        sendMessageDocument(conversationId, senderId, senderName, chatType, peerUserId, groupId,
                MESSAGE_TYPE_TEXT, messageData, callback);
    }

    public void sendGroupInvitation(String senderId, String senderName, String targetUserId,
                                    String groupId, String groupName, ActionCallback callback) {
        if (senderId == null || senderId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Sender ID is required"));
            return;
        }
        if (targetUserId == null || targetUserId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Target user ID is required"));
            return;
        }
        if (groupId == null || groupId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Group ID is required"));
            return;
        }
        if (senderId.equals(targetUserId)) {
            callback.onError(new IllegalArgumentException("Cannot invite yourself"));
            return;
        }

        String inviterName = senderName == null || senderName.trim().isEmpty() ? "Someone" : senderName.trim();
        String resolvedGroupName = groupName == null || groupName.trim().isEmpty() ? "group" : groupName.trim();
        String conversationId = buildDirectConversationId(senderId, targetUserId);

        String messageId = firestore.collection(Constants.COLLECTION_MESSAGES).document().getId();
        Timestamp createdAt = Timestamp.now();
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("messageId", messageId);
        messageData.put("conversationId", conversationId);
        messageData.put("senderId", senderId);
        messageData.put("senderName", inviterName);
        messageData.put("chatType", "direct");
        messageData.put("messageType", MESSAGE_TYPE_GROUP_INVITATION);
        messageData.put("peerUserId", targetUserId);
        List<String> participantIds = new ArrayList<>();
        participantIds.add(senderId);
        participantIds.add(targetUserId);
        messageData.put("participantIds", participantIds);
        messageData.put("invitationGroupId", groupId);
        messageData.put("invitationGroupName", resolvedGroupName);
        messageData.put("text", inviterName + " invited you to join " + resolvedGroupName);
        messageData.put("createdAt", createdAt);

        firestore.collection(Constants.COLLECTION_MESSAGES)
                .document(messageId)
                .set(messageData)
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(callback::onError);
    }

    public void sendPhotoShare(String conversationId, String senderId, String senderName, String photoId,
                               String chatType, String peerUserId, String groupId, ActionCallback callback) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Conversation ID is required"));
            return;
        }
        if (senderId == null || senderId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Sender ID is required"));
            return;
        }
        if (photoId == null || photoId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Photo ID is required"));
            return;
        }

        Map<String, Object> messageData = new HashMap<>();
        messageData.put("text", "Shared a post");
        messageData.put("sharedPhotoId", photoId.trim());
        sendMessageDocument(conversationId, senderId, senderName, chatType, peerUserId, groupId,
                MESSAGE_TYPE_PHOTO_SHARE, messageData, callback);
    }

    public void getDirectConversations(String currentUserId, DirectConversationListCallback callback) {
        if (currentUserId == null || currentUserId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Current user ID is required"));
            return;
        }

        List<ChatMessage> collectedMessages = Collections.synchronizedList(new ArrayList<>());
        AtomicInteger remainingQueries = new AtomicInteger(3);
        AtomicReference<Exception> lastError = new AtomicReference<>(null);

        Query byParticipantsQuery = firestore.collection(Constants.COLLECTION_MESSAGES)
                .whereEqualTo("chatType", "direct")
                .whereArrayContains("participantIds", currentUserId)
                .limit(500);
        Query bySenderQuery = firestore.collection(Constants.COLLECTION_MESSAGES)
                .whereEqualTo("chatType", "direct")
                .whereEqualTo("senderId", currentUserId)
                .limit(500);
        Query byPeerQuery = firestore.collection(Constants.COLLECTION_MESSAGES)
                .whereEqualTo("chatType", "direct")
                .whereEqualTo("peerUserId", currentUserId)
                .limit(500);

        runDirectConversationQuery(byParticipantsQuery, collectedMessages, remainingQueries, lastError, currentUserId, callback);
        runDirectConversationQuery(bySenderQuery, collectedMessages, remainingQueries, lastError, currentUserId, callback);
        runDirectConversationQuery(byPeerQuery, collectedMessages, remainingQueries, lastError, currentUserId, callback);
    }

    public void getConversationLastTimestamp(String conversationId, TimestampCallback callback) {
        getConversationLastTimestamp(conversationId, null, null, callback);
    }

    public void getConversationLastTimestamp(String conversationId, String chatType, String groupId, TimestampCallback callback) {
        if (conversationId == null || conversationId.trim().isEmpty()) {
            callback.onSuccess(0L);
            return;
        }

        Query orderedQuery = applyChatScopeFilters(firestore.collection(Constants.COLLECTION_MESSAGES)
                .whereEqualTo("conversationId", conversationId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(1), chatType, groupId);

        Query fallbackQuery = applyChatScopeFilters(firestore.collection(Constants.COLLECTION_MESSAGES)
                .whereEqualTo("conversationId", conversationId)
                .limit(200), chatType, groupId);

        orderedQuery.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots.isEmpty()) {
                        callback.onSuccess(0L);
                        return;
                    }
                    ChatMessage message = queryDocumentSnapshots.getDocuments().get(0).toObject(ChatMessage.class);
                    long timestamp = message != null && message.getCreatedAt() != null
                            ? message.getCreatedAt().toDate().getTime()
                            : 0L;
                    callback.onSuccess(timestamp);
                })
                .addOnFailureListener(e -> fallbackQuery.get()
                        .addOnSuccessListener(queryDocumentSnapshots -> {
                            List<ChatMessage> messages = parseMessages(queryDocumentSnapshots.getDocuments());
                            long latest = 0L;
                            for (ChatMessage message : messages) {
                                if (message.getCreatedAt() != null) {
                                    latest = Math.max(latest, message.getCreatedAt().toDate().getTime());
                                }
                            }
                            callback.onSuccess(latest);
                        })
                        .addOnFailureListener(callback::onError));
    }

    private Query applyChatScopeFilters(Query baseQuery, String chatType, String groupId) {
        String normalizedChatType = normalizeChatType(chatType);
        Query query = baseQuery;

        if ("group".equals(normalizedChatType)) {
            query = query.whereEqualTo("chatType", "group");
            if (groupId != null && !groupId.trim().isEmpty()) {
                query = query.whereEqualTo("groupId", groupId);
            }
            return query;
        }

        if ("direct".equals(normalizedChatType)) {
            return query.whereEqualTo("chatType", "direct");
        }

        return query;
    }

    private String normalizeChatType(String chatType) {
        if (chatType == null) {
            return "";
        }
        return chatType.trim().toLowerCase();
    }

    private String buildDirectConversationId(String firstUserId, String secondUserId) {
        if (firstUserId.compareTo(secondUserId) <= 0) {
            return "direct_" + firstUserId + "_" + secondUserId;
        }
        return "direct_" + secondUserId + "_" + firstUserId;
    }

    private void sendMessageDocument(String conversationId, String senderId, String senderName,
                                     String chatType, String peerUserId, String groupId,
                                     String messageType, Map<String, Object> customFields,
                                     ActionCallback callback) {
        String messageId = firestore.collection(Constants.COLLECTION_MESSAGES).document().getId();
        Timestamp createdAt = Timestamp.now();
        Map<String, Object> messageData = new HashMap<>();
        messageData.put("messageId", messageId);
        messageData.put("conversationId", conversationId);
        messageData.put("senderId", senderId);
        messageData.put("senderName", senderName);
        messageData.put("chatType", chatType);
        messageData.put("messageType", messageType);
        messageData.put("createdAt", createdAt);

        List<String> participantIds = new ArrayList<>();
        participantIds.add(senderId);
        if (peerUserId != null && !peerUserId.trim().isEmpty()) {
            participantIds.add(peerUserId);
        }
        messageData.put("participantIds", participantIds);

        if (peerUserId != null && !peerUserId.trim().isEmpty()) {
            messageData.put("peerUserId", peerUserId);
        }
        if (groupId != null && !groupId.trim().isEmpty()) {
            messageData.put("groupId", groupId);
        }
        if (customFields != null && !customFields.isEmpty()) {
            messageData.putAll(customFields);
        }

        firestore.collection(Constants.COLLECTION_MESSAGES)
                .document(messageId)
                .set(messageData)
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(callback::onError);
    }

    private void runDirectConversationQuery(Query query,
                                            List<ChatMessage> collectedMessages,
                                            AtomicInteger remainingQueries,
                                            AtomicReference<Exception> lastError,
                                            String currentUserId,
                                            DirectConversationListCallback callback) {
        query.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    collectedMessages.addAll(parseMessages(queryDocumentSnapshots.getDocuments()));
                    finalizeDirectConversationQueriesIfReady(collectedMessages, remainingQueries, lastError, currentUserId, callback);
                })
                .addOnFailureListener(e -> {
                    lastError.set(e);
                    finalizeDirectConversationQueriesIfReady(collectedMessages, remainingQueries, lastError, currentUserId, callback);
                });
    }

    private void finalizeDirectConversationQueriesIfReady(List<ChatMessage> collectedMessages,
                                                          AtomicInteger remainingQueries,
                                                          AtomicReference<Exception> lastError,
                                                          String currentUserId,
                                                          DirectConversationListCallback callback) {
        if (remainingQueries.decrementAndGet() != 0) {
            return;
        }

        if (collectedMessages.isEmpty() && lastError.get() != null) {
            callback.onError(lastError.get());
            return;
        }

        callback.onSuccess(buildDirectConversationSummaries(collectedMessages, currentUserId));
    }

    private List<DirectConversationSummary> buildDirectConversationSummaries(List<ChatMessage> messages, String currentUserId) {
        Map<String, DirectConversationSummary> latestByPeer = new HashMap<>();
        for (ChatMessage message : messages) {
            String peerUserId = resolvePeerUserId(message, currentUserId);
            if (peerUserId == null || peerUserId.trim().isEmpty()) {
                continue;
            }

            long timestamp = 0L;
            if (message.getCreatedAt() != null) {
                timestamp = message.getCreatedAt().toDate().getTime();
            }

            String conversationId = message.getConversationId();
            if (conversationId == null || conversationId.trim().isEmpty()) {
                conversationId = buildDirectConversationId(currentUserId, peerUserId);
            }

            DirectConversationSummary existing = latestByPeer.get(peerUserId);
            if (existing == null || timestamp > existing.getLastMessageTimestamp()) {
                latestByPeer.put(peerUserId, new DirectConversationSummary(peerUserId, conversationId, timestamp));
            }
        }

        List<DirectConversationSummary> summaries = new ArrayList<>(latestByPeer.values());
        Collections.sort(summaries, (first, second) ->
                Long.compare(second.getLastMessageTimestamp(), first.getLastMessageTimestamp()));
        return summaries;
    }

    private String resolvePeerUserId(ChatMessage message, String currentUserId) {
        if (message == null || currentUserId == null || currentUserId.trim().isEmpty()) {
            return null;
        }

        if (message.getParticipantIds() != null) {
            for (String participantId : message.getParticipantIds()) {
                if (participantId != null && !participantId.trim().isEmpty() && !participantId.equals(currentUserId)) {
                    return participantId;
                }
            }
        }

        String senderId = message.getSenderId();
        String peerUserId = message.getPeerUserId();
        if (currentUserId.equals(senderId) && peerUserId != null && !peerUserId.trim().isEmpty()) {
            return peerUserId;
        }
        if (currentUserId.equals(peerUserId) && senderId != null && !senderId.trim().isEmpty()) {
            return senderId;
        }

        String conversationId = message.getConversationId();
        if (conversationId != null && conversationId.startsWith("direct_")) {
            String payload = conversationId.substring("direct_".length());
            int separatorIndex = payload.indexOf('_');
            if (separatorIndex > 0 && separatorIndex < payload.length() - 1) {
                String firstId = payload.substring(0, separatorIndex);
                String secondId = payload.substring(separatorIndex + 1);
                if (currentUserId.equals(firstId)) {
                    return secondId;
                }
                if (currentUserId.equals(secondId)) {
                    return firstId;
                }
            }
        }

        if (senderId != null && !senderId.trim().isEmpty() && !currentUserId.equals(senderId)) {
            return senderId;
        }
        if (peerUserId != null && !peerUserId.trim().isEmpty() && !currentUserId.equals(peerUserId)) {
            return peerUserId;
        }
        return null;
    }

    private List<ChatMessage> parseMessages(List<DocumentSnapshot> documents) {
        List<ChatMessage> messages = new ArrayList<>();
        for (DocumentSnapshot document : documents) {
            ChatMessage message = document.toObject(ChatMessage.class);
            if (message != null) {
                messages.add(message);
            }
        }
        return messages;
    }

    private void sortMessagesByCreatedAtAsc(List<ChatMessage> messages) {
        Collections.sort(messages, (m1, m2) -> {
            if (m1.getCreatedAt() == null && m2.getCreatedAt() == null) return 0;
            if (m1.getCreatedAt() == null) return -1;
            if (m2.getCreatedAt() == null) return 1;
            return m1.getCreatedAt().compareTo(m2.getCreatedAt());
        });
    }
}
