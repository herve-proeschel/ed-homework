import { describe, it, expect } from 'vitest';
import { getStudentLevelLabel } from './studentLevel';

describe('Student Level Utils', () => {
  describe('getStudentLevelLabel', () => {
    it('should return default "collège" for null or undefined', () => {
      expect(getStudentLevelLabel(null)).toBe('collège');
      expect(getStudentLevelLabel(undefined)).toBe('collège');
    });

    it('should extract level from codeClasse', () => {
      expect(getStudentLevelLabel({ codeClasse: '6' })).toBe('6e');
      expect(getStudentLevelLabel({ codeClasse: '5' })).toBe('5e');
      expect(getStudentLevelLabel({ codeClasse: '4' })).toBe('4e');
      expect(getStudentLevelLabel({ codeClasse: '3' })).toBe('3e');
    });

    it('should handle lycée codes', () => {
      expect(getStudentLevelLabel({ codeClasse: '2' })).toBe('Seconde');
      expect(getStudentLevelLabel({ codeClasse: '1' })).toBe('Première');
      expect(getStudentLevelLabel({ codeClasse: 'T' })).toBe('Terminale');
    });

    it('should handle primary school codes', () => {
      expect(getStudentLevelLabel({ codeClasse: 'cp' })).toBe('CP');
      expect(getStudentLevelLabel({ codeClasse: 'ce1' })).toBe('CE1');
      expect(getStudentLevelLabel({ codeClasse: 'ce2' })).toBe('CE2');
      expect(getStudentLevelLabel({ codeClasse: 'cm1' })).toBe('CM1');
      expect(getStudentLevelLabel({ codeClasse: 'cm2' })).toBe('CM2');
    });

    it('should extract level from classe property', () => {
      expect(getStudentLevelLabel({ classe: '6ème' })).toBe('6e');
      expect(getStudentLevelLabel({ classe: 'Terminale' })).toBe('Terminale');
      expect(getStudentLevelLabel({ classe: 'Première S' })).toBe('Première');
    });

    it('should handle various name formats', () => {
      expect(getStudentLevelLabel({ classe: 'Classe de 5e' })).toBe('5e');
      expect(getStudentLevelLabel({ classe: 'Troisième A' })).toBe('3e');
      expect(getStudentLevelLabel({ classe: '2de 7' })).toBe('Seconde');
    });

    it('should prefer codeClasse over classe', () => {
      const eleve = {
        codeClasse: 'T',
        classe: '5e',
      };
      expect(getStudentLevelLabel(eleve)).toBe('Terminale');
    });

    it('should be case insensitive', () => {
      expect(getStudentLevelLabel({ codeClasse: 'TERMINALE' })).toBe('Terminale');
      expect(getStudentLevelLabel({ classe: 'SIXIÈME' })).toBe('6e');
    });
  });
});
