import { useState } from 'react';
import { generateTestPrompt, openInGemini, copyToClipboard } from '../services/geminiService';

function GeminiIcon() {
  return (
    <svg
      className="ask-gemini-icon"
      viewBox="0 0 48 48"
      xmlns="http://www.w3.org/2000/svg"
      aria-hidden="true"
      focusable="false"
    >
      {/* Simplified Gemini-style icon */}
      <circle cx="24" cy="24" r="22" fill="none" stroke="currentColor" strokeWidth="2" />
      <path
        d="M24 10 L32 20 L28 24 L32 28 L24 38 L16 28 L20 24 L16 20 Z"
        fill="currentColor"
      />
    </svg>
  );
}

export default function AskGeminiButton({ subject, content, studentLevel, attachedFiles = [] }) {
  const [isLoading, setIsLoading] = useState(false);
  const [showMenu, setShowMenu] = useState(false);
  const [copied, setCopied] = useState(false);

  const handleGenerateTest = async () => {
    setIsLoading(true);
    try {
      const prompt = generateTestPrompt({
        subject: subject || 'cette matière',
        content,
        studentLevel: studentLevel || 'collège',
        attachedFiles,
      });

      // Open in Gemini
      openInGemini(prompt);
      setShowMenu(false);
    } catch (error) {
      console.error('Erreur lors de la génération du prompt:', error);
    } finally {
      setIsLoading(false);
    }
  };

  const handleCopyPrompt = async () => {
    setIsLoading(true);
    try {
      const prompt = generateTestPrompt({
        subject: subject || 'cette matière',
        content,
        studentLevel: studentLevel || 'collège',
        attachedFiles,
      });

      const copied = await copyToClipboard(prompt);
      if (copied) {
        setCopied(true);
        setTimeout(() => setCopied(false), 2000);
      }
      setShowMenu(false);
    } catch (error) {
      console.error('Erreur lors de la copie:', error);
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="ask-gemini-container">
      <button
        type="button"
        className="ask-gemini-button"
        onClick={() => setShowMenu(!showMenu)}
        disabled={isLoading}
        title="Demander à Gemini de préparer un contrôle"
        aria-label={`Demander à Gemini de préparer un contrôle sur ${subject}`}
      >
        <GeminiIcon />
      </button>

      {showMenu && (
        <div className="ask-gemini-menu">
          <button
            type="button"
            className="ask-gemini-menu-item"
            onClick={handleGenerateTest}
            disabled={isLoading}
          >
            <span className="ask-gemini-menu-icon">✨</span>
            <span>Ouvrir dans Gemini</span>
          </button>
          <button
            type="button"
            className="ask-gemini-menu-item"
            onClick={handleCopyPrompt}
            disabled={isLoading}
          >
            <span className="ask-gemini-menu-icon">📋</span>
            <span>{copied ? 'Copié!' : 'Copier le prompt'}</span>
          </button>
        </div>
      )}
    </div>
  );
}
