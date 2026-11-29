/**
 * Aviso obrigatório (#26): quando um trabalho de grupo acaba, o aluno tem de avaliar os colegas.
 * Cobre a página e só se fecha indo avaliar (ou saindo da conta); volta a aparecer enquanto
 * houver avaliações por fazer.
 *
 * @param {{ projects: Array, onEvaluate: Function, onLogout: Function }} props
 *   onEvaluate(contextId) abre esse projeto na avaliação
 */
export default function EvaluationRequired({ projects, onEvaluate, onLogout }) {
  if (projects.length === 0) return null;
  const [first] = projects;
  return (
    <div className="sx-modal-backdrop">
      <section className="sx-card sx-modal" role="alertdialog" aria-modal="true" aria-labelledby="eval-required-title"
        aria-describedby="eval-required-text">
        <p className="sx-modal-icon" aria-hidden="true">📝</p>
        <h2 id="eval-required-title">Avaliação dos colegas</h2>
        <p id="eval-required-text">
          {projects.length === 1
            ? <>O trabalho <strong>{first.name}</strong> terminou. Para o concluíres, avalia os teus colegas de grupo.</>
            : <>Terminaram {projects.length} trabalhos. Para os concluíres, avalia os teus colegas de grupo.</>}
        </p>
        <ul className="sx-modal-list">
          {projects.map((project) => (
            <li key={project.contextId}>
              <span>{project.name}</span>
              <button type="button" className="btn-primary" onClick={() => onEvaluate(project.contextId)}>
                Avaliar agora
              </button>
            </li>
          ))}
        </ul>
        <p className="sx-muted sx-small">
          A avaliação é anónima. Depois de a fazeres, vês o estado do trabalho e a nota quando o docente a lançar.
        </p>
        <button type="button" className="sx-link" onClick={onLogout}>Sair</button>
      </section>
    </div>
  );
}
