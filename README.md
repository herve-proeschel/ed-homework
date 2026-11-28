# ed-homework

Application React autonome (SPA 100 % client-side) construite avec **Vite**, installable comme PWA sur le web et intégrée dans une application Android native pour le déploiement mobile standard. La version web peut être déployée sur un hébergement statique comme **GitHub Pages**.

Elle permet de se connecter à la plateforme **ÉcoleDirecte** (compte parent ou élève), de gérer la validation 2FA, de choisir un profil élève, de consulter les devoirs, l'emploi du temps, les notes et les messages reçus, puis d'imprimer les devoirs et l'emploi du temps ou de les exporter au format papier ou PDF.

---

## Fonctionnalités

* **Authentification ÉcoleDirecte :** l'application Android native contacte directement l'API privée (`/v3/login.awp`) depuis le téléphone, avec prise en charge du flux de validation de sécurité (MFA / 2FA et QCM). La version web conserve le relais Cloudflare pour le navigateur.
* **Persistance de session locale :** Sauvegarde de l'état de session dans `sessionStorage` pour éviter de se réauthentifier à chaque ouverture. L'identifiant et la validation 2FA mémorisée sont conservés séparément dans `localStorage`.
* **Support multi-profils (Comptes Famille & Élèves) :**
  * Extraction des profils depuis les comptes directs ou les profils famille.
  * Sélecteur d'élève avec affichage du nom et de la photo lorsque ces données sont fournies par ÉcoleDirecte.
* **Consultation du cahier de texte :**
  * Récupération des devoirs des dates futures, avec progression affichée pendant la collecte.
  * Chaque glissement vers le bas dans la vue récupère une semaine supplémentaire vers le passé.
  * Filtre par matière avec récupération à la demande des devoirs des 30 derniers jours.
  * Décodage automatique du descriptif des devoirs (données Base64 + assainissement HTML).
  * Affichage des documents associés aux consignes et au contenu de séance via le transport disponible (natif Android ou relais web).
  * Statut d'avancement (fait / à faire).
* **Consultation de l'emploi du temps :**
  * Navigation directe vers les devoirs, l'emploi du temps et les notes depuis le menu d'options, ou bascule entre les vues en cliquant sur le titre (hors messages).
  * Téléchargement de la semaine courante, puis de la semaine suivante au défilement.
  * Affichage vertical par jour dans l'application, sans échelle horaire répétitive.
* **Consultation des notes :**
  * Une boîte « Moyenne générale » puis une boîte par matière ayant des notes, avec la moyenne de l'élève comparée à celle de la classe et l'écart entre les deux.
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
  * Les pièces jointes sont affichées sous forme de puces et se téléchargent via le transport réseau de la cible (client natif Android ou relais web).
  * Pas d'impression pour cette vue.
* **Export & Impression PDF instantanés :**
  * Bouton dédié pour imprimer les devoirs ou l'emploi du temps téléchargé.
  * L'emploi du temps est imprimé semaine par semaine, du lundi au vendredi.
  * Feuille de style optimisée `@media print` avec pagination automatique A4, masquant les éléments d'interface parasites.
  * Déclenchement via `window.print()` vers une imprimante physique ou la sortie PDF native du navigateur.
* **PWA hors ligne partielle :** Le shell et les assets générés sont précachés par un service worker en production. Les appels à l'API et les données privées restent toujours récupérés sur le réseau.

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

### 1. Déploiements et transports réseau

Le projet possède deux cibles :

| Cible | Commande principale | Transport vers ÉcoleDirecte |
| --- | --- | --- |
| Android standard | `npm run android:debug` | Client réseau natif dans l'APK, sans Worker |
| Web/PWA | `npm run build` | Worker Cloudflare défini par `VITE_PROXY_BASE_URL` |

#### Version web : relais Cloudflare et CORS

L'API privée d'ÉcoleDirecte ne permet pas les appels directs depuis le navigateur. La version web utilise le Worker défini par la variable d'environnement `VITE_PROXY_BASE_URL` :

```text
https://ed-cors-proxy.herve-proeschel.workers.dev
```

Le Worker relaie les requêtes vers `https://api.ecoledirecte.com`, ajoute les en-têtes attendus par ÉcoleDirecte et expose au navigateur les en-têtes de session (`X-Token`, `2fa-token`, `x-all-cookies`). Il répond également aux préflights `OPTIONS`.

Il n'y a actuellement **aucun proxy Vite local** ni backend exécuté avec le frontend web : le même Worker est utilisé en développement et en production web.

#### Version Android standard sans Worker

