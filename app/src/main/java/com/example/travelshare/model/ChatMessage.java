package com.example.travelshare.model;

import com.google.firebase.Timestamp;

import java.util.List;

public class ChatMessage {
    private String messageId;
    private String conversationId;
    private String senderId;
    private String senderName;
    private String text;
    private String messageType;
    private String chatType;
    private String peerUserId;
    private List<String> participantIds;
    private String groupId;
    private String invitationGroupId;
    private String invitationGroupName;
    private String sharedPhotoId;
    private Timestamp createdAt;

    public ChatMessage() {
        // Firestore
    }

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public String getSenderId() {
        return senderId;
    }

    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }

    public String getSenderName() {
        return senderName;
    }

    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getChatType() {
        return chatType;
    }

    public String getMessageType() {
        return messageType;
    }

    public void setMessageType(String messageType) {
        this.messageType = messageType;
    }

    public void setChatType(String chatType) {
        this.chatType = chatType;
    }

    public String getPeerUserId() {
        return peerUserId;
    }

    public void setPeerUserId(String peerUserId) {
        this.peerUserId = peerUserId;
    }

    public List<String> getParticipantIds() {
        return participantIds;
    }

    public void setParticipantIds(List<String> participantIds) {
        this.participantIds = participantIds;
    }

    public String getGroupId() {
        return groupId;
    }

    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }

    public String getInvitationGroupId() {
        return invitationGroupId;
    }

    public void setInvitationGroupId(String invitationGroupId) {
        this.invitationGroupId = invitationGroupId;
    }

    public String getInvitationGroupName() {
        return invitationGroupName;
    }

    public void setInvitationGroupName(String invitationGroupName) {
        this.invitationGroupName = invitationGroupName;
    }

    public String getSharedPhotoId() {
        return sharedPhotoId;
    }

    public void setSharedPhotoId(String sharedPhotoId) {
        this.sharedPhotoId = sharedPhotoId;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }
}
