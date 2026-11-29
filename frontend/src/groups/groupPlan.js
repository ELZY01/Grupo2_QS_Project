// Mesma regra do GroupFormation do backend (#70): k = ⌈n/5⌉ grupos, só de 5 e de 4.
export const MAX_GROUP_SIZE = 5;
export const MIN_GROUP_SIZE = 4;

// Máximo de alunos por grupo que o docente pode escolher (#106, R5; igual ao GroupFormation).
export const MIN_CHOSEN_SIZE = 2;
export const MAX_CHOSEN_SIZE = 10;

/** Opções do seletor "Alunos por grupo": '' = equilibrado (4 ou 5). */
export const GROUP_SIZE_OPTIONS = [
  { value: '', label: 'Equilibrado (4 ou 5)' },
  ...Array.from({ length: MAX_CHOSEN_SIZE - MIN_CHOSEN_SIZE + 1 }, (_, i) => {
    const size = MIN_CHOSEN_SIZE + i;
    return { value: String(size), label: `Até ${size} por grupo` };
  }),
];

/** Texto curto do tamanho escolhido num contexto. */
export function describeGroupSize(groupSize) {
  return groupSize ? `até ${groupSize} por grupo` : 'equilibrado (4 ou 5)';
}

/**
 * Tamanhos dos grupos para `n` alunos, ou null quando a configuração é impossível
 * (1, 2, 3, 6, 7 e 11 alunos).
 * Ex.: 23 → [5, 5, 5, 4, 4]
 *
 * @param {number} n nº de alunos elegíveis
 * @returns {number[] | null}
 */
export function planGroups(n, groupSize = null) {
  if (groupSize) return planChosenSize(n, groupSize);
  if (!Number.isInteger(n) || n < MIN_GROUP_SIZE) return null;
  const k = Math.ceil(n / MAX_GROUP_SIZE);
  if (k * MIN_GROUP_SIZE > n) return null;
  const fives = n - k * MIN_GROUP_SIZE;
  return Array.from({ length: k }, (_, i) => (i < fives ? MAX_GROUP_SIZE : MIN_GROUP_SIZE));
}

/**
 * Tamanhos com o máximo escolhido pelo docente (#106, R5), como o SnakeGroupFormation:
 * k = ⌈n/máximo⌉ grupos, o mais iguais possível, nenhum acima do máximo.
 * Ex.: 13 alunos, até 5 → [5, 4, 4]
 */
function planChosenSize(n, groupSize) {
  const max = Number(groupSize);
  if (!Number.isInteger(n) || n < 1 || !Number.isInteger(max) || max < MIN_CHOSEN_SIZE) return null;
  const k = Math.ceil(n / max);
  const base = Math.floor(n / k);
  const bigger = n % k;
  return Array.from({ length: k }, (_, i) => (i < bigger ? base + 1 : base));
}

/**
 * Texto curto a mostrar no formulário.
 *
 * @param {number} n nº de alunos elegíveis
 * @param {number | null} [groupSize] máximo por grupo; vazio = equilibrado (4 ou 5)
 */
export function describePlan(n, groupSize = null) {
  if (n === 0) return 'Escolhe os alunos elegíveis.';
  const sizes = planGroups(n, groupSize);
  if (!sizes) {
    return `Com ${n} aluno${n === 1 ? '' : 's'} não dá para fazer grupos de 4 ou 5.`;
  }
  return `${n} alunos → ${sizes.length} grupo${sizes.length === 1 ? '' : 's'} (${sizes.join(' + ')})`;
}

/**
 * Formata um número com uma casa decimal, à portuguesa (3,4).
 */
export function formatDecimal(value) {
  return Number(value).toLocaleString('pt-PT', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
}

/**
 * Diferença para os outros grupos, com sinal (+0,2 / −0,1 / 0,0).
 */
export function formatGap(value) {
  // Arredonda o valor absoluto (com uma pequena tolerância para os erros de vírgula flutuante),
  // para dois grupos com −0,05 e +0,05 mostrarem −0,1 e +0,1, e não 0,0 e +0,1.
  const n = Number(value);
  const rounded = (Math.sign(n) * Math.round(Math.abs(n) * 10 + 1e-9)) / 10;
  if (rounded === 0) return formatDecimal(0);
  return `${rounded > 0 ? '+' : '−'}${formatDecimal(Math.abs(rounded))}`;
}

/**
 * Número do grupo onde está o aluno, ou null se não estiver em nenhum.
 */
export function groupOf(groups, studentId) {
  const group = groups.find((g) => g.members.some((m) => m.studentId === studentId));
  return group ? group.number : null;
}

/**
 * Valida uma troca antes de a pedir ao backend (#75).
 * Como é uma troca 1 por 1, os tamanhos dos grupos (4–5) não mudam.
 *
 * @returns {string | null} mensagem de erro, ou null quando a troca é válida
 */
export function swapError(groups, studentIdA, studentIdB) {
  if (studentIdA == null || studentIdB == null) return 'Escolhe os dois alunos a trocar.';
  const groupA = groupOf(groups, studentIdA);
  const groupB = groupOf(groups, studentIdB);
  if (groupA === null || groupB === null) return 'Aluno não encontrado nos grupos.';
  if (groupA === groupB) return 'Escolhe alunos de grupos diferentes.';
  return null;
}

/**
 * Valida o tamanho de um grupo criado ou editado à mão (#106, R5), antes de o pedir ao backend.
 *
 * @param {number} size nº de alunos escolhidos
 * @param {number | null} [groupSize] máximo escolhido no trabalho; vazio = 4 ou 5
 * @returns {string | null} mensagem de erro, ou null quando o tamanho é válido
 */
export function groupSizeError(size, groupSize = null) {
  // Com um máximo escolhido pelo docente, vale de 1 até esse máximo (GroupSizeLimits.forGroupSize).
  const min = groupSize ? 1 : MIN_GROUP_SIZE;
  const max = groupSize ? Number(groupSize) : MAX_GROUP_SIZE;
  if (size >= min && size <= max) return null;
  if (groupSize) return `Neste trabalho um grupo pode ter até ${max} alunos (escolheste ${size}).`;
  return `Um grupo tem de ter entre ${min} e ${max} alunos (escolheste ${size}).`;
}