L'APK Android standard embarque l'interface et contacte directement l'API depuis le téléphone par un client natif. Il ne dépend pas du Worker Cloudflare. Il nécessite Android 6.0 (API 23) ou une version ultérieure et une connexion Internet. La connexion à l'API privée et la double authentification dépendent toujours de l'accès réseau de l'appareil ; les conditions d'accès d'ÉcoleDirecte doivent être respectées.

Le module Gradle `:app` est le module Android standard ; il utilise les sources natives de `android/native` et construit automatiquement l'interface web en mode `android`. Le build de débogage utilise l'identifiant `eu.proeschel.ed.homework.debug`, ce qui permet de l'installer à côté d'une version de production.

Les appels ÉcoleDirecte sont limités à des routes prédéfinies en HTTPS, sans journalisation des identifiants ; les documents téléchargés sont limités à 20 Mio et enregistrés à l'emplacement choisi dans Android. L'impression utilise la boîte de dialogue Android. Cette version ne fournit ni mises à jour automatiques ni service worker.

### 2. Format des requêtes ÉcoleDirecte

Les deux cibles utilisent le même format d'API :

```powershell
cd android
.\gradlew.bat :app:assembleDebug
```

Le résultat est `android/native/build/outputs/apk/debug/app-debug.apk`. Il utilise l'icône Cahier de Texte et conserve le nom produit de l'application ; le suffixe `-debug` n'est présent que dans la version Android interne.

Si un téléphone est connecté avec le débogage USB autorisé, l'installation peut être faite directement depuis le projet :

```powershell
npm run android:install
```

Sinon, copiez l'APK sur le téléphone, ouvrez-le depuis le gestionnaire de fichiers et autorisez, si Android le demande, l'installation depuis cette source. Le système peut avertir que l'application n'a pas été installée depuis le Play Store.

Pour produire l'APK de production non signé :

```powershell
npm run android:release
```

Le fichier généré est `android/native/build/outputs/apk/release/app-release-unsigned.apk`. Une signature de production est nécessaire avant une distribution à d'autres utilisateurs.

* Les requêtes vers l'API sont émises en `POST` avec le payload sérialisé au format form-urlencoded : `data={"identifiant":"...","motdepasse":"..."}`.
* Les requêtes authentifiées véhiculent l'en-tête `X-Token`.
* Les messages utilisent `POST /v3/eleves/{eleveId}/messages.awp?verbe=get&typeRecuperation=received&...` pour la liste et `POST /v3/eleves/{eleveId}/messages/{messageId}.awp?verbe=get&mode=destinataire` pour le détail. Les pièces jointes se téléchargent avec `GET /v3/telechargement.awp` (`leTypeDeFichier=PIECE_JOINTE`).
* L'emploi du temps utilise `POST /v3/E/{eleveId}/emploidutemps.awp?verbe=get` avec `dateDebut`, `dateFin` et `avecTrous: false`.

---

## Installation, tests et développement local

### Prérequis
* Node.js (>= 18)
* npm ou pnpm

### Lancement

```bash
# Installation des dépendances
npm install

# Démarrage du serveur de développement
npm run dev

# Vérifications
npm run lint
npm test
npm run build

# Prévisualisation du build de production
npm run preview
```

Le build accepte `VITE_BASE_URL` pour définir le chemin de base d'un déploiement statique. Sans cette variable, la base est `/`. Il nécessite aussi `VITE_PROXY_BASE_URL`, disponible dans `.env.example` pour le développement local. Le plugin `vite-plugin-pwa` génère `dist/sw.js` et `dist/manifest.webmanifest`, précache les fichiers statiques présents dans `dist` et traite les requêtes GET/POST vers le proxy en `NetworkOnly` : aucune donnée de session ou réponse ÉcoleDirecte n'est mise en cache.

### Déployer le proxy Cloudflare pour la version web

Le Worker défini dans `cloudflare.js` est déployé par le workflow GitHub Actions **Deploy Cloudflare Worker**. Le workflow se déclenche automatiquement sur `main` ou `master` lorsqu'un push modifie `cloudflare.js`, `wrangler.toml` ou le workflow lui-même. Il reste également lançable manuellement.

Dans les paramètres du dépôt GitHub, créez l'environnement `cloudflare-production`, activez une approbation obligatoire pour cet environnement, puis ajoutez ces secrets d'environnement :

* `CLOUDFLARE_API_TOKEN` : un token API Cloudflare limité au compte et au service Workers `ed-cors-proxy`, avec la permission `Workers Scripts: Edit`.
* `CLOUDFLARE_ACCOUNT_ID` : l'identifiant du compte Cloudflare `xxx`.
* `CLOUDFLARE_WORKER_NAME` : le nom du Worker Cloudflare à publier.

