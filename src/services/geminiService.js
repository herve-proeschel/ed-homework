/**
 * Service to generate Gemini prompts for creating tests/quizzes
 * and open them in Gemini or Google Docs
 */

function extractTextContent(htmlString) {
  if (!htmlString) return '';
  
  // Handle environment without DOM (e.g., Node.js tests)
  if (typeof document === 'undefined') {
    // Simple regex-based HTML stripping for non-browser environments
    return htmlString
      .replace(/<[^>]*>/g, '') // Remove HTML tags
      .replace(/&nbsp;/g, ' ')
      .replace(/&amp;/g, '&')
      .replace(/&lt;/g, '<')
      .replace(/&gt;/g, '>')
      .replace(/&quot;/g, '"')
      .replace(/&#39;/g, "'")
      .replace(/\s+/g, ' ')
      .trim();
  }
  
  // Browser environment - use DOM parsing
  const temp = document.createElement('div');
  temp.innerHTML = htmlString;
  
  // Get text and normalize whitespace
  const text = temp.textContent || temp.innerText || '';
  return text
    .replace(/\s+/g, ' ')
    .trim();
}

function getFileInfo(documents) {
  if (!Array.isArray(documents)) return [];
  
  return documents
    .filter(doc => doc && (doc.name || doc.fichierId))
    .map(doc => {
      const name = doc.name || doc.libelle || `Fichier ${doc.fichierId}`;
      const type = doc.type || doc.mimeType || 'fichier';
      return { name, type };
    });
}

export function generateTestPrompt({
  subject,
  content,
  studentLevel,
  attachedFiles = [],
}) {
  // Extract plain text from HTML content
  const plainContent = extractTextContent(content);
  
  // Get file information
  const fileInfo = getFileInfo(attachedFiles);
  const filesDescription = fileInfo.length > 0 
    ? `Fichiers joints à considérer: ${fileInfo.map(f => f.name).join(', ')}`
    : '';
  
  // Build the prompt with proper French formatting
  // Use clear structure to work well with Gemini
  const prompt = `Tu es un professeur expert en ${subject} pour les élèves de ${studentLevel}.

Contenu de la leçon:
${plainContent}

${filesDescription}

Prépare un contrôle (ou exercice d'entraînement) pour vérifier la compréhension de cette leçon.

Le contrôle doit avoir exactement cette structure:
1. **Questions de restitution de la leçon** (3-4 questions) - questions directes sur la leçon
2. **Questions d'application de la leçon** (3-4 questions) - appliquer les concepts
3. **Problèmes** (2-3 problèmes) - situations complexes montrant la compréhension

Format à respecter absolument:
- Numérote clairement chaque question (1., 2., 3., etc.)
- Chaque section commence par un titre avec ##
- La section SOLUTION commence par: ## SOLUTION
- Avant SOLUTION, ajoute la ligne: \`\`\`\\n---PAGE_BREAK---\\n\`\`\`

Cela permettra une impression correcte sur feuille séparée.

Génère en markdown lisible.`;

  return prompt;
}

export function openInGemini(prompt) {
  // Try to open in Gemini with the pre-filled prompt
  const encodedPrompt = encodeURIComponent(prompt);
  
  // Try Gemini app first (Android)
  const geminiAppUrl = `intent://ask?text=${encodedPrompt}#Intent;scheme=gemini;end`;
  
  // Fallback to Gemini web
  const geminiWebUrl = `https://gemini.google.com/app?q=${encodedPrompt}`;
  
  // For web, use the web URL directly
  if (typeof window !== 'undefined') {
    // On Android, try the app first
    if (/android/i.test(navigator.userAgent)) {
      // Try to open the app, fallback to web
      const link = document.createElement('a');
      link.href = geminiAppUrl;
      link.click();
      
      // After a short delay, if app didn't open, go to web
      setTimeout(() => {
        window.open(geminiWebUrl, '_blank');
      }, 1000);
    } else {
      // On web, open the web URL
      window.open(geminiWebUrl, '_blank');
    }
  }
}

export function createGoogleDocFromPrompt(prompt, testTitle) {
  // Create a Google Doc with the content
  // This generates a URL to create a new Google Doc with pre-filled content
  const docTitle = encodeURIComponent(testTitle);
  
  // This opens Google Docs with the ability to create a new document
  // Note: We can't auto-populate content in Google Docs via URL,
  // but we can open it and the user can paste the response
  const googleDocUrl = `https://docs.google.com/document/create?title=${docTitle}`;
  
  if (typeof window !== 'undefined') {
    window.open(googleDocUrl, '_blank');
  }
}

export async function copyToClipboard(text) {
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(text);
      return true;
    } else {
      // Fallback for older browsers
      const textarea = document.createElement('textarea');
      textarea.value = text;
      textarea.style.position = 'fixed';
      textarea.style.opacity = '0';
      document.body.appendChild(textarea);
      textarea.select();
      const success = document.execCommand('copy');
      document.body.removeChild(textarea);
      return success;
    }
  } catch (err) {
    console.error('Erreur lors de la copie:', err);
    return false;
  }
}
