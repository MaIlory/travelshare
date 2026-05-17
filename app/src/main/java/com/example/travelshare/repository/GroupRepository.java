package com.example.travelshare.repository;

import com.example.travelshare.model.Group;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

public class GroupRepository {

    private final FirebaseFirestore firestore;

    public GroupRepository() {
        this.firestore = FirebaseUtil.getFirestore();
    }

    public interface GroupListCallback {
        void onSuccess(List<Group> groups);
        void onError(Exception e);
    }

    public interface ActionCallback {
        void onSuccess(Group group);
        void onError(Exception e);
    }

    public interface GroupCallback {
        void onSuccess(Group group);
        void onError(Exception e);
    }

    public void getUserGroups(String userId, GroupListCallback callback) {
        if (userId == null || userId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Invalid user ID"));
            return;
        }

        Query membershipQuery = firestore.collection(Constants.COLLECTION_GROUPS)
                .whereArrayContains("memberIds", userId)
                .limit(100);

        Query creatorQuery = firestore.collection(Constants.COLLECTION_GROUPS)
                .whereEqualTo("createdBy", userId)
                .limit(100);

        List<Group> mergedGroups = Collections.synchronizedList(new ArrayList<>());
        Set<String> seenGroupIds = Collections.synchronizedSet(new HashSet<>());
        AtomicInteger pending = new AtomicInteger(2);
        AtomicReference<Exception> lastError = new AtomicReference<>(null);

        membershipQuery.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    mergeGroups(parseGroups(queryDocumentSnapshots.getDocuments()), mergedGroups, seenGroupIds);
                    completeUserGroupsLoad(userId, callback, mergedGroups, seenGroupIds, pending, lastError);
                })
                .addOnFailureListener(e -> {
                    lastError.set(e);
                    completeUserGroupsLoad(userId, callback, mergedGroups, seenGroupIds, pending, lastError);
                });

        creatorQuery.get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    mergeGroups(parseGroups(queryDocumentSnapshots.getDocuments()), mergedGroups, seenGroupIds);
                    completeUserGroupsLoad(userId, callback, mergedGroups, seenGroupIds, pending, lastError);
                })
                .addOnFailureListener(e -> {
                    lastError.set(e);
                    completeUserGroupsLoad(userId, callback, mergedGroups, seenGroupIds, pending, lastError);
                });
    }

    public void createGroup(String name, String description, String creatorUserId, ActionCallback callback) {
        if (creatorUserId == null || creatorUserId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Invalid creator"));
            return;
        }
        if (name == null || name.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Group name is required"));
            return;
        }

        String groupId = firestore.collection(Constants.COLLECTION_GROUPS).document().getId();
        List<String> memberIds = new ArrayList<>();
        memberIds.add(creatorUserId);

        Map<String, Object> groupData = new HashMap<>();
        groupData.put("groupId", groupId);
        groupData.put("name", name.trim());
        groupData.put("description", description == null ? "" : description.trim());
        groupData.put("createdBy", creatorUserId);
        groupData.put("createdAt", Timestamp.now());
        groupData.put("memberIds", memberIds);
        groupData.put("photosCount", 0);
        groupData.put("inviteCode", "");

        firestore.collection(Constants.COLLECTION_GROUPS)
                .document(groupId)
                .set(groupData)
                .addOnSuccessListener(unused -> {
                    Group created = new Group();
                    created.setGroupId(groupId);
                    created.setName(name.trim());
                    created.setDescription(description == null ? "" : description.trim());
                    created.setCreatedBy(creatorUserId);
                    created.setCreatedAt(Timestamp.now());
                    created.setMemberIds(memberIds);
                    created.setPhotosCount(0);
                    created.setInviteCode("");
                    callback.onSuccess(created);
                })
                .addOnFailureListener(callback::onError);
    }

    public void getGroupById(String groupId, GroupCallback callback) {
        if (groupId == null || groupId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Group ID is required"));
            return;
        }

        firestore.collection(Constants.COLLECTION_GROUPS)
                .document(groupId.trim())
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onError(new IllegalArgumentException("Group not found"));
                        return;
                    }
                    Group group = snapshot.toObject(Group.class);
                    if (group == null) {
                        callback.onError(new IllegalStateException("Invalid group data"));
                        return;
                    }
                    if (group.getGroupId() == null || group.getGroupId().trim().isEmpty()) {
                        group.setGroupId(snapshot.getId());
                    }
                    callback.onSuccess(group);
                })
                .addOnFailureListener(callback::onError);
    }

    public void joinGroup(String groupIdOrInviteCode, String userId, ActionCallback callback) {
        if (userId == null || userId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Invalid user ID"));
            return;
        }
        if (groupIdOrInviteCode == null || groupIdOrInviteCode.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Group ID or invite code is required"));
            return;
        }

        String groupId = groupIdOrInviteCode.trim();
        firestore.collection(Constants.COLLECTION_GROUPS)
                .document(groupId)
                .update("memberIds", FieldValue.arrayUnion(userId))
                .addOnSuccessListener(unused -> {
                    Group group = new Group();
                    group.setGroupId(groupId);
                    List<String> members = new ArrayList<>();
                    members.add(userId);
                    group.setMemberIds(members);
                    callback.onSuccess(group);
                })
                .addOnFailureListener(callback::onError);
    }

    private List<Group> parseGroups(List<DocumentSnapshot> documents) {
        List<Group> groups = new ArrayList<>();
        for (DocumentSnapshot document : documents) {
            Group group = document.toObject(Group.class);
            if (group != null) {
                if (group.getGroupId() == null || group.getGroupId().trim().isEmpty()) {
                    group.setGroupId(document.getId());
                }
                groups.add(group);
            }
        }
        return groups;
    }

    private void mergeGroups(List<Group> source, List<Group> target, Set<String> seenGroupIds) {
        if (source == null) {
            return;
        }
        for (Group group : source) {
            if (group == null || group.getGroupId() == null || group.getGroupId().trim().isEmpty()) {
                continue;
            }
            if (seenGroupIds.add(group.getGroupId())) {
                target.add(group);
            }
        }
    }

    private void completeUserGroupsLoad(String userId,
                                        GroupListCallback callback,
                                        List<Group> mergedGroups,
                                        Set<String> seenGroupIds,
                                        AtomicInteger pending,
                                        AtomicReference<Exception> lastError) {
        if (pending.decrementAndGet() != 0) {
            return;
        }

        Exception queryError = lastError.get();
        if (queryError != null) {
            loadGroupsFromMessagesFallback(userId, callback, mergedGroups, seenGroupIds);
            return;
        }

        deliverSortedGroups(callback, mergedGroups);
    }

    private void loadGroupsFromMessagesFallback(String userId,
                                                GroupListCallback callback,
                                                List<Group> mergedGroups,
                                                Set<String> seenGroupIds) {
        firestore.collection(Constants.COLLECTION_MESSAGES)
                .whereEqualTo("chatType", "group")
                .limit(300)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    Set<String> groupIds = new HashSet<>();
                    for (DocumentSnapshot document : queryDocumentSnapshots.getDocuments()) {
                        String groupId = document.getString("groupId");
                        if (groupId != null && !groupId.trim().isEmpty()) {
                            groupIds.add(groupId.trim());
                        }
                    }

                    if (groupIds.isEmpty()) {
                        deliverSortedGroups(callback, mergedGroups);
                        return;
                    }

                    AtomicInteger pendingGroups = new AtomicInteger(groupIds.size());
                    for (String groupId : groupIds) {
                        firestore.collection(Constants.COLLECTION_GROUPS)
                                .document(groupId)
                                .get()
                                .addOnSuccessListener(groupSnapshot -> {
                                    Group group = parseGroup(groupSnapshot);
                                    if (group != null && isUserMemberOrCreator(group, userId)) {
                                        mergeGroups(Collections.singletonList(group), mergedGroups, seenGroupIds);
                                    }
                                    if (pendingGroups.decrementAndGet() == 0) {
                                        deliverSortedGroups(callback, mergedGroups);
                                    }
                                })
                                .addOnFailureListener(e -> {
                                    if (pendingGroups.decrementAndGet() == 0) {
                                        deliverSortedGroups(callback, mergedGroups);
                                    }
                                });
                    }
                })
                .addOnFailureListener(e -> deliverSortedGroups(callback, mergedGroups));
    }

    private Group parseGroup(DocumentSnapshot document) {
        if (document == null || !document.exists()) {
            return null;
        }
        Group group = document.toObject(Group.class);
        if (group == null) {
            return null;
        }
        if (group.getGroupId() == null || group.getGroupId().trim().isEmpty()) {
            group.setGroupId(document.getId());
        }
        return group;
    }

    private boolean isUserMemberOrCreator(Group group, String userId) {
        if (group == null || userId == null || userId.trim().isEmpty()) {
            return false;
        }
        if (userId.equals(group.getCreatedBy())) {
            return true;
        }
        List<String> members = group.getMemberIds();
        return members != null && members.contains(userId);
    }

    private void deliverSortedGroups(GroupListCallback callback, List<Group> mergedGroups) {
        List<Group> sorted = new ArrayList<>(mergedGroups);
        Collections.sort(sorted, (g1, g2) -> {
            if (g1.getCreatedAt() == null && g2.getCreatedAt() == null) return 0;
            if (g1.getCreatedAt() == null) return 1;
            if (g2.getCreatedAt() == null) return -1;
            return g2.getCreatedAt().compareTo(g1.getCreatedAt());
        });
        callback.onSuccess(sorted);
    }
}