Pour un déploiement manuel, ouvrez **Actions > Deploy Cloudflare Worker > Run workflow**. GitHub demandera l'approbation de l'environnement avant d'utiliser les secrets.

Ajoutez également les secrets d'environnement `ALLOWED_ORIGINS` et `CLOUDFLARE_WORKER_NAME`. Par exemple, `ALLOWED_ORIGINS` peut contenir `https://herve-proeschel.github.io,http://localhost:5173,http://127.0.0.1:5173` et `CLOUDFLARE_WORKER_NAME` peut contenir `ed-cors-proxy`. Le workflow injecte directement ces secrets dans la commande Wrangler; le nom du Worker et les origines autorisées ne sont pas codés dans le dépôt.

Pour le workflow GitHub Pages, ajoutez également le secret d'environnement `VITE_PROXY_BASE_URL` contenant l'URL publique du Worker dans `cloudflare-production`. Le job de build GitHub Pages utilise cet environnement pour accéder au secret. Comme cette valeur est utilisée par le navigateur, Vite l'intègre au JavaScript généré : elle ne doit donc pas contenir un secret réel.

Le worker n'autorise que les routes et méthodes utilisées par l'application, notamment le téléchargement GET des documents `FICHIER_CDT` et des pièces jointes `PIECE_JOINTE`, limite les corps à 64 KiB et annule les appels amont après 10 secondes. Les tentatives de connexion et les réponses 2FA sont limitées à 5 par minute et par adresse IP. Pour un rate limiting distribué entre les instances Cloudflare, configurer les bindings `LOGIN_RATE_LIMITER` et `TWO_FA_RATE_LIMITER`; sans ces bindings, un limiteur mémoire local fournit un filet de sécurité non distribué.

Dans `wrangler.toml`, déclarez les deux bindings avec des `namespace_id` distincts :

```toml
[[ratelimits]]
name = "LOGIN_RATE_LIMITER"
namespace_id = "1001"
simple = { limit = 5, period = 60 }

[[ratelimits]]
name = "TWO_FA_RATE_LIMITER"
namespace_id = "1002"
simple = { limit = 5, period = 60 }
```

Les deux bindings limitent les connexions et les validations 2FA à 5 tentatives par minute et par adresse IP. Déployez ensuite le Worker avec `npx wrangler deploy`.

## Stockage et sécurité

* Sur le web, `sessionStorage.ed_session` contient le token actif, le token 2FA, GTK, les cookies réduits, l'élève sélectionné, la liste des élèves et le nom affiché.
* Sur le web, `localStorage.ed_user` contient uniquement l'identifiant utilisé pour préremplir le formulaire.
* Sur le web, `localStorage.ed_fa` contient la réponse de validation 2FA mémorisée.
* Le mot de passe reste uniquement dans l'état React pendant la session et n'est pas écrit dans le stockage local.

Dans l'APK Android, ces données restent dans le stockage local de la WebView et les jetons transitent seulement par le client natif en mémoire. Le Worker web ne contient pas de base de données et ne persiste pas la session. La déconnexion et l'expiration de session suppriment les données de session locales. Les appels API et les réponses privées ne sont pas mis en cache par le service worker.

## Confidentialité des données (Data privacy)

Aucune donnée de l'utilisateur n'est stockée par un serveur applicatif de ce projet. Les identifiants, tokens, cookies de session, profils élèves et devoirs restent dans la mémoire de l'interface ou dans le stockage local du navigateur ou de la WebView Android, selon la cible.

Pour la version web, le relais Cloudflare ne fait que transmettre les requêtes entre le navigateur et ÉcoleDirecte : il ne possède pas de base de données et ne persiste aucune donnée utilisateur. Les données privées ne sont pas mises en cache par l'application. Elles transitent néanmoins par ce relais et par les services d'ÉcoleDirecte nécessaires à l'authentification et à la récupération des devoirs. La version Android standard contacte directement ÉcoleDirecte depuis l'appareil.

## Limites connues

Le Worker web ne journalise aucun mot de passe, token, cookie ni corps de requête. Les erreurs renvoyées au navigateur sont génériques afin de ne pas divulguer le détail de l'amont. Le client natif Android ne journalise pas non plus les identifiants ni les jetons.

Pour la production web, vérifier que `ALLOWED_ORIGINS` contient l'origine exacte affichée par GitHub Pages et configurer les deux bindings de rate limiting dans Cloudflare. Pour Android, signer l'APK release avant distribution. Ne jamais ajouter de secret, de token Cloudflare ou de cookie dans une variable publique du frontend.