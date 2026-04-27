package com.example.travelshare.repository;

import com.example.travelshare.model.Group;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

public class GroupRepository {

    private final FirebaseFirestore firestore;

    public GroupRepository() {
        this.firestore = FirebaseUtil.getFirestore();
    }

    public interface GroupListCallback {
        void onSuccess(List<Group> groups);
        void onError(Exception e);
    }

    public void getUserGroups(String userId, GroupListCallback callback) {
        if (userId == null || userId.trim().isEmpty()) {
            callback.onError(new IllegalArgumentException("Invalid user ID"));
            return;
        }

        firestore.collection(Constants.COLLECTION_GROUPS)
                .whereArrayContains("memberIds", userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    List<Group> groups = new ArrayList<>();
                    for (DocumentSnapshot document : queryDocumentSnapshots.getDocuments()) {
                        Group group = document.toObject(Group.class);
                        if (group != null) {
                            groups.add(group);
                        }
                    }
                    callback.onSuccess(groups);
                })
                .addOnFailureListener(callback::onError);
    }
}
