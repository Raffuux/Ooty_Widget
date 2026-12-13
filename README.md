# Routine sommeil

App Android avec un widget d'écran d'accueil pour la routine du soir : l'étape en cours,
le temps avant le coucher, un bouton « ✓ Fait » et un bouton « Je déborde » (mode minimum de 10 min).
Une notification arrive à l'heure de chaque étape.

- **Installer** : sur le téléphone, télécharge `ooty-widget.apk` depuis la release
  [latest](../../releases/latest), ouvre-le et autorise l'installation (ça remplace l'ancienne app Programme Ooty).
  Ensuite, appui long sur l'écran d'accueil → Widgets → Routine sommeil.
- **Changer les étapes** : `app/src/main/java/fr/rafu/ooty/Routine.kt` et la même liste dans
  `app/src/main/assets/index.html`, puis commit et push. GitHub Actions recompile l'APK à chaque push sur `main`.
