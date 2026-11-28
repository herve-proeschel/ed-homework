# Architecture d'infrastructure

## 1. Périmètre et état actuel

`ed-homework` est une application React construite avec Vite et embarquée dans
une application Android native. Le mode de déploiement standard est l'APK
Android. GitHub Pages héberge uniquement une page statique de téléchargement
et l'APK publié ; aucun serveur applicatif du projet n'est exécuté par cette
page.

L'application Android contacte directement l'API privée d'ÉcoleDirecte depuis
le téléphone. Le client natif Java gère les cookies, les tokens, le parcours
2FA, les téléchargements de documents et l'impression.

## 2. Architecture implémentée

```mermaid
flowchart LR
    U[Utilisateur] --> A[Application Android]
    A -->|HTTPS| E[API ÉcoleDirecte<br/>api.ecoledirecte.com]
    A -.-> W[WebView locale<br/>interface embarquée]
    P[Page GitHub Pages] -->|Téléchargement APK| U
```

| Composant | Responsabilité actuelle |
| --- | --- |
| Interface React | Afficher la connexion, le parcours MFA, la sélection d'un élève, les devoirs et l'impression. |
| WebView Android | Afficher les assets web embarqués dans l'APK et conserver l'état local de l'interface. |
| `EdClient` | Maintenir les tokens et cookies nécessaires, construire les requêtes ÉcoleDirecte et décoder les réponses. |
| Transport natif | Envoyer les requêtes autorisées directement depuis Android et renvoyer les réponses au JavaScript. |
| `sessionStorage` | Conserver la session active, le profil sélectionné, la liste des élèves et le nom affiché. |
| `localStorage` | Conserver l'identifiant saisi et la validation FA retournée par le parcours 2FA. |
| GitHub Pages | Héberger la page statique, `update.json` et l'APK de débogage publié par GitHub Actions. |
| ÉcoleDirecte | Authentifier l'utilisateur et fournir les comptes, le cahier de texte et ses détails. |

La page GitHub Pages ne transmet aucune requête à ÉcoleDirecte. Les tokens,
cookies et identifiants restent sur l'appareil pendant l'utilisation de
l'application.

## 3. Flux applicatif

### 3.1 Initialisation et authentification

```mermaid
sequenceDiagram
    participant A as Application Android
    participant J as Pont JavaScript
    participant N as Client réseau natif
    participant E as API ÉcoleDirecte

    A->>A: Restaure la session locale si elle existe
    A->>J: GET /v3/login.awp?gtk=1
    J->>N: Requête autorisée
    N->>E: Relaye la requête GTK
    E-->>N: GTK, cookies et réponse
    N-->>J: Réponse et en-têtes de session
    J-->>A: Initialise le client
    A->>J: POST /v3/login.awp?data=...
    J->>N: Requête avec cookies et GTK
    N->>E: Identifiant et mot de passe
    E-->>N: Token ou code 250
    alt Validation 2FA requise
        A->>J: Question et réponse 2FA
        J->>N: POST /v3/connexion/doubleauth.awp
        N->>E: Validation 2FA
        E-->>N: Token 2FA
        N-->>J: Token 2FA
    end
    J-->>A: Token X-Token et données du compte
    A->>A: Sauvegarde de la session locale
```

`EdClient` utilise la version d'API configurée par l'application. Les requêtes
sont envoyées en `application/x-www-form-urlencoded` avec un champ `data`
contenant le JSON du payload. Les appels authentifiés transmettent `X-Token`;
le flux de connexion peut aussi transmettre `x-gtk`, `x-cookies` et
`2fa-token`.

Le transport natif n'autorise que les routes HTTPS prévues par l'application,
les méthodes `GET` et `POST`, les corps de 64 KiB maximum et les réponses de
20 Mio maximum. Les identifiants, cookies et tokens ne sont pas écrits dans
les logs.

### 3.2 Sélection et récupération des devoirs

Après la connexion, les profils élèves sont extraits de la réponse du compte.
`useEleveSelection` affiche `EleveModal` et conserve l'identifiant choisi.
`AppProvider` expose ensuite `selectedEleve`, `selectedEleveId`,
`downloadedData` et `downloadedDataByEleve` via `useAppContext`.

L'application appelle notamment :

```text
POST /v3/Eleves/{eleveId}/cahierdetexte.awp?verbe=get
POST /v3/Eleves/{eleveId}/cahierdetexte/{date}.awp?verbe=get
GET  /v3/telechargement.awp?verbe=get&fichierId=...&leTypeDeFichier=FICHIER_CDT
```

