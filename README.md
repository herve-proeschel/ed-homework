# ed-homework

Application React autonome (SPA 100 % client-side) construite avec **Vite** et intégrée dans une application Android native pour le déploiement standard. GitHub Pages publie une page statique permettant de télécharger l'APK ; il ne publie plus la SPA web.

Elle permet de se connecter à la plateforme **ÉcoleDirecte** (compte parent ou élève), de gérer la validation 2FA, de choisir un profil élève, de consulter les devoirs, l'emploi du temps, les notes et les messages reçus, puis d'imprimer les devoirs et l'emploi du temps ou de les exporter au format papier ou PDF.

---

## Fonctionnalités

* **Authentification ÉcoleDirecte :** l'application Android native contacte directement l'API privée (`/v3/login.awp`) depuis le téléphone, avec prise en charge du flux de validation de sécurité (MFA / 2FA et QCM).
* **Persistance de session locale :** Sauvegarde de l'état de session dans `sessionStorage` pour éviter de se réauthentifier à chaque ouverture. L'identifiant et la validation 2FA mémorisée sont conservés séparément dans `localStorage`.
* **Support multi-profils (Comptes Famille & Élèves) :**
  * Extraction des profils depuis les comptes directs ou les profils famille.
  * Sélecteur d'élève avec affichage du nom et de la photo lorsque ces données sont fournies par ÉcoleDirecte.
* **Consultation du cahier de texte :**
  * Récupération des devoirs des dates futures, avec progression affichée pendant la collecte.
  * Chaque glissement vers le bas dans la vue récupère une semaine supplémentaire vers le passé.
  * Filtre par matière avec récupération à la demande des devoirs des 30 derniers jours.
  * Décodage automatique du descriptif des devoirs (données Base64 + assainissement HTML).
  * Affichage des documents associés aux consignes et au contenu de séance via le client réseau natif Android.
  * Statut d'avancement (fait / à faire).
* **Consultation de l'emploi du temps :**
  * Navigation directe vers les devoirs, l'emploi du temps et les notes depuis le menu d'options, ou bascule entre les vues en cliquant sur le titre (hors messages).
  * Téléchargement de la semaine courante, puis de la semaine suivante au défilement.
  * Affichage vertical par jour dans l'application, sans échelle horaire répétitive.
* **Consultation des notes :**
  * Une boîte « Moyenne générale » puis une boîte par matière ayant des notes, avec la moyenne de l'élève comparée à celle de la classe et l'écart entre les deux.
  * Les moyennes par matière sont classées de la note la plus récemment mise à jour à la plus ancienne.
  * Liste des notes reçues par matière (date, devoir, valeur, coefficient, moyenne de classe du devoir). Les notes d'une sous-matière (Oral, Écrit) sont rattachées à la matière parente.
  * Indicateur de tendance (▲ hausse, ▬ stable, ▼ baisse) : la moyenne avec et sans les notes de la date la plus récente est comparée, avec un seuil de 0,25 point.
  * Rappel de la moyenne de la période précédente (semestre ou trimestre) lorsqu'elle existe, et onglets pour changer de période.
  * Les moyennes sont recalculées à partir des notes (ramenées sur 20 et pondérées par leur coefficient ; la moyenne générale est pondérée par les coefficients des matières), car les moyennes et le rang renvoyés par l'API peuvent être en retard ou incohérents. Le rang n'est pas affiché.
  * Pas d'impression pour cette vue.
* **Messages reçus (« Mes Messages ») :**
  * Lien en tête du menu, au-dessus de la sélection des élèves.
  * Liste des messages reçus (100 maximum, du plus récent au plus ancien) au style Material Design : avatar avec l'initiale de l'expéditeur, expéditeur, objet, date, et trombone lorsqu'une pièce jointe existe. Les messages non lus sont en gras.
  * Bouton loupe pour filtrer les messages : une zone de recherche s'ouvre et la liste est filtrée côté ÉcoleDirecte (paramètre `query`) après une courte pause de saisie.
  * Un clic déplie la carte avec une animation et charge le contenu du message, mis en cache pour la session.
  * Les pièces jointes sont affichées sous forme de puces et se téléchargent via le client réseau natif Android.
  * Pas d'impression pour cette vue.
