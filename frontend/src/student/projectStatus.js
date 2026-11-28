// Estado de um projeto para o aluno (#26), depois de o trabalho de grupo acabar.

/**
 * - evaluate: o trabalho acabou e o aluno tem de avaliar os colegas (obrigatório);
 * - pending: avaliou, mas o docente ainda não lançou a nota (amarelo, com relógio);
 * - done: avaliou e já tem nota ("Trabalho de grupo concluído ✓").
 * Antes de o trabalho acabar (ou sem grupo) não há estado.
 *
 * @returns {{ kind: 'evaluate' | 'pending' | 'done', grade?: number, passed?: boolean } | null}
 */
export function projectStatus(project) {
  if (!project?.group || !project.evaluationOpen) return null;
  if (!project.evaluationDone) return { kind: 'evaluate' };
  if (project.grade == null) return { kind: 'pending' };
  return { kind: 'done', grade: project.grade, passed: project.passed };
}

/** Projetos em que o aluno ainda tem de avaliar os colegas. */
export function pendingEvaluations(data) {
  if (!data) return [];
  return [
    ...data.courseUnits.flatMap((unit) => unit.projects),
    ...data.otherProjects,
  ].filter((project) => projectStatus(project)?.kind === 'evaluate');
}
