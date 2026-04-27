# TravelShare - Application Android de Partage de Photos de Voyages

## 📱 Description

TravelShare est une application Android permettant de découvrir et partager des photos de voyages. L'application propose deux modes d'utilisation : anonyme et connecté.

### Fonctionnalités principales

#### Mode Anonyme
- Parcourir les photos publiques
- Rechercher via un écran dédié (texte + type de lieu)
- Voir les détails des photos (lieu, date, commentaires)
- Liker des photos (stockage local)
- Vue carte avec marqueurs

#### Mode Connecté
- Toutes les fonctionnalités du mode anonyme +
- Publier des photos avec géolocalisation
- Créer et rejoindre des groupes de voyage
- Commenter les photos
- Follow/Unfollow d'utilisateurs
- Notifications push
- Profil utilisateur personnalisé

## 🛠️ Technologies utilisées

- **Langage** : Java 11
- **Architecture** : MVVM (Model-View-ViewModel)
- **Backend** : Firebase
  - Authentication (Email/Password)
  - Firestore Database
  - Cloud Messaging (FCM)
- **Upload images** : Cloudinary (unsigned upload preset)
- **UI** : Material Design 3
- **Navigation** : Navigation Component
- **Images** : Glide
- **Cartes** : Google Maps API

## 📋 Prérequis

- Android Studio Hedgehog ou plus récent
- JDK 11
- Compte Firebase (gratuit)
- Compte Google Cloud Platform (pour Maps API)
- Appareil Android avec API 24+ (Android 7.0+) ou émulateur

## 🚀 Installation

### 1. Cloner le projet

```bash
git clone <url-du-repo>
cd TravelShare
```

### 2. Configuration Firebase

⚠️ **IMPORTANT** : Suivez le guide détaillé dans [FIREBASE_SETUP.md](FIREBASE_SETUP.md)

Résumé rapide :
1. Créer un projet Firebase
2. Ajouter une application Android avec le package `com.example.travelshare`
3. Télécharger et remplacer `app/google-services.json`
4. Activer Authentication, Firestore, Storage, et Cloud Messaging
5. Configurer les règles de sécurité
6. Configurer Cloudinary pour l’upload d’images (voir ci-dessous)

### 3. Configuration Google Maps

1. Créer une clé API Google Maps
2. Remplacer `YOUR_GOOGLE_MAPS_API_KEY` dans `AndroidManifest.xml`

### 4. Synchroniser et Builder

```bash
./gradlew clean build
```

### 5. Lancer l'application

Ouvrez le projet dans Android Studio et cliquez sur Run.

### 6. Configuration Cloudinary (upload photos)

Ajoutez ces valeurs dans `local.properties` :

```properties
CLOUDINARY_CLOUD_NAME=votre_cloud_name
CLOUDINARY_UPLOAD_PRESET=votre_preset_unsigned
```

Le preset Cloudinary doit être en mode **Unsigned**.

## 📁 Structure du projet

```
app/src/main/java/com/example/travelshare/
├── model/              # Entités de données (User, Photo, Group, Comment)
├── view/               # Activities et Fragments
│   ├── auth/          # Écrans d'authentification
│   ├── feed/          # Following, Discovery et Search (recherche dédiée)
│   ├── photo/         # Détails et publication de photos
│   ├── profile/       # Profil utilisateur (intégré à MainActivity)
│   ├── groups/        # Gestion des groupes
│   ├── search/        # Recherche et filtres
│   ├── notifications/ # Notifications
│   └── settings/      # Paramètres
├── viewmodel/          # ViewModels (logique métier)
├── repository/         # Couche d'accès aux données (Firebase)
└── utils/              # Classes utilitaires
```

## 🧪 Tests

### Tests unitaires
```bash
./gradlew test
```

### Tests instrumentés
```bash
./gradlew connectedAndroidTest
```

### Lint
```bash
./gradlew lint
```

## 📖 Documentation

- [Guide de configuration Firebase](FIREBASE_SETUP.md)
- [Instructions pour Copilot](.github/copilot-instructions.md)
- [Plan de développement](session-state/plan.md) *(voir avec l'équipe)*

## 🔐 Sécurité

- Ne jamais committer de clés API réelles
- Configurer correctement les règles Firestore et Storage
- Valider toutes les entrées utilisateur
- Compresser les images avant upload

## 👥 Équipe

- **Partie 1 (TravelShare)** : [Votre nom]
- **Partie 2 (TravelPath)** : [Nom du binôme]

## 📝 Phases de développement

- [x] Phase 0 : Configuration Firebase et structure MVVM
- [x] Phase 1 : Authentification
- [x] Phase 2 : Gestion des photos
- [x] Phase 3 : Flux de découverte
- [x] Phase 4 : Recherche et filtres
- [x] Phase 5 : Interactions sociales
- [x] Phase 6 : Groupes
- [x] Phase 7 : Profils utilisateurs
- [x] Phase 8 : Notifications
- [x] Phase 9 : Cartes et itinéraires
- [x] Phase 10 : Paramètres et optimisations
- [x] Phase 11 : Tests et débogage

## 🐛 Problèmes connus

Aucun pour le moment. Créez une issue si vous en trouvez un.

## 🧭 Navigation principale

La barre basse de `MainActivity` contient :
1. Following
2. Discovery
3. Add (publication)
4. Search
5. Profile

L’accès aux paramètres se fait depuis l’onglet **Profile**.

## 📄 Licence

Projet éducatif - Android 2026

## 🙏 Remerciements

Projet réalisé dans le cadre du cours Android 2026.