* **Export & Impression PDF instantanés :**
  * Bouton dédié pour imprimer les devoirs ou l'emploi du temps téléchargé.
  * L'emploi du temps est imprimé semaine par semaine, du lundi au vendredi.
  * Feuille de style optimisée `@media print` avec pagination automatique A4, masquant les éléments d'interface parasites.
  * Déclenchement via `window.print()` vers une imprimante physique ou la sortie PDF native du navigateur.
* **Application Android autonome :** l'interface est embarquée dans l'APK. Les appels à l'API et les données privées restent toujours récupérés sur le réseau.

---

## Captures Google Play — format téléphone

Captures portrait au format 1080 × 2160, réalisées dans l'interface mobile de l'application. Les exemples utilisent uniquement des données fictives : aucun identifiant, nom ou renseignement personnel n'est affiché.

<p align="center">
  <img src="./screenshots/play-store/connection.png" alt="Écran de connexion" width="180">
  <img src="./screenshots/play-store/devoirs.png" alt="Cahier de texte avec des devoirs fictifs" width="180">
  <br>
  <img src="./screenshots/play-store/emploi-du-temps.png" alt="Emploi du temps avec des cours fictifs" width="180">
  <img src="./screenshots/play-store/notes.png" alt="Notes et moyennes fictives" width="180">
</p>

---

## Architecture & Contraintes Techniques

### 1. Déploiement Android et page de téléchargement

L'APK Android standard embarque l'interface et contacte directement l'API depuis le téléphone par un client natif. Il ne dépend d'aucun backend du projet. Il nécessite Android 6.0 (API 23) ou une version ultérieure et une connexion Internet. La connexion à l'API privée et la double authentification dépendent toujours de l'accès réseau de l'appareil ; les conditions d'accès d'ÉcoleDirecte doivent être respectées.

Le module Gradle `:app` est le module Android standard ; il utilise les sources natives de `android/native` et construit automatiquement l'interface web en mode `android`. Le build de débogage utilise l'identifiant `eu.proeschel.ed.homework.debug`, ce qui permet de l'installer à côté d'une version de production.

Le thème Android conserve les barres d'état et de navigation visibles sur les appareils récents. Il utilise l'opt-out edge-to-edge disponible pour les applications ciblant le SDK 35 et applique aussi les insets de fenêtre à la WebView, afin que le contenu ne passe pas sous la caméra ou les barres système.

Le workflow GitHub Actions `github-pages.yml` construit l'APK de débogage et publie uniquement une page statique contenant le lien de téléchargement. La page ne contacte pas ÉcoleDirecte et aucune donnée de session n'y transite.

Les appels ÉcoleDirecte sont limités à des routes prédéfinies en HTTPS, sans journalisation des identifiants ; les documents téléchargés sont limités à 20 Mio et enregistrés à l'emplacement choisi dans Android. L'impression utilise la boîte de dialogue Android.

### Mise à jour depuis GitHub Pages

L'APK vérifie `update.json` sur `https://devoirs.ed.proeschel.eu/` au démarrage. Le résultat est visible sous forme de notification Android : l'application indique si elle est à jour, si une vérification n'a pas pu aboutir ou si une nouvelle version est disponible. La version installée et le bouton **Vérifier les mises à jour** sont également disponibles dans **Menu > À propos**.

Lorsqu'une version plus récente est publiée, l'application propose de la télécharger. Une notification confirme ensuite la fin du téléchargement et l'installateur Android s'ouvre ; il faut confirmer l'installation dans cette fenêtre. Après le retour dans l'application, une notification indique si la nouvelle version a bien été installée. Android demande toujours une confirmation pour une application installée hors du Play Store ; une installation silencieuse n'est pas autorisée pour une application ordinaire.

Pour que l'installation remplace l'APK existant au lieu d'échouer avec une erreur de signature, toutes les versions doivent utiliser le même certificat. Le workflow accepte une clé persistante via les secrets GitHub suivants :

* `ANDROID_KEYSTORE_BASE64` : fichier keystore encodé en Base64 ;
* `ANDROID_KEYSTORE_PASSWORD` : mot de passe du keystore ;
* `ANDROID_KEY_ALIAS` : alias de la clé ;
* `ANDROID_KEY_PASSWORD` : mot de passe de la clé.

Générez une clé une seule fois, conservez le fichier hors du dépôt, puis ajoutez ces quatre valeurs dans **Settings > Secrets and variables > Actions** du dépôt. Sous PowerShell, l'encodage Base64 peut être obtenu ainsi :

