package com.example.travelshare.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.travelshare.R;
import com.example.travelshare.model.Group;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class GroupSelectAdapter extends RecyclerView.Adapter<GroupSelectAdapter.GroupViewHolder> {

    public interface OnGroupSelectionChangedListener {
        void onGroupSelectionChanged(String groupId, boolean selected);
    }

    private final List<Group> groups = new ArrayList<>();
    private final Set<String> selectedGroupIds = new HashSet<>();
    private final OnGroupSelectionChangedListener listener;

    public GroupSelectAdapter(OnGroupSelectionChangedListener listener) {
        this.listener = listener;
    }

    public void setGroups(List<Group> newGroups) {
        groups.clear();
        if (newGroups != null) {
            groups.addAll(newGroups);
        }
        notifyDataSetChanged();
    }

    public void setSelectedGroupIds(List<String> selectedIds) {
        selectedGroupIds.clear();
        if (selectedIds != null) {
            selectedGroupIds.addAll(selectedIds);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public GroupViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_group_select, parent, false);
        return new GroupViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull GroupViewHolder holder, int position) {
        holder.bind(groups.get(position));
    }

    @Override
    public int getItemCount() {
        return groups.size();
    }

    class GroupViewHolder extends RecyclerView.ViewHolder {
        private final CheckBox checkboxGroup;
        private final TextView textGroupName;

        GroupViewHolder(@NonNull View itemView) {
            super(itemView);
            checkboxGroup = itemView.findViewById(R.id.checkboxGroup);
            textGroupName = itemView.findViewById(R.id.textGroupName);
        }

        void bind(Group group) {
            String groupId = group.getGroupId();
            textGroupName.setText(group.getName());
            checkboxGroup.setChecked(groupId != null && selectedGroupIds.contains(groupId));

            itemView.setOnClickListener(v -> {
                if (groupId == null || groupId.trim().isEmpty()) {
                    return;
                }
                boolean isNowSelected = !checkboxGroup.isChecked();
                checkboxGroup.setChecked(isNowSelected);
                if (isNowSelected) {
                    selectedGroupIds.add(groupId);
                } else {
                    selectedGroupIds.remove(groupId);
                }
                if (listener != null) {
                    listener.onGroupSelectionChanged(groupId, isNowSelected);
                }
            });
        }
    }
}
