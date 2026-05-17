# Notes de mise à jour — 2026-05-12

Heure: 2026-05-12T23:10:21+02:00

Résumé des changements appliqués ce soir :

- UI : barre de navigation inférieure rendue plus fine (hauteur 48dp, padding top/bottom 4dp).
- Icônes :
  - Notifications → icône "enveloppe outline" (res/drawable/ic_mail_outline_24.xml).
  - Messagerie → icône "avion papier / send outline" (res/drawable/ic_send_outline_24.xml).
- Fichiers modifiés / créés :
  - app/src/main/res/layout/activity_main.xml (taille bottomNavigation, toolbar navigation icon)
  - app/src/main/res/menu/menu_main.xml (action_messages icon)
  - app/src/main/res/drawable/ic_mail_outline_24.xml (nouveau)
  - app/src/main/res/drawable/ic_send_outline_24.xml (nouveau)

Messagerie & groupes :

- Vérifié : MessageRepository, ChatActivity, MessagesActivity et CreateGroupActivity existent dans le projet.
- Remarque : MessageRepository.getMessages() récupère actuellement les messages avec un ORDER BY createdAt ASC (du plus ancien au plus récent). Si vous préférez l'ordre inverse (du plus récent au plus ancien) dans une conversation, il faudra changer l'ordre en DESC et ajuster le scrolling (scrollToPosition(0) ou équivalent).
- Création de groupe : CreateGroupActivity et GroupRepository.createGroup() sont implémentés côté client et poussent un document Firestore.

Actions recommandées quand vous reprenez :
1. Lancer une build debug (`./gradlew assembleDebug`) et vérifier visuellement la barre et les icônes.
2. Tester l'ouverture d'une conversation et l'envoi de messages.
3. Tester la création de groupe depuis l'écran Messages (fab) → CreateGroupActivity.

Aucun autre README.md n'a été modifié ; ce CHANGES.md sert de mémo rapide pour la fin de session.

Bonne soirée — arrêtez-vous là pour ce soir.