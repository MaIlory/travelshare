package com.example.travelshare.view.groups;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.example.travelshare.databinding.ActivityCreateGroupBinding;
import com.example.travelshare.model.Group;
import com.example.travelshare.repository.GroupRepository;
import com.example.travelshare.utils.FirebaseUtil;

public class CreateGroupActivity extends AppCompatActivity {

    private ActivityCreateGroupBinding binding;
    private final GroupRepository groupRepository = new GroupRepository();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCreateGroupBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupToolbar();
        setupActions();
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbarCreateGroup);
        binding.toolbarCreateGroup.setNavigationOnClickListener(v -> finish());
    }

    private void setupActions() {
        binding.buttonCreateGroup.setOnClickListener(v -> {
            String name = binding.editGroupName.getText() != null ? binding.editGroupName.getText().toString().trim() : "";
            String desc = binding.editGroupDescription.getText() != null ? binding.editGroupDescription.getText().toString().trim() : "";

            if (name.isEmpty()) {
                binding.editGroupName.setError("Name is required");
                return;
            }

            String currentUserId = FirebaseUtil.getCurrentUserId();
            if (currentUserId == null) {
                Toast.makeText(this, "You must be signed in", Toast.LENGTH_SHORT).show();
                return;
            }

            binding.progressBarCreate.setVisibility(View.VISIBLE);
            binding.buttonCreateGroup.setEnabled(false);

            groupRepository.createGroup(name, desc, currentUserId, new GroupRepository.ActionCallback() {
                @Override
                public void onSuccess(Group group) {
                    binding.progressBarCreate.setVisibility(View.GONE);
                    Toast.makeText(CreateGroupActivity.this, "Group created!", Toast.LENGTH_SHORT).show();
                    finish();
                }

                @Override
                public void onError(Exception e) {
                    binding.progressBarCreate.setVisibility(View.GONE);
                    binding.buttonCreateGroup.setEnabled(true);
                    Toast.makeText(CreateGroupActivity.this, "Failed to create group: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        binding = null;
    }
}