```powershell
keytool -genkeypair -v -keystore ed-homework-release.keystore -alias ed-homework `
  -keyalg RSA -keysize 2048 -validity 10000
$bytes = [IO.File]::ReadAllBytes('.\ed-homework-release.keystore')
[Convert]::ToBase64String($bytes) | Set-Clipboard
```

Le numéro `versionCode` publié est le numéro d'exécution GitHub Actions, donc il augmente automatiquement pour chaque build du workflow. Le workflow refuse désormais de publier un APK si la signature persistante n'est pas configurée ; cela évite de distribuer une version que les installations précédentes ne pourraient pas remplacer. Après avoir configuré la clé, désinstallez et réinstallez une seule fois l'ancien APK s'il a été signé avec une autre clé (notamment les versions déjà publiées avec une clé de débogage GitHub éphémère). Les installations suivantes conservent les données locales de la WebView et se font par-dessus l'application existante.

Si une notification indique qu'une mise à jour est disponible mais qu'Android affiche ensuite **Application non installée**, l'APK actuellement installé a probablement été signé avec une autre clé. Configurez les quatre secrets de signature persistante, désinstallez l'ancienne APK, puis installez une fois la nouvelle APK publiée. La détection des mises à jour fonctionnera ensuite normalement ; sans ces secrets, chaque runner GitHub peut signer l'APK avec une clé différente et Android refuse le remplacement.

### Google Password Manager et reconnexion

Le formulaire de connexion utilise les attributs Android/WebView `username` et `current-password`, et l'APK autorise explicitement l'Autofill Android. Google Password Manager peut donc proposer les identifiants enregistrés et les enregistrer après une connexion réussie. Le mot de passe n'est ni copié dans le code Java ni sauvegardé dans le stockage de l'application.

Sur le téléphone, vérifiez que **Google** est sélectionné comme service de remplissage automatique dans **Paramètres > Système > Langues et saisie > Service de remplissage automatique** (le chemin peut varier selon le constructeur). Lors de la première connexion, acceptez l'enregistrement proposé par Google Password Manager. Si la session ÉcoleDirecte expire, l'application peut toujours demander une action de reconnexion ; le gestionnaire remplit alors le mot de passe, mais ne peut pas empêcher l'expiration du token de session.

### 2. Format des requêtes ÉcoleDirecte

Les requêtes vers l'API sont émises en `POST` avec le payload sérialisé au format form-urlencoded : `data={"identifiant":"...","motdepasse":"..."}`.
* Les requêtes authentifiées véhiculent l'en-tête `X-Token`.
* Les messages utilisent `POST /v3/eleves/{eleveId}/messages.awp?verbe=get&typeRecuperation=received&...` pour la liste et `POST /v3/eleves/{eleveId}/messages/{messageId}.awp?verbe=get&mode=destinataire` pour le détail. Les pièces jointes se téléchargent avec `GET /v3/telechargement.awp` (`leTypeDeFichier=PIECE_JOINTE`).
* L'emploi du temps utilise `POST /v3/E/{eleveId}/emploidutemps.awp?verbe=get` avec `dateDebut`, `dateFin` et `avecTrous: false`.

---

## Installation, tests et développement local

### Prérequis
* Node.js (>= 18)
* npm ou pnpm

### Construire et installer l'APK Android

Avec le SDK Android et un JDK 17 ou ultérieur configurés :

```powershell
# Depuis la racine du projet
npm run android:debug
```

Le résultat est `android/native/build/outputs/apk/debug/app-debug.apk`. Si un téléphone est connecté avec le débogage USB autorisé, installez-le directement avec :

```powershell
npm run android:install
```

Sinon, copiez l'APK dans le dossier Téléchargements du téléphone et ouvrez-le depuis le gestionnaire de fichiers. Android peut demander d'autoriser l'installation depuis cette source.

Pour générer l'APK de production non signé :

```powershell
npm run android:release
```

Le fichier généré est `android/native/build/outputs/apk/release/app-release-unsigned.apk`. Une signature de production est nécessaire avant une distribution à d'autres utilisateurs.

Pour tester une mise à jour locale, construisez et installez la même variante avec le même keystore :

```powershell
npm run android:debug
npm run android:install
```

La commande `android:install` utilise ADB et remplace l'APK sans supprimer ses données lorsque le certificat et le `versionCode` sont compatibles.

### Tester dans un émulateur Android

Le projet fournit des commandes qui utilisent directement les exécutables du SDK
Android, même s'ils ne sont pas dans le `PATH` Windows. Android Studio doit être
installé avec au moins un AVD démarré ou disponible. Le SDK est recherché dans
`ANDROID_SDK_ROOT`, puis `ANDROID_HOME`, puis dans
`%LOCALAPPDATA%\Android\Sdk` sous Windows.

```powershell
# Afficher les appareils virtuels disponibles
npm run android:emulator:list

