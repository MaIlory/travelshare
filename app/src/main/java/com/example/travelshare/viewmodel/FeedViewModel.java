package com.example.travelshare.viewmodel;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.example.travelshare.model.Photo;
import com.example.travelshare.repository.PhotoRepository;
import com.google.firebase.firestore.DocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class FeedViewModel extends ViewModel {
    
    private final PhotoRepository photoRepository;
    
    public enum FeedState {
        IDLE,
        LOADING,
        REFRESHING,
        LOAD_MORE,
        ERROR
    }
    
    private final MutableLiveData<FeedState> feedStateLiveData = new MutableLiveData<>(FeedState.IDLE);
    private final MutableLiveData<List<Photo>> photosLiveData = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessageLiveData = new MutableLiveData<>();
    private final MutableLiveData<Boolean> hasMoreLiveData = new MutableLiveData<>(true);
    
    private DocumentSnapshot lastDocument;
    private boolean isLoadingMore = false;
    private String discoverySearchQuery = "";
    private String discoveryLocationType = "";
    
    public FeedViewModel() {
        this.photoRepository = new PhotoRepository();
    }
    
    public LiveData<FeedState> getFeedState() {
        return feedStateLiveData;
    }
    
    public LiveData<List<Photo>> getPhotos() {
        return photosLiveData;
    }
    
    public LiveData<String> getErrorMessage() {
        return errorMessageLiveData;
    }
    
    public LiveData<Boolean> getHasMore() {
        return hasMoreLiveData;
    }

    public void setDiscoveryFilters(String searchQuery, String locationType) {
        this.discoverySearchQuery = searchQuery == null ? "" : searchQuery.trim();
        this.discoveryLocationType = locationType == null ? "" : locationType.trim();
        resetPagination();
    }
    
    public void loadPublicPhotos(boolean refresh) {
        if (hasActiveDiscoveryFilters()) {
            loadFilteredPublicPhotos(refresh);
            return;
        }

        if (refresh) {
            lastDocument = null;
            feedStateLiveData.setValue(FeedState.REFRESHING);
        } else if (isLoadingMore) {
            return; // Prevent duplicate load more requests
        } else if (lastDocument != null) {
            isLoadingMore = true;
            feedStateLiveData.setValue(FeedState.LOAD_MORE);
        } else {
            feedStateLiveData.setValue(FeedState.LOADING);
        }
        
        photoRepository.getPublicPhotos(lastDocument, new PhotoRepository.PhotoListCallback() {
            @Override
            public void onSuccess(List<Photo> photos, DocumentSnapshot lastDoc) {
                isLoadingMore = false;
                feedStateLiveData.postValue(FeedState.IDLE);
                lastDocument = lastDoc;
                
                // Check if there are more photos to load
                hasMoreLiveData.postValue(photos.size() >= 20);
                
                if (refresh || photosLiveData.getValue() == null) {
                    photosLiveData.postValue(photos);
                } else {
                    // Append to existing list for pagination
                    List<Photo> currentPhotos = photosLiveData.getValue();
                    if (currentPhotos != null) {
                        List<Photo> updatedPhotos = new ArrayList<>(currentPhotos);
                        updatedPhotos.addAll(photos);
                        photosLiveData.postValue(updatedPhotos);
                    } else {
                        photosLiveData.postValue(photos);
                    }
                }
            }
            
            @Override
            public void onError(Exception e) {
                isLoadingMore = false;
                feedStateLiveData.postValue(FeedState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
                });
    }

    private void loadFilteredPublicPhotos(boolean refresh) {
        if (refresh) {
            feedStateLiveData.setValue(FeedState.REFRESHING);
        } else {
            feedStateLiveData.setValue(FeedState.LOADING);
        }

        photoRepository.searchPublicPhotos(discoverySearchQuery, discoveryLocationType, new PhotoRepository.PhotoListCallback() {
            @Override
            public void onSuccess(List<Photo> photos, DocumentSnapshot lastDoc) {
                isLoadingMore = false;
                lastDocument = null;
                feedStateLiveData.postValue(FeedState.IDLE);
                hasMoreLiveData.postValue(false);
                photosLiveData.postValue(photos);
            }

            @Override
            public void onError(Exception e) {
                isLoadingMore = false;
                feedStateLiveData.postValue(FeedState.ERROR);
                errorMessageLiveData.postValue(getErrorMessage(e));
            }
        });
    }
    
    public void loadFollowingPhotos(List<String> followingUserIds, boolean refresh) {
        if (followingUserIds == null || followingUserIds.isEmpty()) {
            feedStateLiveData.setValue(FeedState.IDLE);
            photosLiveData.setValue(new ArrayList<>());
            return;
        }
        
        if (refresh) {
            lastDocument = null;
            feedStateLiveData.setValue(FeedState.REFRESHING);
        } else if (isLoadingMore) {
            return;
        } else if (lastDocument != null) {
            isLoadingMore = true;
            feedStateLiveData.setValue(FeedState.LOAD_MORE);
        } else {
            feedStateLiveData.setValue(FeedState.LOADING);
        }
        
        String currentUserId = com.example.travelshare.utils.FirebaseUtil.getCurrentUserId();
        
        photoRepository.getFollowingPhotos(currentUserId, followingUserIds, lastDocument, 
            new PhotoRepository.PhotoListCallback() {
                @Override
                public void onSuccess(List<Photo> photos, DocumentSnapshot lastDoc) {
                    isLoadingMore = false;
                    feedStateLiveData.postValue(FeedState.IDLE);
                    lastDocument = lastDoc;
                    
                    hasMoreLiveData.postValue(photos.size() >= 20);
                    
                    if (refresh || photosLiveData.getValue() == null) {
                        photosLiveData.postValue(photos);
                    } else {
                        List<Photo> currentPhotos = photosLiveData.getValue();
                        if (currentPhotos != null) {
                            List<Photo> updatedPhotos = new ArrayList<>(currentPhotos);
                            updatedPhotos.addAll(photos);
                            photosLiveData.postValue(updatedPhotos);
                        } else {
                            photosLiveData.postValue(photos);
                        }
                    }
                }
                
                @Override
                public void onError(Exception e) {
                    isLoadingMore = false;
                    feedStateLiveData.postValue(FeedState.ERROR);
                    errorMessageLiveData.postValue(getErrorMessage(e));
                }
            });
    }
    
    public void toggleLike(String photoId, int position) {
        String userId = com.example.travelshare.utils.FirebaseUtil.getCurrentUserId();
        if (userId == null) {
            errorMessageLiveData.setValue("Please sign in to like photos");
            return;
        }
        
        photoRepository.toggleLike(photoId, userId, new PhotoRepository.LikeCallback() {
            @Override
            public void onSuccess(boolean isLiked) {
                List<Photo> currentPhotos = photosLiveData.getValue();
                if (currentPhotos != null && position >= 0 && position < currentPhotos.size()) {
                    List<Photo> updatedPhotos = new ArrayList<>(currentPhotos);
                    Photo photo = copyPhoto(updatedPhotos.get(position));
                    if (isLiked) {
                        photo.setLikesCount(photo.getLikesCount() + 1);
                    } else {
                        photo.setLikesCount(Math.max(0, photo.getLikesCount() - 1));
                    }
                    updatedPhotos.set(position, photo);
                    photosLiveData.postValue(updatedPhotos);
                }
            }
            
            @Override
            public void onError(Exception e) {
                errorMessageLiveData.postValue("Failed to like photo");
            }
        });
    }
    
    public void resetPagination() {
        lastDocument = null;
        isLoadingMore = false;
        hasMoreLiveData.setValue(true);
    }

    private boolean hasActiveDiscoveryFilters() {
        return (discoverySearchQuery != null && !discoverySearchQuery.isEmpty())
                || (discoveryLocationType != null && !discoveryLocationType.isEmpty());
    }
    
    private String getErrorMessage(Exception e) {
        String message = e.getMessage();
        if (message == null) {
            return "An error occurred. Please try again";
        }
        
        if (message.contains("network error") || message.contains("Unable to resolve host")) {
            return "Network error. Please check your connection";
        } else if (message.contains("permission denied") || message.contains("PERMISSION_DENIED")) {
            return "Permission denied";
        } else {
            return "Couldn't load photos. Pull down to refresh";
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
}
