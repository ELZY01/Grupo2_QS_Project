import { formatGrade } from '../groups/grades.js';
import { projectStatus } from './projectStatus.js';

/**
 * Etiqueta do estado do trabalho (#26).
 * - "Avaliar colegas" enquanto falta a avaliação (obrigatória);
 * - "🕒 Concluído · pendente" (amarelo) enquanto o docente não lança a nota;
 * - "✓ Trabalho de grupo concluído" com a nota (e se aprovou) quando já há nota.
 *
 * @param {{ project: object, large?: boolean }} props large: versão maior para o topo do projeto
 */
export default function ProjectStatus({ project, large = false }) {
  const status = projectStatus(project);
  if (!status) return null;

  if (status.kind === 'evaluate') {
    return (
      <span className={`sx-status sx-status-evaluate ${large ? 'large' : ''}`}>
        {large ? 'Avalia os teus colegas para concluíres o trabalho' : 'Avaliar colegas'}
      </span>
    );
  }
  if (status.kind === 'pending') {
    return (
      <span className={`sx-status sx-status-pending ${large ? 'large' : ''}`}
        title="O docente ainda não lançou a nota">
        <span aria-hidden="true">🕒</span> Concluído · pendente
        {large && <span className="sx-status-note"> — o docente ainda não lançou a nota</span>}
      </span>
    );
  }
  return (
    <span className={`sx-status sx-status-done ${large ? 'large' : ''}`}>
      ✓ Trabalho de grupo concluído
      <span className="sx-status-grade">
        Nota {formatGrade(status.grade)}
        {status.passed != null && ` · ${status.passed ? 'Aprovado' : 'Reprovado'}`}
      </span>
    </span>
  );
}