# Lancer le premier AVD, ou choisir explicitement un nom
npm run android:emulator:start
npm run android:emulator:start -- Pixel_3a_API_30_x86

# Construire, puis installer l'APK et lancer l'application dans l'emulateur
npm run android:debug
npm run android:emulator:install
```

La commande d'installation attend que l'émulateur ait terminé son démarrage,
installe l'APK de débogage dans `android/native/build/outputs/apk/debug`,
puis ouvre `MainActivity`. Le build Android cible ES2019 afin de rester
compatible avec les WebView plus anciennes incluses dans certains AVD.

### Lancement

```bash
# Installation des dépendances
npm install

# Démarrage du serveur de développement
npm run dev

# Vérifications du code
npm run lint
npm test

# Build local optionnel de la SPA web
npm run build

# Prévisualisation locale de la SPA web
npm run preview
```

Les commandes `npm run build` et `npm run preview` servent uniquement au développement local de la SPA web. Elles nécessitent `VITE_PROXY_BASE_URL`, disponible dans `.env.example`, si la connexion ÉcoleDirecte est utilisée dans le navigateur. La SPA web n'est plus publiée par GitHub Pages.

### Publier l'APK sur GitHub Pages

Le workflow GitHub Actions **Publish Android APK to GitHub Pages** se déclenche sur `main` ou `master` et peut également être lancé manuellement. Il :

1. installe les dépendances JavaScript ;
2. installe le SDK Android requis ;
3. exécute les tests et le lint ;
4. construit l'APK Android de débogage ;
5. publie `cahier-de-texte.apk` et `update.json` sur la page statique.

Le job utilise une image Ubuntu 24.04 stable, Java 17 et les command-line tools Android 12.0 présents sur cette image. La page ne contacte pas ÉcoleDirecte et aucun secret de fournisseur externe n'est nécessaire pour relayer les requêtes. Les secrets de signature décrits ci-dessus sont nécessaires pour remplacer automatiquement une installation existante. Le déploiement utilise uniquement l'environnement GitHub Pages et les permissions `pages: write` et `id-token: write`.

## Stockage et sécurité

* Sur le web, `sessionStorage.ed_session` contient le token actif, le token 2FA, GTK, les cookies réduits, l'élève sélectionné, la liste des élèves et le nom affiché.
* Sur le web, `localStorage.ed_user` contient uniquement l'identifiant utilisé pour préremplir le formulaire.
* Sur le web, `localStorage.ed_fa` contient la réponse de validation 2FA mémorisée.
* Le mot de passe reste uniquement dans l'état React pendant la session et n'est pas écrit dans le stockage local.

Dans l'APK Android, ces données restent dans le stockage local de la WebView et les jetons transitent seulement par le client natif en mémoire. La déconnexion et l'expiration de session suppriment les données de session locales. Les appels API et les réponses privées ne sont pas mis en cache par le client natif.

## Confidentialité des données (Data privacy)

Aucune donnée de l'utilisateur n'est stockée par un serveur applicatif de ce projet. Les identifiants, tokens, cookies de session, profils élèves et devoirs restent dans la mémoire de l'interface ou dans le stockage local du navigateur ou de la WebView Android, selon la cible.

L'APK Android contacte directement ÉcoleDirecte depuis l'appareil ; aucun serveur applicatif de ce projet ne reçoit ou ne stocke les identifiants, les tokens ou les données de session. Les données privées restent dans la WebView Android et dans la mémoire du client natif.

## Limites connues

Le client natif Android ne journalise pas les identifiants, les tokens, les cookies ni les corps de requête. Les routes API sont limitées à celles utilisées par l'application et les documents téléchargés sont limités à 20 Mio.

La page GitHub Pages ne contient aucune donnée utilisateur et ne fait qu'héberger l'APK de débogage publié par le workflow. Pour Android, signer l'APK release avant distribution. Ne jamais ajouter de secret ou de cookie dans une variable publique du frontend.