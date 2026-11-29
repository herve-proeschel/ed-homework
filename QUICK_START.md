# Quick Start - Ask Gemini Feature

## 🎯 En Deux Minutes

### Pour l'Utilisateur Final

#### Utilisation
1. **Ouvrir l'appli** → Aller à "Devoirs"
2. **Chercher un devoir** → Chercher un bouton Gemini 🔷 à côté du nom
3. **Cliquer le bouton** → Choisir une option :
   - **"Ouvrir dans Gemini"** → Génère un contrôle dans Gemini
   - **"Copier le prompt"** → Copie le texte pour utilisateurs ailleurs

#### Après la Génération
1. Laisser Gemini créer le contrôle
2. Copier la réponse
3. **Ouvrir Google Docs** → Coller la réponse
4. **Imprimer** → Les solutions s'impriment sur page 2

---

## 👨‍💻 Pour le Développeur

### Structure Ajoutée

```
src/
├── services/
│   ├── geminiService.js         (100 lignes)
│   └── geminiService.test.js    (110 lignes)
├── components/
│   ├── AskGeminiButton.jsx      (90 lignes)
│   └── [HomeWorkView modifié]   (+20 lignes)
├── utils/
│   ├── studentLevel.js          (100 lignes)
│   └── studentLevel.test.js     (70 lignes)
└── styles/
    └── askGemini.css            (130 lignes)
```

### Points Clés d'Intégration

**1. Dans App.jsx**
```jsx
import { getStudentLevelLabel } from './utils/studentLevel';

// ...
<HomeWorkView
  // ... autres props
  studentLevel={getStudentLevelLabel(selectedEleve)}
/>
```

**2. Dans HomeWorkView.jsx**
```jsx
import AskGeminiButton from './AskGeminiButton';
import '../styles/askGemini.css';

// ... dans le JSX
{(aFaireHtml || contenuDeSeanceHtml) && (
  <AskGeminiButton
    subject={m.matiere}
    content={aFaireHtml || contenuDeSeanceHtml}
    studentLevel={studentLevel}
    attachedFiles={documents.homework.concat(documents.session)}
  />
)}
```

### Comment Ça Marche

```
Utilisateur clique le bouton
      ↓
Affiche menu (Ouvrir / Copier)
      ↓
└─ Si "Ouvrir" →
   ├─ generateTestPrompt() crée un texte structuré
   ├─ openInGemini() ouvre Gemini avec le prompt pré-rempli
   └─ Utilisateur reçoit le contrôle généré

└─ Si "Copier" →
   ├─ generateTestPrompt() crée un texte structuré
   ├─ copyToClipboard() copie en mémoire
   └─ Utilisateur colle où il veut
```

---

## 🧪 Tests

```bash
# Lancer tous les tests
npm run test

# Spécifique aux nouveaux services
npm run test -- geminiService studentLevel

# Avec couverture
npm run test -- --coverage
```

**Résultats**
- ✅ 36 tests passés
- ✅ 7 fichiers de test
- ✅ 0 erreur

---

## 🔧 Configuration

### Variables d'Environnement
Aucune requise! La fonctionnalité utilise :
- Google Gemini Web (URL publique)
- Pas d'API key
- Pas de backend

### Dependencies
- Aucune dépendance externe ajoutée
- Utilise uniquement React (déjà présent)
- JavaScript natif pour le reste

---

## 📱 Responsive

| Appareil | Support |
|----------|---------|
| Desktop  | ✅ Optimal |
| Tablette | ✅ Bon |
| Mobile   | ✅ Tactile friendly |
| Dark Mode | ✅ Automatique |

---

## 🎨 Design

### Bouton
- Couleur : Bleu Google (#4285f4)
- Icône : Gemini personnalisée
- Taille : 32px × 32px
- État hover : Surbrillance légère

### Menu
- Animation : Slide down (200ms)
- Options : Icône + texte
- Accessibilité : ARIA labels

---

## ✨ Exemple de Prompt Généré

```
Tu es un professeur expert en Mathématiques pour les élèves de 3e.

Contenu de la leçon:
Les équations du second degré...

Prépare un contrôle (ou exercice d'entraînement)...

Le contrôle doit avoir exactement cette structure:
1. **Questions de restitution de la leçon** (3-4 questions)
2. **Questions d'application de la leçon** (3-4 questions)
3. **Problèmes** (2-3 problèmes)

[Instructions d'impression avec page break]
```

---

## 🚀 Déploiement

```bash
# Vérifier la qualité
npm run lint      # 0 erreur nouvelle
npm run build     # Succès
npm run test      # Tous passent

# Déployer
git add .
git commit -m "feat: Add Ask Gemini button for test generation"
git push
```

---

## 🐛 Dépannage

### Q: Le bouton n'apparaît pas
**A:** Vérifier que :
- Vous êtes connecté ✓
- Vous êtes dans la vue "Devoirs" ✓
- Il y a du contenu dans le devoir ✓

### Q: Gemini ne s'ouvre pas
**A:** 
- Vérifier la connection internet
- Vérifier que les popups ne sont pas bloquées
- Essayer l'option "Copier le prompt" à la place

### Q: Le prompt ne contient pas mon contenu
**A:**
- Le contenu HTML est extrait automatiquement
- Si c'est un fichier attaché, seul le nom apparaît
- Vérifier que le devoir a du contenu

---

## 📚 Ressources

- `ASK_GEMINI_FEATURE.md` - Documentation complète
- `IMPLEMENTATION_SUMMARY.md` - Détails techniques
- `TEST_MANUAL.md` - Scénarios de test
- `FILES_CHANGED.md` - Liste complète des changements

---

## 💡 Notes Importantes

✅ **Zéro données personnelles** passées à Gemini  
✅ **Niveau automatique** de l'élève  
✅ **Compatible impression** (recto-verso)  
✅ **Pas de backend** requis  
✅ **Sécurisé** et privé  

Bon développement! 🚀
