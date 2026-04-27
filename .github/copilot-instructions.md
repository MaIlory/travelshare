# TravelShare - Copilot Instructions

## Project Overview

TravelShare is an Android travel photo sharing application split into two main parts:
- **Part 1: TravelShare** - Photo sharing and discovery (this implementation)
- **Part 2: TravelPath** - Intelligent tour route generator (handled by team partner)
- **Part 3: Bridge** - Integration between both parts

This repository implements **Part 1: TravelShare** only.

## Build, Test, and Lint Commands

### Building
```bash
# Build debug APK
./gradlew assembleDebug

# Build release APK
./gradlew assembleRelease

# Clean build
./gradlew clean build
```

### Testing
```bash
# Run all unit tests
./gradlew test

# Run a specific test class
./gradlew test --tests com.example.travelshare.ExampleUnitTest

# Run instrumented tests (requires connected device/emulator)
./gradlew connectedAndroidTest

# Run a specific instrumented test
./gradlew connectedAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.travelshare.ExampleInstrumentedTest
```

### Linting
```bash
# Run lint checks
./gradlew lint

# Generate lint report
./gradlew lintDebug
```

## Architecture

### MVVM Pattern
The application follows **Model-View-ViewModel (MVVM)** architecture:

```
app/src/main/java/com/example/travelshare/
├── model/          # Data classes and entities
│   ├── User.java
│   ├── Photo.java
│   ├── Group.java
│   └── Comment.java
├── view/           # Activities and Fragments
│   ├── auth/       # Authentication screens
│   ├── feed/       # Discovery and Following feeds
│   ├── photo/      # Photo detail and posting
│   ├── profile/    # User profiles
│   └── groups/     # Group management
├── viewmodel/      # ViewModels (business logic)
│   ├── AuthViewModel.java
│   ├── PhotoViewModel.java
│   └── FeedViewModel.java
└── repository/     # Data layer (Firebase interactions)
    ├── UserRepository.java
    ├── PhotoRepository.java
    └── GroupRepository.java
```

### Firebase Backend Structure

**Collections:**
- `users/` - User profiles and metadata
- `photos/` - Photo metadata with references to Storage
- `groups/` - Travel group information
- `likes/` - Like relationships (userId + photoId)
- `comments/` - Comments on photos
- `follows/` - Follow relationships
- `notifications/` - User notifications
- `reports/` - Content moderation reports

**Storage Buckets:**
- `photos/` - Full resolution images
- `thumbnails/` - Compressed thumbnails
- `profile_pictures/` - User avatars

### Dual Mode Operation

The app supports two distinct modes:

1. **Anonymous Mode** (default):
   - Read-only access to public photos
   - Search and browse functionality
   - Local storage for temporary likes (not synced)
   - Redirect to auth for write operations

2. **Authenticated Mode** (requires Firebase Auth):
   - Full CRUD operations on photos
   - Group creation and membership
   - Social features (comments, following)
   - Push notifications via FCM

Check authentication state using `FirebaseAuth.getInstance().getCurrentUser()` before enabling write operations.

## Key Conventions

### ViewBinding
ViewBinding is enabled project-wide. Always use ViewBinding instead of `findViewById()`:

```java
// In Activities
private ActivityMainBinding binding;

@Override
protected void onCreate(Bundle savedInstanceState) {
    super.onCreate(savedInstanceState);
    binding = ActivityMainBinding.inflate(getLayoutInflater());
    setContentView(binding.getRoot());
}

// IMPORTANT: Set binding to null in onDestroy to prevent memory leaks
@Override
protected void onDestroy() {
    super.onDestroy();
    binding = null;
}

// In Fragments
private FragmentFeedBinding binding;

@Override
public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
    binding = FragmentFeedBinding.inflate(inflater, container, false);
    return binding.getRoot();
}

@Override
public void onDestroyView() {
    super.onDestroyView();
    binding = null;
}
```

