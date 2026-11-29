const DAY = 24 * 60 * 60 * 1000;

/**
 * Quanto falta para a entrega, a contar dias de calendário.
 *
 * @param {string} dueDate data no formato AAAA-MM-DD
 * @param {Date} [today] dia de hoje (para os testes)
 */
export function dueDateHint(dueDate, today = new Date()) {
  const due = new Date(`${dueDate}T00:00:00`);
  const start = new Date(today.getFullYear(), today.getMonth(), today.getDate());
  const days = Math.round((due - start) / DAY);
  if (days < 0) return 'o prazo já passou';
  if (days === 0) return 'entrega hoje';
  if (days === 1) return 'falta 1 dia';
  return `faltam ${days} dias`;
}


/**
 * Cor do prazo em "Projetos":
 * - vermelho: entrega em 3 dias ou menos (inclui hoje);
 * - amarelo: entre 4 e 7 dias (esta semana);
 * - verde: 8 dias ou mais;
 * - passado: o prazo já terminou.
 *
 * @param {string} dueDate data no formato AAAA-MM-DD
 * @param {Date} [today] dia de hoje (para os testes)
 * @returns {'red' | 'yellow' | 'green' | 'past'}
 */
export function dueDateTone(dueDate, today = new Date()) {
  const due = new Date(`${dueDate}T00:00:00`);
  const start = new Date(today.getFullYear(), today.getMonth(), today.getDate());
  const days = Math.round((due - start) / DAY);
  if (days < 0) return 'past';
  if (days <= 3) return 'red';
  if (days <= 7) return 'yellow';
  return 'green';
}
