package com.example.travelshare.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.StyleSpan;
import android.graphics.Typeface;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.travelshare.R;
import com.example.travelshare.model.Photo;
import com.example.travelshare.utils.TimeUtils;

import java.util.ArrayList;
import java.util.List;

public class PhotoFeedAdapter extends RecyclerView.Adapter<PhotoFeedAdapter.PhotoViewHolder> {
    
    private List<Photo> photos = new ArrayList<>();
    private OnPhotoClickListener listener;
    
    public interface OnPhotoClickListener {
        void onPhotoClick(Photo photo, int position);
        void onLikeClick(Photo photo, int position);
        void onAuthorClick(Photo photo);
    }
    
    public PhotoFeedAdapter(OnPhotoClickListener listener) {
        this.listener = listener;
    }
    
    public void setPhotos(List<Photo> newPhotos) {
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new PhotoDiffCallback(this.photos, newPhotos));
        this.photos = new ArrayList<>(newPhotos);
        diffResult.dispatchUpdatesTo(this);
    }
    
    @NonNull
    @Override
    public PhotoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_photo_feed, parent, false);
        return new PhotoViewHolder(view);
    }
    
    @Override
    public void onBindViewHolder(@NonNull PhotoViewHolder holder, int position) {
        Photo photo = photos.get(position);
        holder.bind(photo, position);
    }
    
    @Override
    public int getItemCount() {
        return photos.size();
    }
    
    class PhotoViewHolder extends RecyclerView.ViewHolder {
        private final ImageView imageUserAvatar;
        private final TextView textAuthorName;
        private final TextView textTimestamp;
        private final ImageView imagePhotoThumbnail;
        private final TextView textDescription;
        private final ImageView iconLocation;
        private final TextView textLocation;
        private final ImageButton buttonLike;
        private final ImageButton buttonComments;
        private final ImageButton buttonMoreOptions;
        private final TextView textLikesCount;
        private final TextView textCommentsCount;
        
        public PhotoViewHolder(@NonNull View itemView) {
            super(itemView);
            imageUserAvatar = itemView.findViewById(R.id.imageUserAvatar);
            textAuthorName = itemView.findViewById(R.id.textAuthorName);
            textTimestamp = itemView.findViewById(R.id.textTimestamp);
            imagePhotoThumbnail = itemView.findViewById(R.id.imagePhotoThumbnail);
            textDescription = itemView.findViewById(R.id.textDescription);
            iconLocation = itemView.findViewById(R.id.iconLocation);
            textLocation = itemView.findViewById(R.id.textLocation);
            buttonLike = itemView.findViewById(R.id.buttonLike);
            buttonComments = itemView.findViewById(R.id.buttonComments);
            buttonMoreOptions = itemView.findViewById(R.id.buttonMoreOptions);
            textLikesCount = itemView.findViewById(R.id.textLikesCount);
            textCommentsCount = itemView.findViewById(R.id.textCommentsCount);
        }
        
        public void bind(Photo photo, int position) {
            // Author name
            String authorName = photo.getAuthorName();
            if (authorName == null || authorName.trim().isEmpty()) {
                authorName = "Traveler";
            }
            textAuthorName.setText(authorName);
            
            // Timestamp
            textTimestamp.setText(TimeUtils.getRelativeTimeString(photo.getCreatedAt()));
            
            // Photo thumbnail
            String previewUrl = (photo.getThumbnailUrl() != null && !photo.getThumbnailUrl().isEmpty())
                    ? photo.getThumbnailUrl()
                    : photo.getImageUrl();
            Glide.with(itemView.getContext())
                    .load(previewUrl)
                    .placeholder(android.R.drawable.ic_menu_gallery)
                    .error(android.R.drawable.ic_menu_gallery)
                    .centerCrop()
                    .into(imagePhotoThumbnail);
            
            // Caption (author + description)
            if (!TextUtils.isEmpty(photo.getDescription())) {
                String caption = photo.getDescription().trim();
                String fullCaption = authorName + " " + caption;
                SpannableString styledCaption = new SpannableString(fullCaption);
                styledCaption.setSpan(
                        new StyleSpan(Typeface.BOLD),
                        0,
                        authorName.length(),
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                );
                textDescription.setText(styledCaption);
                textDescription.setVisibility(View.VISIBLE);
            } else {
                textDescription.setVisibility(View.GONE);
            }
            
            // Location
            if (photo.getLocationName() != null && !photo.getLocationName().isEmpty()) {
                textLocation.setText(photo.getLocationName());
                textLocation.setVisibility(View.VISIBLE);
                iconLocation.setVisibility(View.VISIBLE);
            } else {
                textLocation.setVisibility(View.GONE);
                iconLocation.setVisibility(View.GONE);
            }
            
            // Likes count
            textLikesCount.setText(itemView.getContext().getString(R.string.likes_count, photo.getLikesCount()));
            
            // Comments count
            if (photo.getCommentsCount() > 0) {
                textCommentsCount.setText(itemView.getContext().getString(R.string.comments_count, photo.getCommentsCount()));
                textCommentsCount.setVisibility(View.VISIBLE);
            } else {
                textCommentsCount.setVisibility(View.GONE);
            }
            
            // Click listeners
            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onPhotoClick(photo, position);
                }
            });
            
            buttonLike.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onLikeClick(photo, position);
                }
            });

            buttonComments.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onPhotoClick(photo, position);
                }
            });

            textCommentsCount.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onPhotoClick(photo, position);
                }
            });

            buttonMoreOptions.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onPhotoClick(photo, position);
                }
            });
            
            imageUserAvatar.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onAuthorClick(photo);
                }
            });
            
            textAuthorName.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onAuthorClick(photo);
                }
            });
        }
    }
    
    private static class PhotoDiffCallback extends DiffUtil.Callback {
        private final List<Photo> oldList;
        private final List<Photo> newList;
        
        public PhotoDiffCallback(List<Photo> oldList, List<Photo> newList) {
            this.oldList = oldList;
            this.newList = newList;
        }
        
        @Override
        public int getOldListSize() {
            return oldList.size();
        }
        
        @Override
        public int getNewListSize() {
            return newList.size();
        }
        
        @Override
        public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
            return oldList.get(oldItemPosition).getPhotoId()
                    .equals(newList.get(newItemPosition).getPhotoId());
        }
        
        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            Photo oldPhoto = oldList.get(oldItemPosition);
            Photo newPhoto = newList.get(newItemPosition);
            
            return oldPhoto.getLikesCount() == newPhoto.getLikesCount() &&
                   oldPhoto.getCommentsCount() == newPhoto.getCommentsCount() &&
                   java.util.Objects.equals(oldPhoto.getDescription(), newPhoto.getDescription()) &&
                   java.util.Objects.equals(oldPhoto.getLocationName(), newPhoto.getLocationName()) &&
                   java.util.Objects.equals(oldPhoto.getAuthorName(), newPhoto.getAuthorName());
        }
    }
}
