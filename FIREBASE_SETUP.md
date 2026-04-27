# Configuration Firebase - TravelShare

## ⚠️ IMPORTANT : Configuration Firebase requise

Le fichier `app/google-services.json` actuel est un fichier de démonstration. Vous **DEVEZ** le remplacer par votre propre configuration Firebase.

## Étapes pour configurer Firebase

### 1. Créer un projet Firebase

1. Allez sur [Firebase Console](https://console.firebase.google.com/)
2. Cliquez sur "Ajouter un projet"
3. Nommez votre projet (ex: "TravelShare")
4. Acceptez les conditions et créez le projet

### 2. Ajouter une application Android

1. Dans la console Firebase, cliquez sur l'icône Android
2. Enregistrez votre app avec le package : `com.example.travelshare`
3. Téléchargez le fichier `google-services.json`
4. Placez-le dans `app/google-services.json` (remplacez l'existant)

### 3. Activer les services Firebase

#### Authentication
1. Dans Firebase Console → Authentication → Sign-in method
2. Activez "Email/Password"
3. (Optionnel) Activez "Google" pour la connexion Google

#### Firestore Database
1. Dans Firebase Console → Firestore Database
2. Cliquez sur "Créer une base de données"
3. Choisissez "Mode test" pour commencer (à sécuriser plus tard)
4. Sélectionnez une région proche (ex: europe-west)

#### Storage (optionnel avec la config actuelle)
1. Dans Firebase Console → Storage
2. Cliquez sur "Commencer"
3. Choisissez "Mode test" pour commencer
4. Configurez les règles de sécurité plus tard

#### Cloud Messaging (FCM)
1. Dans Firebase Console → Cloud Messaging
2. Les paramètres par défaut sont suffisants
3. Notez la clé du serveur (sera utilisée pour les notifications)

### 4. Règles de sécurité Firestore

Une fois votre projet configuré, copiez ces règles dans Firestore :

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    
    // Helper functions
    function isAuthenticated() {
      return request.auth != null;
    }
    
    function isOwner(userId) {
      return isAuthenticated() && request.auth.uid == userId;
    }
    
    // Users collection
    match /users/{userId} {
      allow read: if true;  // Public profiles
      allow write: if isOwner(userId);
    }
    
    // Photos collection
    match /photos/{photoId} {
      allow read: if resource.data.isPublic == true || 
                     isOwner(resource.data.authorId) ||
                     (isAuthenticated() && request.auth.uid in resource.data.groupIds);
      allow create: if isAuthenticated();
      allow update, delete: if isOwner(resource.data.authorId);
    }
    
    // Groups collection
    match /groups/{groupId} {
      allow read: if isAuthenticated() && request.auth.uid in resource.data.memberIds;
      allow create: if isAuthenticated();
      allow update, delete: if isOwner(resource.data.createdBy);
    }
    
    // Likes collection
    match /likes/{likeId} {
      allow read: if true;
      allow create: if isAuthenticated();
      allow delete: if isOwner(resource.data.userId);
    }
    
    // Comments collection
    match /comments/{commentId} {
      allow read: if true;
      allow create: if isAuthenticated();
      allow update, delete: if isOwner(resource.data.userId);
    }
    
    // Follows collection
    match /follows/{followId} {
      allow read: if true;
      allow create, delete: if isAuthenticated();
    }
    
    // Notifications collection
    match /notifications/{notificationId} {
      allow read, write: if isOwner(resource.data.userId);
    }
    
    // Reports collection
    match /reports/{reportId} {
      allow create: if isAuthenticated();
      allow read: if false;  // Only admins (via backend)
    }
  }
}
```

### 5. Règles de sécurité Storage (optionnel)

Copiez ces règles dans Storage :

```javascript
rules_version = '2';
service firebase.storage {
  match /b/{bucket}/o {
    
    function isAuthenticated() {
      return request.auth != null;
    }
    
    function isImageFile() {
      return request.resource.contentType.matches('image/.*');
    }
    
    function isUnder10MB() {
      return request.resource.size < 10 * 1024 * 1024;
    }
    
    // Photos
    match /photos/{userId}/{photoId} {
      allow read: if true;
      allow write: if isAuthenticated() && 
                      request.auth.uid == userId &&
                      isImageFile() &&
                      isUnder10MB();
    }
    
    // Thumbnails
    match /thumbnails/{userId}/{photoId} {
      allow read: if true;
      allow write: if isAuthenticated() && 
                      request.auth.uid == userId &&
                      isImageFile() &&
                      isUnder10MB();
    }
    
    // Profile pictures
    match /profile_pictures/{userId} {
      allow read: if true;
      allow write: if isAuthenticated() && 
                      request.auth.uid == userId &&
                      isImageFile() &&
                      isUnder10MB();
    }
  }
}
```

### 6. Google Maps API (pour la géolocalisation)

1. Allez sur [Google Cloud Console](https://console.cloud.google.com/)
2. Sélectionnez votre projet Firebase
3. Activez "Maps SDK for Android"
4. Créez une clé API
5. Ajoutez la clé dans `AndroidManifest.xml` :

```xml
<meta-data
    android:name="com.google.android.geo.API_KEY"
    android:value="VOTRE_CLE_MAPS_API"/>
```

### 7. Test de la configuration

Après avoir configuré Firebase :

1. Synchronisez Gradle
2. Lancez l'application
3. Vérifiez que Firebase Analytics apparaît dans la console
4. Testez l'inscription d'un utilisateur

## Structure des collections Firestore

```
users/
  {userId}/
    - email
    - displayName
    - photoUrl
    - bio
    - createdAt
    
photos/
  {photoId}/
    - authorId
    - imageUrl
    - thumbnailUrl
    - description
    - location (GeoPoint)
    - tags[]
    - isPublic
    - groupIds[]
    - likesCount
    - commentsCount
    - createdAt
    
groups/
  {groupId}/
    - name
    - description
    - memberIds[]
    - createdBy
    - inviteCode
    
likes/
  {likeId}/
    - userId
    - photoId
    
comments/
  {commentId}/
    - photoId
    - userId
    - text
    - createdAt
```

## Dépannage

### Erreur "google-services.json not found"
- Vérifiez que le fichier est dans `app/google-services.json`
- Synchronisez Gradle

### Erreur d'authentification
- Vérifiez que Email/Password est activé dans Firebase Console
- Vérifiez le SHA-1 de votre application si vous utilisez Google Sign-In

### Erreur de permission Firestore
- Vérifiez que vous êtes en "Mode test" ou que les règles sont correctement configurées
- Les règles de test expirent après 30 jours

### Photos ne s'uploadent pas
- Vérifiez la configuration Cloudinary dans `local.properties` :
  - `CLOUDINARY_CLOUD_NAME`
  - `CLOUDINARY_UPLOAD_PRESET`
- Vérifiez que le preset Cloudinary est en mode **Unsigned**
- Vérifiez la taille des images (max 10MB)
- Vérifiez les permissions de l'application (caméra, stockage)
- Si vous voyez "Object does not exist at Location", vérifiez le bucket Storage configuré dans Firebase et les règles de lecture sur `photos/*` et `thumbnails/*`
