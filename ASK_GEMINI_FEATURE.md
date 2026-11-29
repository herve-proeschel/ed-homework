# Ask Gemini Feature - Génération de Contrôles

## Description

Cette fonctionnalité permet de générer automatiquement des contrôles (questionnaires) basés sur le contenu des devoirs, en utilisant l'IA Gemini de Google.

## Fonctionnalités

### Pour chaque devoir :
- **Bouton "Ask Gemini"** : Un icône Gemini apparaît à côté de chaque matière dans la vue Devoirs
- **Génération automatique** : Crée un contrôle adapté au niveau de l'élève
- **Format structuré** : Le contrôle suit toujours la structure suivante :
  1. **Questions de restitution** (3-4 questions) : Questions directes sur la leçon
  2. **Questions d'application** (3-4 questions) : Application des concepts
  3. **Problèmes** (2-3 problèmes) : Situations complexes

### Impression
- **Solutions séparées** : La section "SOLUTION" s'imprime toujours sur une feuille séparée
- **Recto-verso** : Format compatible avec l'impression recto-verso
- **Caractères spéciaux** : Gestion correcte des accents et caractères spéciaux

## Utilisation

### Via Gemini
1. Cliquez sur le bouton Gemini 🔷 à côté du nom de la matière
2. Sélectionnez "Ouvrir dans Gemini"
3. Cela ouvre Gemini avec un prompt pré-rempli contenant :
   - Le contenu de la leçon
   - Le niveau de l'élève
   - Les fichiers attachés (s'il y en a)
4. Gemini génère le contrôle
5. Copiez le résultat et collez-le dans Google Docs pour l'imprimer

### Via Copie du Prompt
1. Cliquez sur le bouton Gemini 🔷
2. Sélectionnez "Copier le prompt"
3. Le prompt est copié dans le presse-papiers
4. Ouvrez Gemini ou un autre outil IA et collez le prompt
5. Utilisez la réponse pour créer votre contrôle

## Contenu Passé à Gemini

Le prompt inclut :
- **Matière** : Ex. "Mathématiques", "Français"
- **Niveau de l'élève** : Ex. "6e", "1ère", "Terminale" (détecté automatiquement)
- **Contenu de la leçon** : Le texte du "À faire" ou "Contenu de séance"
- **Fichiers attachés** : Noms des fichiers PDF, images, etc.

## Détection du Niveau

Le niveau de l'élève est automatiquement détecté à partir des informations du profil :
- **Collège** : 6e, 5e, 4e, 3e
- **Lycée** : Seconde, Première, Terminale
- **Primaire** : CP, CE1, CE2, CM1, CM2
- **Fallback** : "collège" si non détecté

## Gestion des Caractères Spéciaux

- Les accents (é, è, ê, à, ù, etc.) sont préservés
- Les caractères HTML sont échappés correctement
- Les caractères spéciaux des domaines (°, %, µ, etc.) sont gérés

## Format de Sortie

Le contrôle généré par Gemini doit être au format Markdown :

```markdown
## Questions de Restitution

1. Question sur la leçon...
2. Question sur la leçon...
3. Question sur la leçon...

## Questions d'Application

1. Question d'application...
2. Question d'application...

## Problèmes

1. Problème complexe...
2. Problème complexe...

---PAGE_BREAK---

## SOLUTION

Réponses aux questions...
Solutions aux problèmes...
```

## Impression

Pour imprimer le contrôle :

1. Collez le contenu généré dans Google Docs
2. Utilisez "Fichier" → "Imprimer"
3. Les solutions s'impriment sur une feuille séparée
4. Compatible impression recto-verso

## Limitations Actuelles

- Gemini doit être ouvert manuellement (pas d'intégration directe API)
- La réponse doit être copiée/collée manuellement dans Google Docs
- Le prompt passe le contenu du devoir pour context, mais pas les fichiers attachés en tant que tels (Gemini n'accède pas aux fichiers, uniquement à leurs noms)

## Évolutions Futures

- Intégration API Gemini pour génération automatique
- Création automatique de Google Doc avec le contrôle
- Téléchargement direct du contrôle en PDF
- Options de personnalisation (nombre de questions, niveau de difficulté)
