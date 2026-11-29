/**
 * Utility functions for extracting student level from eleve data
 */

/**
 * Extract student level from eleve object
 * Looks for codeClasse or classe properties and maps them to grade levels
 */
export function getStudentLevelLabel(eleve) {
  if (!eleve) return 'collège';

  // Try to get from codeClasse
  const codeClasse = eleve.codeClasse || eleve.code_classe || eleve.codeClasseSpecifique || '';
  if (codeClasse) {
    return mapCodeClasseToLevel(codeClasse);
  }

  // Try to get from classe property
  const classe = eleve.classe || eleve.nomClasse || '';
  if (classe) {
    return mapClasseToLevel(classe);
  }

  return 'collège';
}

/**
 * Map ÉcoleDirecte class code to student level
 * Common patterns: 6, 5, 4, 3 (collège), 2, 1, T (lycée), etc.
 */
function mapCodeClasseToLevel(codeClasse) {
  if (!codeClasse) return 'collège';

  const code = String(codeClasse).toLowerCase().trim();

  // Lycée grades
  if (['t', 'terminale', 'tle', 'tle_s', 'tle_es', 'tle_l'].includes(code)) {
    return 'Terminale';
  }
  if (['1', '1ere', '1ère', '1ere_s', '1ere_es', '1ere_l'].includes(code)) {
    return 'Première';
  }
  if (['2', '2nde', '2de', 'seconde'].includes(code)) {
    return 'Seconde';
  }

  // Collège grades
  if (['3', '3e', '3eme', 'troisieme'].includes(code)) {
    return '3e';
  }
  if (['4', '4e', '4eme', 'quatrieme'].includes(code)) {
    return '4e';
  }
  if (['5', '5e', '5eme', 'cinquieme'].includes(code)) {
    return '5e';
  }
  if (['6', '6e', '6eme', 'sixieme'].includes(code)) {
    return '6e';
  }

  // Primary school
  if (['cm2', 'cm1', 'ce2', 'ce1', 'cp'].includes(code)) {
    return code.toUpperCase();
  }

  return 'collège';
}

/**
 * Map class name string to student level
 */
function mapClasseToLevel(classe) {
  if (!classe) return 'collège';

  const name = String(classe).toLowerCase().trim();

  // Lycée
  if (name.includes('terminale') || name.includes('tle')) return 'Terminale';
  if (name.includes('première') || name.includes('1ere') || name.includes('1ère')) return 'Première';
  if (name.includes('seconde') || name.includes('2nde') || name.includes('2de')) return 'Seconde';

  // Collège
  if (name.includes('3') || name.includes('troisième')) return '3e';
  if (name.includes('4') || name.includes('quatrième')) return '4e';
  if (name.includes('5') || name.includes('cinquième')) return '5e';
  if (name.includes('6') || name.includes('sixième')) return '6e';

  // Primary
  if (name.includes('cm2')) return 'CM2';
  if (name.includes('cm1')) return 'CM1';
  if (name.includes('ce2')) return 'CE2';
  if (name.includes('ce1')) return 'CE1';
  if (name.includes('cp')) return 'CP';

  return 'collège';
}
