package com.example.travelshare.view.feed;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.travelshare.R;
import com.example.travelshare.adapter.SearchUserAdapter;
import com.example.travelshare.model.User;
import com.example.travelshare.repository.UserRepository;
import com.example.travelshare.utils.Constants;
import com.example.travelshare.utils.FirebaseUtil;
import com.example.travelshare.view.profile.UserProfileActivity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SearchFeedFragment extends FeedFragment {
    private TextWatcher searchTextWatcher;
    private SearchUserAdapter searchUserAdapter;
    private final UserRepository userRepository = new UserRepository();
    private final List<User> allUsers = new ArrayList<>();

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        updateEmptyStateText(
                getString(R.string.empty_search_title),
                getString(R.string.empty_search_message)
        );
        setupUserSearch();
        setupFilters();
        loadUsers();
    }

    @Override
    protected void loadFeed(boolean refresh) {
        viewModel.loadPublicPhotos(refresh);
    }

    private void setupUserSearch() {
        searchUserAdapter = new SearchUserAdapter(this::openUserProfile);
        binding.recyclerUsers.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerUsers.setAdapter(searchUserAdapter);
        binding.recyclerUsers.setVisibility(View.GONE);
        binding.textNoUsersFound.setVisibility(View.GONE);
    }

    private void setupFilters() {
        binding.layoutDiscoveryFilters.setVisibility(View.VISIBLE);
        binding.editSearchQuery.setOnEditorActionListener((TextView v, int actionId, KeyEvent event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE) {
                applyFilters();
                return true;
            }
            return false;
        });

        searchTextWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                String query = s == null ? "" : s.toString().trim();
                if (query.isEmpty()) {
                    clearFilters();
                } else {
                    updateUserResults(query);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        };
        binding.editSearchQuery.addTextChangedListener(searchTextWatcher);
    }

    private void loadUsers() {
        userRepository.getAllUsers(300, new UserRepository.UserListCallback() {
            @Override
            public void onSuccess(List<User> users) {
                allUsers.clear();
                if (users != null) {
                    allUsers.addAll(users);
                }
                String currentQuery = binding.editSearchQuery.getText() == null
                        ? ""
                        : binding.editSearchQuery.getText().toString().trim();
                updateUserResults(currentQuery);
            }

            @Override
            public void onError(Exception e) {
                String message = e != null && e.getMessage() != null && !e.getMessage().trim().isEmpty()
                        ? e.getMessage()
                        : getString(R.string.error_load_users);
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void applyFilters() {
        String searchQuery = binding.editSearchQuery.getText() == null
                ? ""
                : binding.editSearchQuery.getText().toString().trim();
        updateUserResults(searchQuery);
        viewModel.setDiscoveryFilters(searchQuery, "");
        loadFeed(true);
    }

    private void clearFilters() {
        if (binding.editSearchQuery.getText() != null
                && binding.editSearchQuery.getText().length() > 0) {
            binding.editSearchQuery.setText("");
        }
        binding.recyclerUsers.setVisibility(View.GONE);
        binding.textNoUsersFound.setVisibility(View.GONE);
        searchUserAdapter.setUsers(new ArrayList<>());
        viewModel.setDiscoveryFilters("", "");
        loadFeed(true);
    }

    private void updateUserResults(String query) {
        if (query == null || query.trim().isEmpty()) {
            binding.recyclerUsers.setVisibility(View.GONE);
            binding.textNoUsersFound.setVisibility(View.GONE);
            searchUserAdapter.setUsers(new ArrayList<>());
            return;
        }

        String normalizedQuery = query.trim().toLowerCase(Locale.ROOT);
        String currentUserId = FirebaseUtil.getCurrentUserId();
        List<User> filteredUsers = new ArrayList<>();
        for (User user : allUsers) {
            if (user == null || user.getUserId() == null || user.getUserId().trim().isEmpty()) {
                continue;
            }
            if (currentUserId != null && currentUserId.equals(user.getUserId())) {
                continue;
            }
            String displayName = user.getDisplayName() == null ? "" : user.getDisplayName().toLowerCase(Locale.ROOT);
            String email = user.getEmail() == null ? "" : user.getEmail().toLowerCase(Locale.ROOT);
            if (displayName.contains(normalizedQuery) || email.contains(normalizedQuery)) {
                filteredUsers.add(user);
            }
        }

        searchUserAdapter.setUsers(filteredUsers);
        binding.recyclerUsers.setVisibility(filteredUsers.isEmpty() ? View.GONE : View.VISIBLE);
        binding.textNoUsersFound.setVisibility(filteredUsers.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void openUserProfile(User user) {
        if (user == null || user.getUserId() == null || user.getUserId().trim().isEmpty()) {
            Toast.makeText(requireContext(), R.string.user_not_available, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(requireContext(), UserProfileActivity.class);
        intent.putExtra(Constants.EXTRA_USER_ID, user.getUserId());
        startActivity(intent);
    }

    @Override
    public void onDestroyView() {
        if (binding != null && searchTextWatcher != null) {
            binding.editSearchQuery.removeTextChangedListener(searchTextWatcher);
        }
        searchTextWatcher = null;
        super.onDestroyView();
    }
}

