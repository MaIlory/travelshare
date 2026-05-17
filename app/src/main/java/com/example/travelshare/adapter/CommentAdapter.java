package com.example.travelshare.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.travelshare.R;
import com.example.travelshare.model.Comment;
import com.example.travelshare.utils.TimeUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CommentAdapter extends RecyclerView.Adapter<CommentAdapter.CommentViewHolder> {

    private final List<Comment> comments = new ArrayList<>();
    private final Set<String> likedCommentIds = new HashSet<>();

    public void setComments(List<Comment> newComments) {
        comments.clear();
        if (newComments != null) {
            comments.addAll(newComments);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CommentViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_comment, parent, false);
        return new CommentViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CommentViewHolder holder, int position) {
        holder.bind(comments.get(position));
    }

    @Override
    public int getItemCount() {
        return comments.size();
    }

    class CommentViewHolder extends RecyclerView.ViewHolder {

        private final ImageView imageAvatar;
        private final TextView textUserName;
        private final TextView textTime;
        private final TextView textComment;
        private final ImageButton buttonCommentLike;

        CommentViewHolder(@NonNull View itemView) {
            super(itemView);
            imageAvatar = itemView.findViewById(R.id.imageCommentAvatar);
            textUserName = itemView.findViewById(R.id.textCommentUserName);
            textTime = itemView.findViewById(R.id.textCommentTime);
            textComment = itemView.findViewById(R.id.textCommentText);
            buttonCommentLike = itemView.findViewById(R.id.buttonCommentLike);
        }

        void bind(Comment comment) {
            textUserName.setText(comment.getUserName());
            textTime.setText(TimeUtils.getRelativeTimeString(comment.getCreatedAt()));
            textComment.setText(comment.getText());

            Glide.with(itemView.getContext())
                    .load(comment.getUserPhotoUrl())
                    .placeholder(android.R.drawable.ic_menu_myplaces)
                    .error(android.R.drawable.ic_menu_myplaces)
                    .circleCrop()
                    .into(imageAvatar);

            String likeKey = comment.getCommentId() == null || comment.getCommentId().isEmpty()
                    ? getAdapterPosition() + "_" + comment.getText()
                    : comment.getCommentId();
            boolean isLiked = likedCommentIds.contains(likeKey);
            buttonCommentLike.setImageResource(isLiked ? R.drawable.ic_favorite_24 : R.drawable.ic_favorite_border_24);

            buttonCommentLike.setOnClickListener(v -> {
                if (likedCommentIds.contains(likeKey)) {
                    likedCommentIds.remove(likeKey);
                } else {
                    likedCommentIds.add(likeKey);
                }
                int position = getBindingAdapterPosition();
                if (position != RecyclerView.NO_POSITION) {
                    notifyItemChanged(position);
                }
            });
        }
    }
}
