// Notas do trabalho de grupo (#26), com as mesmas regras do backend (ProjectGrade).

/** A partir de 9,5 (arredonda para 10) o aluno fica aprovado. */
export const PASS_GRADE = 9.5;

/**
 * Lê uma nota escrita ou colada ("15", "15,5", "15.5"): número de 0 a 20 com uma casa decimal,
 * ou null se não for uma nota válida.
 */
export function parseGrade(text) {
  if (text == null) return null;
  const clean = String(text).trim().replace(',', '.');
  if (!/^\d{1,2}(\.\d+)?$/.test(clean)) return null;
  const value = Math.round(Number(clean) * 10) / 10;
  return value >= 0 && value <= 20 ? value : null;
}

/** true se a nota aprova (9,5 ou mais). */
export function passed(grade) {
  return grade >= PASS_GRADE;
}

/** Nota à portuguesa: 15,5. */
export function formatGrade(grade) {
  return Number(grade).toLocaleString('pt-PT', { maximumFractionDigits: 1 });
}
