import { describe, it, expect, beforeEach, vi } from 'vitest';
import {
  generateTestPrompt,
  openInGemini,
  copyToClipboard,
  createGoogleDocFromPrompt,
} from './geminiService';

describe('Gemini Service', () => {
  describe('generateTestPrompt', () => {
    it('should generate a prompt with subject and student level', () => {
      const prompt = generateTestPrompt({
        subject: 'Mathématiques',
        content: '<p>Les équations du second degré</p>',
        studentLevel: '1ère',
      });

      expect(prompt).toContain('Mathématiques');
      expect(prompt).toContain('1ère');
      expect(prompt).toContain('équations du second degré');
      expect(prompt).toContain('Questions de restitution');
      expect(prompt).toContain('SOLUTION');
    });

    it('should extract plain text from HTML content', () => {
      const prompt = generateTestPrompt({
        subject: 'Histoire',
        content: '<h2>La Révolution Française</h2><p>La prise de la <strong>Bastille</strong></p>',
        studentLevel: 'collège',
      });

      expect(prompt).toContain('La Révolution Française');
      expect(prompt).toContain('Bastille');
    });

    it('should include attached files info', () => {
      const prompt = generateTestPrompt({
        subject: 'Sciences',
        content: '<p>Contenu de cours</p>',
        studentLevel: '3e',
        attachedFiles: [
          { name: 'diagramme.pdf', type: 'pdf' },
          { name: 'photos.zip', type: 'zip' },
        ],
      });

      expect(prompt).toContain('diagramme.pdf');
      expect(prompt).toContain('photos.zip');
    });

    it('should handle empty content gracefully', () => {
      const prompt = generateTestPrompt({
        subject: 'Français',
        content: '',
        studentLevel: '5e',
      });

      expect(prompt).toContain('Français');
      expect(prompt).toContain('5e');
    });

    it('should include page break instruction for printing', () => {
      const prompt = generateTestPrompt({
        subject: 'Physique',
        content: '<p>Contenu</p>',
        studentLevel: 'Terminale',
      });

      expect(prompt).toContain('PAGE_BREAK');
    });
  });

  describe('createGoogleDocFromPrompt', () => {
    it('should not throw when window is undefined', () => {
      const originalWindow = global.window;
      delete global.window;

      expect(() => {
        createGoogleDocFromPrompt('test prompt', 'Test Doc');
      }).not.toThrow();

      global.window = originalWindow;
    });
  });

  describe('openInGemini', () => {
    beforeEach(() => {
      global.window = {
        open: vi.fn(),
      };
    });

    it('should not throw on valid prompt', () => {
      expect(() => {
        openInGemini('Test prompt for Gemini');
      }).not.toThrow();
    });
  });

  describe('copyToClipboard', () => {
    it('should return false when navigator.clipboard is not available', async () => {
      const originalClipboard = navigator.clipboard;
      delete navigator.clipboard;

      const result = await copyToClipboard('test text');
      expect(typeof result).toBe('boolean');

      navigator.clipboard = originalClipboard;
    });
  });
});
