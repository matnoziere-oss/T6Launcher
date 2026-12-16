# T6 Launcher – écran d'accueil « constructeur » pour Dynavin D9

Launcher Android léger (aucune bibliothèque externe) qui remplace le menu Dynavin
par un accueil façon OEM :

- **Photo de fond plein écran** (appui long sur la photo ou sur l'heure) avec des
  **cartes en verre dépoli** par-dessus : le flou est calculé une seule fois à partir de
  la photo (Android 11 ne sait pas flouter en direct), donc aucun ralentissement.
- **Colonne musique + caméras à gauche ou à droite** (⚙ › Côté des cartes), et
  « Bonne route / Transporter T6 · 2.0 TDI 150 DSG » (modifiables) du côté libre.
- **Dock en verre** en bas, avec un point de couleur sous l'onglet actif.
- **Sélecteur d'images intégré** : affiche directement les photos de la clé USB
  (badge « USB »). L'image est copiée dans le launcher, la clé peut être retirée ensuite.
- **Carte « En cours »** : titre, artiste, pochette, barre de progression,
  précédent / lecture-pause / suivant.
- **Boutons Caméra avant / Caméra arrière**.
- **Barre du bas** : Accueil, Média, Navigation, CarPlay, Téléphone, Radio, Applis, Réglages.
- **Appui long sur n'importe quel bouton** = choisir l'appli qu'il ouvre
  (par défaut, le launcher devine d'après le nom des applis : « Z-Link » pour CarPlay, etc.).
- Icône ⚙ en haut à droite : réglages du launcher (photo, textes, couleur d'accent,
  plein écran, accès musique, appli d'accueil par défaut).

L'interface est dessinée sur une base 1280 px de large puis mise à l'échelle de
l'écran réel : elle s'affiche pareil quelle que soit la résolution ou la densité
de l'autoradio.

---

## 1. Compiler l'APK

### Option A – Android Studio sur ton Mac (gratuit)

1. Télécharge Android Studio : https://developer.android.com/studio et installe-le
   (assistant par défaut : il installe aussi le SDK Android).
2. Dézippe ce projet, puis **File › Open** → choisis le dossier `T6Launcher`.
3. Attends la fin de la synchronisation Gradle (barre en bas, 5 à 10 min la première fois).
   S'il propose d'installer un SDK manquant ou d'accepter une licence : accepte.
   S'il propose de « mettre à jour le plugin Android Gradle » : tu peux refuser.
4. Menu **Build › Build App Bundle(s) / APK(s) › Build APK(s)**.
5. Clique sur **locate** dans la notification : le fichier est
   `app/build/outputs/apk/debug/app-debug.apk`.

En cas d'erreur, copie le message (onglet « Build ») et envoie-le à Claude.

### Option B – Claude compile pour toi

Dans claude.ai (navigateur) › Settings › Capabilities, autorise ces domaines :
`dl.google.com`, `maven.google.com`, `repo.maven.apache.org`, `plugins.gradle.org`.
Claude pourra alors compiler l'APK et te l'envoyer directement.

### Option C – GitHub Actions

Le dossier `.github/workflows` compile l'APK automatiquement si tu mets le projet
sur GitHub (onglet Actions › dernier build › « T6Launcher-apk »).

---

## 2. Installer sur le Dynavin

1. Copie `app-debug.apk` (et la photo de ton van) sur la clé USB.
2. Sur l'autoradio, ouvre un gestionnaire de fichiers (ou installe-en un depuis le Play Store,
   par ex. « Fichiers » de Google), va sur la clé, touche l'APK → **Installer**.
   Si Android bloque : autorise « sources inconnues » pour le gestionnaire de fichiers.
3. **Teste d'abord sans rien changer** : ouvre « T6 Launcher » depuis le menu Dynavin.

## 3. Le mettre comme écran d'accueil

Réglages du launcher (⚙) › **Écran d'accueil par défaut** › choisis **T6 Launcher**.
(Sinon : Paramètres Android › Applications › Applications par défaut › Appli d'accueil.)

Ensuite, teste : touche MENU de la façade, coupure du contact, redémarrage.

**Revenir à l'interface Dynavin** : même réglage, choisis **Menu**. Ou désinstalle l'appli.

## 4. Réglages au premier lancement

- **Musique** : ⚙ › Affichage de la musique › active « T6 Launcher ». Sans ça,
  la carte « En cours » ne peut pas lire ce qui joue.
- **Photo du van / fond d'écran** : mets tes photos (JPG ou PNG) sur une clé USB,
  branche-la, attends quelques secondes, puis :
  appui long sur la grande carte (photo du van) ou sur l'heure (fond d'écran).
  La 1re fois, autorise l'accès aux photos. Touche l'image voulue : c'est enregistré.
  Si la clé n'apparaît pas : bouton « Actualiser », ou « Autre sélecteur ».
  Pour enlever une image : ⚙ › Retirer.
- **Raccourcis** : si un bouton n'ouvre pas la bonne appli, appui long dessus › choisis.

---

## Limites (à savoir)

- **CarPlay** : le bouton ouvre l'appli Z-Link. Le CarPlay lui-même s'affiche
  dans Z-Link, comme aujourd'hui.
- **Carte musique pendant CarPlay** : elle n'affiche le morceau que si l'appli qui joue
  publie ses infos à Android. Z-Link ne le fait peut-être pas : à tester.
- **Caméras** : les boutons ouvrent l'appli caméra de Dynavin si elle existe en tant
  qu'appli. Si elle n'apparaît pas dans la liste (appui long), le bouton CAM physique
  reste la solution.
- **Touche MENU** de la façade : c'est Dynavin qui décide ce qu'elle ouvre.
  Si elle ouvre toujours l'ancien menu, la touche ⌂ / l'écran d'accueil d'Android
  ouvrira bien ce launcher.
- **Mises à jour firmware Dynavin** : elles peuvent remettre « Menu » comme
  appli d'accueil. Il suffit alors de refaire l'étape 3.