### Repository Pattern with Callbacks

Repositories use callback interfaces for async operations instead of returning LiveData directly:

```java
public interface AuthCallback {
    void onSuccess();
    void onError(Exception e);
}

public void loginUser(String email, String password, AuthCallback callback) {
    firebaseAuth.signInWithEmailAndPassword(email, password)
        .addOnSuccessListener(authResult -> callback.onSuccess())
        .addOnFailureListener(callback::onError);
}
```

This pattern provides:
- Clear separation between data layer and UI layer
- Explicit error handling at the repository level
- ViewModels transform callbacks into LiveData for UI observation

### ViewModel State Management

ViewModels expose state via LiveData with enum-based states:

```java
public enum AuthState {
    IDLE,           // Initial state
    LOADING,        // Operation in progress
    AUTHENTICATED,  // User logged in
    UNAUTHENTICATED,// User not logged in
    ANONYMOUS,      // Guest mode
    ERROR           // Operation failed
}

private final MutableLiveData<AuthState> authStateLiveData;
private final MutableLiveData<String> errorMessageLiveData;
```

**Pattern:**
1. State changes drive UI updates (show/hide loading, enable/disable buttons)
2. Error messages are separate LiveData for Toast/Snackbar display
3. Validate inputs in ViewModel before calling Repository

### Activity Lifecycle for Authentication

Activities observe ViewModel state in `setupObservers()`:

```java
private void setupObservers() {
    viewModel.getAuthState().observe(this, authState -> {
        switch (authState) {
            case LOADING:
                showLoading(true);
                break;
            case AUTHENTICATED:
                showLoading(false);
                navigateToMain();
                break;
            case ERROR:
                showLoading(false);
                // Error message handled separately
                break;
        }
    });
    
    viewModel.getErrorMessage().observe(this, errorMessage -> {
        if (errorMessage != null && !errorMessage.isEmpty()) {
            Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show();
        }
    });
}
```

### Firebase Queries with Pagination

All photo/user listings must implement pagination to avoid loading excessive data:

```java
// First page
Query query = db.collection("photos")
    .orderBy("createdAt", Query.Direction.DESCENDING)
    .limit(20);

// Subsequent pages
Query nextQuery = db.collection("photos")
    .orderBy("createdAt", Query.Direction.DESCENDING)
    .startAfter(lastDocument)
    .limit(20);
```

### Image Handling

Always compress images before uploading to Firebase Storage:

1. Capture/select image
2. Compress to max 1920x1080 for full image
3. Generate 400x400 thumbnail
4. Upload both to separate Storage paths
5. Store URLs in Firestore document

Use Glide for loading images with placeholder and error states.

### Location Data

Photos store location in two formats:
- `location: GeoPoint` - Precise coordinates for map display
- `locationName: String` - Human-readable location (e.g., "Eiffel Tower, Paris")

Use `locationType` enum: "nature", "museum", "street", "shop", "restaurant", "monument", "other"

### Navigation Between Parts

Since TravelShare (Part 1) and TravelPath (Part 2) are separate implementations:
- Use explicit Intents to navigate between parts
- Pass minimal data via Intent extras (IDs, not full objects)
- Maintain independent navigation graphs per part
- Bridge component handles deep linking between parts

### Resource Naming

Follow Material Design naming conventions:
- Layouts: `activity_*`, `fragment_*`, `item_*`, `dialog_*`
- IDs: `camelCase` (e.g., `@+id/buttonSignIn`)
- Colors: Semantic names in `colors.xml` (e.g., `primary`, `onSurface`)
- Strings: Snake case (e.g., `welcome_back`, `sign_in`)

### Error Handling

Transform Firebase exceptions into user-friendly messages in the ViewModel:

```java
private String getErrorMessage(Exception e) {
    String message = e.getMessage();
    if (message == null) {
        return "An error occurred";
    }

    if (message.contains("email address is already in use")) {
        return "This email is already registered";
    } else if (message.contains("password is invalid")) {
        return "Invalid password";
    } else if (message.contains("no user record")) {
        return "No account found with this email";
    } else if (message.contains("network error")) {
        return "Network error. Please check your connection";
    } else {
        return message;
    }
}
```

This keeps error handling logic in one place and provides consistent UX.

### Utility Classes

Use `FirebaseUtil` for centralized Firebase access:

```java
// Don't create multiple Firebase instances
FirebaseAuth auth = FirebaseUtil.getAuth();
FirebaseFirestore db = FirebaseUtil.getFirestore();
FirebaseStorage storage = FirebaseUtil.getStorage();

// Helper methods
String userId = FirebaseUtil.getCurrentUserId();
boolean isAuth = FirebaseUtil.isUserAuthenticated();
```

Use `Constants` for all hardcoded strings (collection names, keys, codes):

```java
// Collections
db.collection(Constants.COLLECTION_USERS)
db.collection(Constants.COLLECTION_PHOTOS)

// Intent extras
intent.putExtra(Constants.EXTRA_PHOTO_ID, photoId);
```

### Navigation Patterns

Use Intent flags to control back stack behavior:

```java
// After successful login/register - clear back stack
Intent intent = new Intent(this, MainActivity.class);
intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
startActivity(intent);
finish();

// Normal navigation - keep back stack
Intent intent = new Intent(this, DetailActivity.class);
startActivity(intent);
```

### Security Rules Considerations

When writing Firebase queries, remember these security constraints:
- Anonymous users: read-only access to `isPublic: true` photos
- Authenticated users: can read their own data + public content
- Write operations require matching `authorId` field
- Group photos require membership verification

## Project Configuration

- **Language**: Java 11
- **Min SDK**: 24 (Android 7.0)
- **Target SDK**: 36
- **Compile SDK**: 36
- **Package**: `com.example.travelshare`

## UI/UX Mockups

Reference mockups are available in `TravelShare (2)/`:
- Authentication Screen.pdf
- Discovery Feed Screen.pdf
- Following Feed Screen.pdf
- Notifications Screen.pdf
- Photo Detail Screen.pdf
- Post Photo Screen.pdf
- Search & Explore Screen.pdf
- Settings Screen.pdf
- Travel Groups Screen.pdf
- User Profile Screen (No Badge).pdf

Implement screens following these mockups for consistency.

## Current Implementation Status

### ✅ Completed Phases

**Phase 0 - Configuration** (Complete)
- Firebase SDK integrated (Auth, Firestore, Storage, FCM)
- MVVM architecture established
- ViewBinding enabled
- All dependencies configured

**Phase 1 - Authentication** (Complete)
- `UserRepository` with Firebase Auth integration
- `AuthViewModel` with state management
- `LoginActivity`, `RegisterActivity`, `SplashActivity`
- Email/password authentication
- Guest mode support
- Session persistence
- Input validation
- Error handling with user-friendly messages

### 🚧 Implementation Patterns Established

These patterns from Phase 1 should be followed in future phases:

1. **Repository Layer**: Async callbacks for Firebase operations
2. **ViewModel Layer**: Enum states + separate error LiveData
3. **View Layer**: Observe state changes, update UI accordingly
4. **ViewBinding**: Always nullify in onDestroy/onDestroyView
5. **Navigation**: Use appropriate Intent flags for back stack control
6. **Utilities**: Centralize Firebase access via `FirebaseUtil`
7. **Constants**: All hardcoded values in `Constants.java`

### 📋 Remaining Phases

2. Photo management
3. Discovery feeds
4. Search & filters
5. Social interactions
6. User profiles
7. Travel groups
8. Maps & routing
9. Notifications
10. Settings & polish
11. Testing & optimization

See `plan.md` in session workspace for detailed requirements of each phase.
