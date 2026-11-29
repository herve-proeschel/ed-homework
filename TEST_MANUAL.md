# Test Manual - Ask Gemini Feature

## Checklist de Vérification

### 1. Rendu du Bouton
- [ ] Le bouton Gemini (🔷) apparaît à côté de chaque matière dans la vue Devoirs
- [ ] L'icône est bien visible et de bonne taille
- [ ] Le bouton a un style cohérent avec le reste de l'app

### 2. Menu Déroulant
- [ ] Clicker sur le bouton affiche un menu
- [ ] Le menu affiche : "Ouvrir dans Gemini" et "Copier le prompt"
- [ ] Clicker à nouveau ferme le menu
- [ ] Le menu se positionne correctement (pas de débordement)

### 3. Génération du Prompt
- [ ] "Ouvrir dans Gemini" ouvre une nouvelle fenêtre
- [ ] La nouvelle fenêtre affiche Gemini avec un prompt pré-rempli
- [ ] Le prompt contient :
  - [ ] Le nom de la matière
  - [ ] Le niveau de l'élève
  - [ ] Le contenu du devoir
  - [ ] Les noms des fichiers attachés (s'il y en a)

### 4. Copie du Prompt
- [ ] "Copier le prompt" copie le texte complet du prompt
- [ ] Le texte peut être collé dans Google Docs ou un autre outil
- [ ] Le bouton change temporairement en "Copié!"
- [ ] Le prompt inclut les mêmes informations que lors de l'ouverture dans Gemini

### 5. Contenu du Prompt
Le prompt généré doit :
- [ ] Être en français
- [ ] Spécifier le niveau de l'élève
- [ ] Demander une structure précise (restitution, application, problèmes)
- [ ] Inclure une instruction pour la solution sur une page séparée
- [ ] Inclure un marqueur de page break (---PAGE_BREAK---)

### 6. Contenu du Devoir
- [ ] Le texte HTML est correctement converti en texte brut
- [ ] Les accents sont préservés (é, è, ê, à, ù, ç, etc.)
- [ ] Les caractères spéciaux sont gérés (°, %, µ, etc.)
- [ ] Les espaces excessifs sont normalisés

### 7. Niveau de l'Élève
Vérifier la détection du niveau pour différentes classes :
- [ ] 6e → "6e"
- [ ] 5e → "5e"
- [ ] 4e → "4e"
- [ ] 3e → "3e"
- [ ] Seconde → "Seconde"
- [ ] Première → "Première"
- [ ] Terminale → "Terminale"

### 8. Fichiers Attachés
- [ ] Si des fichiers sont attachés, leurs noms apparaissent dans le prompt
- [ ] Le format est : "Fichiers joints à considérer: fichier1.pdf, fichier2.docx"
- [ ] Les fichiers ne sont pas téléchargés ou inclus dans le prompt

### 9. Responsive Design
- [ ] Sur mobile : le bouton est cliquable facilement
- [ ] Sur mobile : le menu se affiche correctement sans débordement
- [ ] Sur tablette : tout est visible et accessible
- [ ] Sur desktop : le layout est optimal

### 10. Accessibilité
- [ ] Le bouton a un label ARIA : "Demander à Gemini de préparer un contrôle sur [matière]"
- [ ] Le bouton est accessible au clavier (Tab)
- [ ] Le bouton est cliquable à la souris

### 11. Performance
- [ ] L'interface ne ralentit pas
- [ ] Le clic sur le bouton est immédiat
- [ ] La génération du prompt est quasi-instantanée
- [ ] L'ouverture de Gemini ne crée pas de lag

### 12. Impression
- [ ] Générer un contrôle dans Gemini
- [ ] Copier la réponse dans Google Docs
- [ ] Aperçu avant impression
- [ ] Les solutions s'affichent sur une page séparée
- [ ] Le format Markdown est correctement rendu

### 13. Contenu du Contrôle Généré
Le contrôle doit contenir :
- [ ] Section "Questions de Restitution" avec 3-4 questions
- [ ] Section "Questions d'Application" avec 3-4 questions
- [ ] Section "Problèmes" avec 2-3 problèmes
- [ ] Section "SOLUTION" avec les réponses
- [ ] Numérotation claire des questions

### 14. Gestion d'Erreurs
- [ ] Si pas de contenu : le bouton apparaît mais est adapté
- [ ] Si fichier manquant : pas de crash, l'app fonctionne normalement
- [ ] Fermeture du menu lors du clic sur "Ouvrir" ou "Copier"

### 15. Données Sensibles
- [ ] Aucune donnée personnelle n'est passée à Gemini (pas d'ID, nom d'élève, etc.)
- [ ] Seules les données pédagogiques (contenu du devoir) sont incluses
- [ ] Les fichiers ne sont pas transmis, juste leurs noms

## Scénarios de Test Complets

### Scénario 1 : Devoir Simple
1. Ouvrir l'app et se connecter
2. Accéder à la vue Devoirs
3. Identifier un devoir avec contenu et documents
4. Cliquer le bouton Gemini
5. Sélectionner "Ouvrir dans Gemini"
6. Vérifier que Gemini s'ouvre avec un bon prompt
7. Laisser Gemini générer le contrôle
8. Vérifier que le contrôle suit la structure attendue

### Scénario 2 : Copie et Utilisation Externe
1. Cliquer le bouton Gemini sur un autre devoir
2. Sélectionner "Copier le prompt"
3. Ouvrir un éditeur de texte
4. Coller le prompt
5. Vérifier que le texte est complet et bien formaté
6. Copier le prompt et l'utiliser dans Claude, ChatGPT, etc.

### Scénario 3 : Impression
1. Générer un contrôle via Gemini
2. Copier dans Google Docs
3. Formater légèrement si nécessaire
4. Imprimer en PDF
5. Vérifier la pagination (solutions sur page 2)
6. Vérifier le recto-verso

### Scénario 4 : Niveaux Différents
1. Changer d'élève (si disponible)
2. Vérifier que le niveau se met à jour
3. Générer des contrôles pour différents niveaux
4. Vérifier que les prompts mentionnent les bons niveaux

## Résultats Attendus

✅ Le bouton Gemini s'affiche pour chaque devoir
✅ Le menu se déploie/replie correctement
✅ Le prompt est bien structuré et complet
✅ Gemini génère un contrôle de qualité
✅ La structure devoir est respectée (restitution → application → problèmes)
✅ Les solutions s'impriment sur page séparée
✅ Zéro erreur dans la console
✅ Performance optimale

## Rapports de Bugs

Si vous trouvez un problème :
1. Décrivez le comportement observé
2. Décrivez le comportement attendu
3. Fournissez les étapes pour reproduire
4. Incluez le navigateur et l'OS utilisés
5. Cochez les éléments de la checklist qui échouent