Les contenus encodés en Base64 sont décodés avant affichage. Les documents
sont téléchargés par le client natif puis enregistrés à l'emplacement choisi
dans Android. Les réponses signalant une session expirée déclenchent une
nouvelle authentification si le mot de passe est encore présent en mémoire ;
sinon la session locale est supprimée.

### 3.3 Impression

`HomeWorkView` rend les devoirs dans `#printView`. Dans Android, le bouton
d'impression utilise le pont natif et la boîte de dialogue d'impression du
système.

## 4. Stockage et sécurité

* `sessionStorage.ed_session` contient le token actif, le token 2FA, GTK, les
  cookies réduits, l'élève choisi, la liste des élèves et le nom affiché.
* `localStorage.ed_user` contient uniquement l'identifiant utilisé pour
  préremplir le formulaire.
* `localStorage.ed_fa` contient la réponse FA mémorisée par le parcours MFA.
* Le mot de passe reste uniquement dans l'état React pendant la session et
  n'est pas écrit dans le stockage local.

La déconnexion et l'expiration de session suppriment les données
d'authentification de `sessionStorage`. Les appels API et les réponses
privées ne sont pas mis en cache par le client natif.

## 5. Développement et déploiement

### Interface web locale

```powershell
npm install
npm run dev
npm run lint
npm test
npm run build
```

La SPA web peut être utilisée localement pour le développement. Si elle doit
appeler ÉcoleDirecte dans un navigateur, `VITE_PROXY_BASE_URL` doit être
fourni dans l'environnement local. Cette SPA n'est pas publiée par GitHub
Pages et n'est pas le mode de déploiement standard.

### Application Android

```powershell
npm run android:debug
npm run android:install
npm run android:release
```

Le build debug produit
`android/native/build/outputs/apk/debug/app-debug.apk`. Le build release
produit `android/native/build/outputs/apk/release/app-release-unsigned.apk`;
il doit être signé avant une distribution durable.

Au démarrage, l'activité native vérifie `https://devoirs.ed.proeschel.eu/update.json`.
Une version plus récente est téléchargée avec `DownloadManager`, puis
l'installateur Android est ouvert avec une confirmation utilisateur. Le résultat
de la vérification est affiché par une notification Android ; la version
installée et une vérification manuelle sont aussi accessibles depuis le menu
**À propos**. Après le retour depuis l'installateur, l'activité indique si la
version attendue est effectivement installée. Les APK doivent conserver le
même certificat et augmenter leur `versionCode`; le workflow utilise le numéro
d'exécution GitHub comme version.

Le formulaire de connexion expose les champs `username` et
`current-password` à l'Autofill Android. Après une authentification réussie,
le pont natif valide le contexte Autofill afin que Google Password Manager
puisse proposer d'enregistrer les identifiants ; aucun mot de passe n'est
persisté par le projet.

### GitHub Pages

Le workflow `.github/workflows/github-pages.yml` :

1. installe Node.js et Java 17 sur Ubuntu 24.04 ;
2. utilise les command-line tools Android 12.0 présents sur l'image et installe les plateformes requises ;
3. exécute les tests et le lint ;
4. construit l'APK Android debug avec Gradle ;
5. copie `pages/index.html`, `pages/app-icon.svg`, `update.json` et l'APK dans `site/` ;
6. publie `site/` avec GitHub Pages.

Les fichiers publiés sont `site/index.html`, `site/app-icon.svg`,
`site/cahier-de-texte.apk`, `site/update.json` et `site/.nojekyll`. Pour
permettre les mises à jour par-dessus une installation existante, la signature
persistante est fournie par les secrets GitHub `ANDROID_KEYSTORE_BASE64`,
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` et `ANDROID_KEY_PASSWORD`.
Le workflow refuse de publier si ces secrets ne sont pas configurés. Les APK
déjà installés avec une ancienne clé de débogage doivent être désinstallés une
fois avant l'installation de la première version signée avec la clé persistante.

## 6. Vérification avant publication

- [ ] `npm run lint` passe.
- [ ] `npm test` passe.
- [ ] `npm run android:debug` génère l'APK.
- [ ] L'APK s'installe sur un appareil Android 6.0 ou ultérieur.
- [ ] Les quatre secrets de signature persistante sont configurés dans GitHub.
- [ ] La connexion standard et le parcours MFA fonctionnent avec un compte de test.
- [ ] La sélection d'un élève, les devoirs, les documents et l'impression fonctionnent.
- [ ] La page GitHub Pages contient un lien vers `cahier-de-texte.apk`.
- [ ] `update.json` contient un `versionCode` supérieur à celui de l'APK installé.
- [ ] L'APK release est signé avant distribution.
