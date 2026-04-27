package com.example.travelshare.adapter;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import com.example.travelshare.view.feed.DiscoveryFeedFragment;
import com.example.travelshare.view.feed.FollowingFeedFragment;
import com.example.travelshare.view.feed.SearchFeedFragment;
import com.example.travelshare.view.profile.UserProfileFragment;

public class FeedPagerAdapter extends FragmentStateAdapter {
    
    public FeedPagerAdapter(@NonNull FragmentActivity fragmentActivity) {
        super(fragmentActivity);
    }
    
    @NonNull
    @Override
    public Fragment createFragment(int position) {
        switch (position) {
            case 0:
                return new FollowingFeedFragment();
            case 1:
                return new DiscoveryFeedFragment();
            case 2:
                return new SearchFeedFragment();
            case 3:
                return new UserProfileFragment();
            default:
                return new FollowingFeedFragment();
        }
    }
    
    @Override
    public int getItemCount() {
        return 4; // Following, Discovery, Search, Profile
    }
}
