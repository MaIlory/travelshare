package com.example.travelshare.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.travelshare.model.Comment;
import com.example.travelshare.model.Photo;
import com.example.travelshare.repository.PhotoRepository;
import com.example.travelshare.utils.FirebaseUtil;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class PhotoViewModel extends ViewModel {
    
    private final PhotoRepository photoRepository;
    
    public enum PhotoState {
        IDLE,
        LOADING,
        UPLOADING,
        UPLOAD_SUCCESS,
        DELETE_SUCCESS,
        ERROR
    }
    
    private final MutableLiveData<PhotoState> photoStateLiveData = new MutableLiveData<>(PhotoState.IDLE);
    private final MutableLiveData<Integer> uploadProgressLiveData = new MutableLiveData<>(0);
    private final MutableLiveData<String> errorMessageLiveData = new MutableLiveData<>();
    private final MutableLiveData<String> successMessageLiveData = new MutableLiveData<>();
    private final MutableLiveData<Photo> photoLiveData = new MutableLiveData<>();
    private final MutableLiveData<List<Photo>> photosLiveData = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isPhotoLikedLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<List<Comment>> commentsLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> commentSubmittedLiveData = new MutableLiveData<>(false);
    
    private DocumentSnapshot lastDocument;
    
    public PhotoViewModel() {
        this.photoRepository = new PhotoRepository();
    }
    
    public LiveData<PhotoState> getPhotoState() {
        return photoStateLiveData;
    }
    
    public LiveData<Integer> getUploadProgress() {
        return uploadProgressLiveData;
    }
    
    public LiveData<String> getErrorMessage() {
        return errorMessageLiveData;
    }
    
    public LiveData<String> getSuccessMessage() {
        return successMessageLiveData;
    }
    
    public LiveData<Photo> getPhoto() {
        return photoLiveData;
    }
    
    public LiveData<List<Photo>> getPhotos() {
        return photosLiveData;
    }

    public LiveData<Boolean> getIsPhotoLiked() {
        return isPhotoLikedLiveData;
    }

    public LiveData<List<Comment>> getComments() {
        return commentsLiveData;
    }

    public LiveData<Boolean> getCommentSubmitted() {
        return commentSubmittedLiveData;
    }
    
    public void uploadPhoto(Photo photo, byte[] imageBytes, byte[] thumbnailBytes) {
        // Validate inputs
        String validationError = validatePhoto(photo, imageBytes, thumbnailBytes);
        if (validationError != null) {
            photoStateLiveData.setValue(PhotoState.ERROR);
            errorMessageLiveData.setValue(validationError);
            return;
        }
        
        photoStateLiveData.setValue(PhotoState.UPLOADING);
        uploadProgressLiveData.setValue(0);
        
        photoRepository.uploadPhoto(photo, imageBytes, thumbnailBytes, new PhotoRepository.PhotoUploadCallback() {
            @Override
            public void onProgress(int progress) {
                uploadProgressLiveData.postValue(progress);
            }
            
            @Override
            public void onSuccess(String photoId) {
                photoStateLiveData.postValue(PhotoState.UPLOAD_SUCCESS);
                successMessageLiveData.postValue("Photo posted successfully!");
                uploadProgressLiveData.postValue(100);
            }
            
            @Override
            public void onError(Exception e) {
                photoStateLiveData.postValue(PhotoState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }
    
    public void getPhotoById(String photoId) {
        photoStateLiveData.setValue(PhotoState.LOADING);
        
        photoRepository.getPhotoById(photoId, new PhotoRepository.PhotoCallback() {
            @Override
            public void onSuccess(Photo photo) {
                photoStateLiveData.postValue(PhotoState.IDLE);
                photoLiveData.postValue(photo);
            }
            
            @Override
            public void onError(Exception e) {
                photoStateLiveData.postValue(PhotoState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }
    
    public void getUserPhotos(String userId, boolean refresh) {
        if (refresh) {
            lastDocument = null;
        }
        
        photoStateLiveData.setValue(PhotoState.LOADING);
        
        photoRepository.getUserPhotos(userId, lastDocument, new PhotoRepository.PhotoListCallback() {
            @Override
            public void onSuccess(List<Photo> photos, DocumentSnapshot lastDoc) {
                photoStateLiveData.postValue(PhotoState.IDLE);
                lastDocument = lastDoc;
                
                if (refresh) {
                    photosLiveData.postValue(photos);
                } else {
                    // Append to existing list for pagination
                    List<Photo> currentPhotos = photosLiveData.getValue();
                    if (currentPhotos != null) {
                        currentPhotos.addAll(photos);
                        photosLiveData.postValue(currentPhotos);
                    } else {
                        photosLiveData.postValue(photos);
                    }
                }
            }
            
            @Override
            public void onError(Exception e) {
                photoStateLiveData.postValue(PhotoState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }
    
    public void updatePhoto(Photo photo) {
        String validationError = validatePhotoForUpdate(photo);
        if (validationError != null) {
            photoStateLiveData.setValue(PhotoState.ERROR);
            errorMessageLiveData.setValue(validationError);
            return;
        }
        
        photoStateLiveData.setValue(PhotoState.LOADING);
        
        photoRepository.updatePhoto(photo, new PhotoRepository.PhotoCallback() {
            @Override
            public void onSuccess(Photo updatedPhoto) {
                photoStateLiveData.postValue(PhotoState.IDLE);
                photoLiveData.postValue(updatedPhoto);
                successMessageLiveData.postValue("Photo updated successfully");
            }
            
            @Override
            public void onError(Exception e) {
                photoStateLiveData.postValue(PhotoState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }
    
    public void deletePhoto(String photoId) {
        if (photoId == null || photoId.isEmpty()) {
            photoStateLiveData.setValue(PhotoState.ERROR);
            errorMessageLiveData.setValue("Invalid photo ID");
            return;
        }
        
        photoStateLiveData.setValue(PhotoState.LOADING);
        
        photoRepository.deletePhoto(photoId, new PhotoRepository.DeleteCallback() {
            @Override
            public void onSuccess() {
                photoStateLiveData.postValue(PhotoState.DELETE_SUCCESS);
                successMessageLiveData.postValue("Photo deleted successfully");
            }
            
            @Override
            public void onError(Exception e) {
                photoStateLiveData.postValue(PhotoState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }

    public void loadLikeStatus(String photoId) {
        String userId = com.example.travelshare.utils.FirebaseUtil.getCurrentUserId();
        if (userId == null || photoId == null || photoId.isEmpty()) {
            isPhotoLikedLiveData.setValue(false);
            return;
        }

        photoRepository.getLikeStatus(photoId, userId, new PhotoRepository.LikeCallback() {
            @Override
            public void onSuccess(boolean isLiked) {
                isPhotoLikedLiveData.postValue(isLiked);
            }

            @Override
            public void onError(Exception e) {
                isPhotoLikedLiveData.postValue(false);
            }
        });
    }

    public void toggleLike(String photoId) {
        String userId = FirebaseUtil.getCurrentUserId();
        if (userId == null) {
            photoStateLiveData.setValue(PhotoState.ERROR);
            errorMessageLiveData.setValue("Please sign in to like photos");
            return;
        }
        if (photoId == null || photoId.isEmpty()) {
            photoStateLiveData.setValue(PhotoState.ERROR);
            errorMessageLiveData.setValue("Invalid photo ID");
            return;
        }

        photoRepository.toggleLike(photoId, userId, new PhotoRepository.LikeCallback() {
            @Override
            public void onSuccess(boolean isLiked) {
                isPhotoLikedLiveData.postValue(isLiked);

                Photo currentPhoto = photoLiveData.getValue();
                if (currentPhoto != null) {
                    Photo updatedPhoto = copyPhoto(currentPhoto);
                    int likes = updatedPhoto.getLikesCount();
                    updatedPhoto.setLikesCount(isLiked ? likes + 1 : Math.max(0, likes - 1));
                    photoLiveData.postValue(updatedPhoto);
                }
            }

            @Override
            public void onError(Exception e) {
                photoStateLiveData.postValue(PhotoState.ERROR);
                errorMessageLiveData.postValue("Failed to update like");
            }
        });
    }

    public void loadComments(String photoId) {
        if (photoId == null || photoId.trim().isEmpty()) {
            errorMessageLiveData.setValue("Invalid photo ID");
            return;
        }

        photoRepository.getPhotoComments(photoId, new PhotoRepository.CommentListCallback() {
            @Override
            public void onSuccess(List<Comment> comments) {
                commentsLiveData.postValue(comments);
            }

            @Override
            public void onError(Exception e) {
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }

    public void addComment(String photoId, String commentText) {
        if (photoId == null || photoId.trim().isEmpty()) {
            errorMessageLiveData.setValue("Invalid photo ID");
            return;
        }
        if (commentText == null || commentText.trim().isEmpty()) {
            errorMessageLiveData.setValue("Comment cannot be empty");
            return;
        }

        FirebaseUser currentUser = FirebaseUtil.getCurrentUser();
        if (currentUser == null) {
            errorMessageLiveData.setValue("Please sign in to comment");
            return;
        }

        String userName = currentUser.getDisplayName();
        if (userName == null || userName.trim().isEmpty()) {
            userName = currentUser.getEmail();
        }

        photoRepository.addComment(
                photoId,
                currentUser.getUid(),
                userName != null ? userName : "User",
                currentUser.getPhotoUrl() != null ? currentUser.getPhotoUrl().toString() : null,
                commentText,
                photoLiveData.getValue() != null ? photoLiveData.getValue().getAuthorId() : null,
                new PhotoRepository.CommentCallback() {
                    @Override
                    public void onSuccess(Comment comment) {
                        List<Comment> currentComments = commentsLiveData.getValue();
                        List<Comment> updated = currentComments == null ? new ArrayList<>() : new ArrayList<>(currentComments);
                        updated.add(0, comment);
                        commentsLiveData.postValue(updated);

                        Photo currentPhoto = photoLiveData.getValue();
                        if (currentPhoto != null) {
                            currentPhoto.setCommentsCount(currentPhoto.getCommentsCount() + 1);
                            photoLiveData.postValue(currentPhoto);
                        }

                        commentSubmittedLiveData.postValue(true);
                    }

                    @Override
                    public void onError(Exception e) {
                        errorMessageLiveData.postValue(getErrorMessage(e));
                    }
                }
        );
    }

    public void consumeCommentSubmittedEvent() {
        commentSubmittedLiveData.setValue(false);
    }
    
    private String validatePhoto(Photo photo, byte[] imageBytes, byte[] thumbnailBytes) {
        if (photo == null) {
            return "Photo cannot be null";
        }
        
        if (imageBytes == null || imageBytes.length == 0) {
            return "Please select an image";
        }
        
        if (thumbnailBytes == null || thumbnailBytes.length == 0) {
            return "Thumbnail generation failed";
        }
        
        // Check image size (10MB limit)
        if (imageBytes.length > 10 * 1024 * 1024) {
            return "Image is too large (max 10MB)";
        }
        
        // Validate description
        if (photo.getDescription() == null || photo.getDescription().trim().isEmpty()) {
            return "Please add a description";
        }
        
        if (photo.getDescription().length() > 500) {
            return "Description is too long (max 500 characters)";
        }
        
        // Validate tags
        if (photo.getTags() != null) {
            if (photo.getTags().size() > 10) {
                return "Maximum 10 tags allowed";
            }
            
            for (String tag : photo.getTags()) {
                if (tag.length() > 30) {
                    return "Tag is too long (max 30 characters)";
                }
            }
        }
        
        // Validate location if provided
        if (photo.getLocationName() != null && !photo.getLocationName().trim().isEmpty()) {
            if (photo.getLocation() == null) {
                // Location name provided but no coordinates - this is okay for manual entry
            }
        }
        
        return null; // Valid
    }
    
    private String validatePhotoForUpdate(Photo photo) {
        if (photo == null || photo.getPhotoId() == null) {
            return "Invalid photo";
        }
        
        if (photo.getDescription() == null || photo.getDescription().trim().isEmpty()) {
            return "Please add a description";
        }
        
        if (photo.getDescription().length() > 500) {
            return "Description is too long (max 500 characters)";
        }
        
        return null;
    }
    
    private String getErrorMessage(Exception e) {
        String message = e.getMessage();
        if (message == null) {
            return "An error occurred. Please try again";
        }
        String lowerMessage = message.toLowerCase();
        
        if (lowerMessage.contains("network error") || message.contains("Unable to resolve host")) {
            return "Network error. Please check your connection";
        } else if (lowerMessage.contains("permission denied") || message.contains("PERMISSION_DENIED")) {
            return "Permission denied. Please check your account settings";
        } else if (lowerMessage.contains("not authenticated")) {
            return "Please sign in to upload photos";
        } else if (lowerMessage.contains("object does not exist at location") ||
                   lowerMessage.contains("no object exists at the desired reference")) {
            return "Upload succeeded but file URL could not be read. Check Firebase Storage rules";
        } else if (lowerMessage.contains("cloudinary is not configured")) {
            return "Cloudinary is not configured. Add CLOUDINARY_CLOUD_NAME and CLOUDINARY_UPLOAD_PRESET in local.properties";
        } else if (lowerMessage.contains("cloudinary:")) {
            return message;
        } else if (lowerMessage.contains("storage")) {
            return "Upload failed. Please try again";
        } else {
            return message;
        }
    }

    private Photo copyPhoto(Photo source) {
        Photo copy = new Photo();
        copy.setPhotoId(source.getPhotoId());
        copy.setAuthorId(source.getAuthorId());
        copy.setAuthorName(source.getAuthorName());
        copy.setImageUrl(source.getImageUrl());
        copy.setThumbnailUrl(source.getThumbnailUrl());
        copy.setDescription(source.getDescription());
        copy.setLocation(source.getLocation());
        copy.setLocationName(source.getLocationName());
        copy.setLocationAddress(source.getLocationAddress());
        copy.setLocationType(source.getLocationType());
        copy.setTags(source.getTags() == null ? new ArrayList<>() : new ArrayList<>(source.getTags()));
        copy.setPublic(source.isPublic());
        copy.setGroupIds(source.getGroupIds() == null ? new ArrayList<>() : new ArrayList<>(source.getGroupIds()));
        copy.setCreatedAt(source.getCreatedAt());
        copy.setLikesCount(source.getLikesCount());
        copy.setCommentsCount(source.getCommentsCount());
        return copy;
    }
    
    public void resetState() {
        photoStateLiveData.setValue(PhotoState.IDLE);
        uploadProgressLiveData.setValue(0);
        errorMessageLiveData.setValue(null);
        successMessageLiveData.setValue(null);
        isPhotoLikedLiveData.setValue(false);
        commentSubmittedLiveData.setValue(false);
    }
}
