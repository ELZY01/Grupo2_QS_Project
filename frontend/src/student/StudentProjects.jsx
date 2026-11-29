import { useEffect, useState } from 'react';
import { AREAS } from '../mascot/mascot.js';
import PeerEvaluationForm from './PeerEvaluationForm.jsx';
import ProjectChats from './ProjectChats.jsx';
import ProjectLobby from './ProjectLobby.jsx';
import ProjectStatus from './ProjectStatus.jsx';
import UnreadBadge from './UnreadBadge.jsx';
import { dueDateHint, dueDateTone } from './dueDate.js';

const SHORT_DATE = { day: 'numeric', month: 'short' };
const LONG_DATE = { day: 'numeric', month: 'long', year: 'numeric' };

const formatDate = (value, options) =>
  new Date(`${value}T00:00:00`).toLocaleDateString('pt-PT', options).replace('.', '');

/** Etiqueta do prazo: vermelha até 3 dias, amarela até 7, verde depois; cinzenta se já passou. */
function DueChip({ dueDate, long = false }) {
  if (!dueDate) return <span className="sx-due sx-due-none">Sem data de entrega</span>;
  const tone = dueDateTone(dueDate);
  const text = tone === 'past'
    ? `Prazo terminou a ${formatDate(dueDate, SHORT_DATE)}`
    : `${long ? `Entrega a ${formatDate(dueDate, LONG_DATE)}` : formatDate(dueDate, SHORT_DATE)} · ${dueDateHint(dueDate)}`;
  return <span className={`sx-due sx-due-${tone}`}>{text}</span>;
}

function unitLabel(unit) {
  const parts = [];
  if (unit.academicYear) parts.push(`${unit.academicYear}.º ano`);
  if (unit.semester) parts.push(`${unit.semester}.º semestre`);
  return parts.join(' · ');
}

function ProjectList({ projects, selectedId, onSelect }) {
  if (projects.length === 0) return <p className="sx-muted sx-small sx-unit-empty">Sem projetos nesta cadeira.</p>;
  return (
    <ul className="sx-project-items">
      {projects.map((project) => (
        <li key={project.contextId}>
          <button
            type="button"
            className={project.contextId === selectedId ? 'active' : ''}
            aria-current={project.contextId === selectedId ? 'true' : undefined}
            onClick={() => onSelect(project)}
          >
            <span className="sx-project-row">
              {project.unread && <span className="sx-dot" role="img" aria-label="Novidades" />}
              <span className="sx-project-name">{project.name}</span>
              {project.group?.unreadMessages > 0 && (
                <span className="sx-msg-count" role="img"
                  aria-label={`${project.group.unreadMessages} mensagens novas`}>
                  💬 {project.group.unreadMessages}
                </span>
              )}
            </span>
            <span className="sx-project-meta">
              <DueChip dueDate={project.dueDate} />
              <span className="sx-muted sx-small">
                {project.group ? `Grupo ${project.group.number}` : 'Grupos por formar'}
              </span>
              <ProjectStatus project={project} />
            </span>
          </button>
        </li>
      ))}
    </ul>
  );
}

function AreaLevel({ level }) {
  if (level == null) return <span className="sx-muted sx-small">Tu: sem dados</span>;
  const rounded = Math.min(5, Math.max(1, Math.round(level)));
  return (
    <span className="sx-garea-me">
      <span className="sx-small">Tu</span>
      <span className="sx-dots" role="img" aria-label={`O teu nível: ${rounded} de 5`}>
        {[1, 2, 3, 4, 5].map((n) => (
          <span key={n} className={n <= rounded ? 'on' : ''} style={{ '--n': n }} />
        ))}
      </span>
    </span>
  );
}

function ProjectDetail({ project, unit, myCompetencies, onChatRead, onChanged, pollMs, focusEvaluation }) {
  const { group } = project;

  // Vindo do aviso obrigatório, desce até à avaliação dos colegas.
  useEffect(() => {
    if (!focusEvaluation) return;
    document.getElementById(`eval-${project.contextId}`)?.scrollIntoView?.({ behavior: 'smooth', block: 'start' });
  }, [focusEvaluation, project.contextId]);
  return (
    <article className="sx-card sx-project" aria-labelledby={`project-${project.contextId}`}>
      <header className="sx-project-head">
        <p className="sx-muted sx-small">{unit ? `${unit.code} · ${unit.name}` : 'Outros projetos'}</p>
        <h2 id={`project-${project.contextId}`}>{project.name}</h2>
        <p className="sx-project-meta">
          <DueChip dueDate={project.dueDate} long />
          <span className="sx-muted sx-small">
            {project.groupSize ? `Grupos até ${project.groupSize} alunos` : 'Grupos de 4 ou 5 alunos'}
          </span>
        </p>
        <ProjectStatus project={project} large />
      </header>

      {group ? (
        <>
          <ProjectLobby
            key={project.contextId}
            number={group.number}
            members={group.members}
            myCompetencies={myCompetencies}
            projectName={project.name}
          />

          <section className="sx-project-section" aria-labelledby={`chat-${project.contextId}`}>
            <h3 id={`chat-${project.contextId}`}>Chat</h3>
            <ProjectChats key={group.id} groupId={group.id} onRead={onChatRead} pollMs={pollMs} />
          </section>

          <section className="sx-project-section" aria-labelledby={`why-${project.contextId}`}>
            <h3 id={`why-${project.contextId}`}>Porque ficaste neste grupo</h3>
            <ul className="sx-reasons">
              {group.reasons.map((reason) => <li key={reason}>{reason}</li>)}
            </ul>
          </section>

          <section className="sx-project-section" aria-labelledby={`areas-${project.contextId}`}>
            <h3 id={`areas-${project.contextId}`}>Competências do grupo</h3>
            <ul className="sx-gareas">
              {group.areas.map((area) => {
                const info = AREAS[area.code];
                return (
                  <li key={area.code} className={`sx-garea ${info ? `sx-area-${info.key}` : ''}`}>
                    <span className="sx-area-name">
                      <span className="sx-area-swatch" aria-hidden="true" />
                      {area.name}
                    </span>
                    {area.covered ? (
                      <span className="sx-garea-ok">
                        Forte: {group.members.find((m) => m.id === area.strongestId)?.me ? 'tu' : area.strongestName}
                      </span>
                    ) : (
                      <span className="sx-garea-gap">Ninguém forte</span>
                    )}
                    <AreaLevel level={area.myLevel} />
                  </li>
                );
              })}
            </ul>
            <p className="sx-muted sx-small">
              Dos colegas só se mostra quem é o mais forte em cada área, nunca as notas nem os níveis.
            </p>
          </section>

          <section className="sx-project-section" aria-labelledby={`tips-${project.contextId}`}>
            <h3 id={`tips-${project.contextId}`}>Sugestões para o grupo</h3>
            <ul className="sx-suggestions">
              {group.suggestions.map((suggestion) => {
                const info = AREAS[suggestion.area];
                return (
                  <li
                    key={suggestion.text}
                    className={`${info ? `sx-area-${info.key}` : ''} ${suggestion.personal ? 'personal' : ''}`}
                  >
                    <span className="sx-sugg-head">
                      <span className="sx-area-swatch" aria-hidden="true" />
                      {info ? info.label : suggestion.area}
                      {suggestion.personal && <span className="sx-sugg-tag">Para ti</span>}
                    </span>
                    <p>{suggestion.text}</p>
                  </li>
                );
              })}
            </ul>
          </section>

          <section className="sx-project-section" aria-labelledby={`eval-${project.contextId}`}>
            <h3 id={`eval-${project.contextId}`}>
              Avaliação entre pares
              {project.evaluationOpen && !project.evaluationDone && <span className="sx-eval-tag">Por fazer</span>}
            </h3>
            <PeerEvaluationForm key={group.id} groupId={group.id} onSaved={onChanged} />
          </section>

          <section className="sx-project-section" aria-labelledby={`team-${project.contextId}`}>
            <h3 id={`team-${project.contextId}`}>Contactos do grupo</h3>
            <ul className="sx-contacts">
              {group.members.filter((m) => !m.me).map((m) => (
                <li key={m.id}>
                  <span className="sx-member-name">{m.name}</span>
                  <span className="sx-muted sx-small mono">{m.studentNumber}</span>
                  {m.email && <a className="sx-small" href={`mailto:${m.email}`}>{m.email}</a>}
                </li>
              ))}
            </ul>
          </section>
        </>
      ) : (
        <p className="sx-group-pending">
          Ainda não há grupos para este projeto. Quando o docente os formar, aparecem aqui e recebes uma notificação.
        </p>
      )}

      {project.description ? (
        <details className="sx-brief" open={!group}>
          <summary>Enunciado</summary>
          <div className="sx-brief-text">{project.description}</div>
        </details>
      ) : (
        <p className="sx-muted sx-small">O docente ainda não escreveu o enunciado deste projeto.</p>
      )}
    </article>
  );
}

/**
 * Separador "Projetos" do aluno (#137): os projetos de cada cadeira em que está inscrito,
 * com a data de entrega a cores, a notificação dos projetos com novidades (ponto azul)
 * e, ao abrir um projeto, o lobby do grupo, porque ficou nele e sugestões.
 *
 * @param {{ data: object | null, error?: string | null, myCompetencies?: Array, onOpen?: Function,
 *           onChatRead?: Function, onChanged?: Function, pollMs?: number }} props
 *   data: resposta de GET /students/{id}/projects; onOpen(contextId) quando abre um projeto com novidades;
 *   onChatRead depois de ler mensagens e onChanged depois de avaliar (para atualizar as notificações)
 */
export default function StudentProjects({
  data, error, myCompetencies, onOpen, onChatRead, onChanged, pollMs,
  selectedId: controlledId, onSelect, focusEvaluation,
}) {
  const [ownSelectedId, setOwnSelectedId] = useState(null);
  // O projeto aberto pode vir de fora (o aviso obrigatório da avaliação abre um projeto).
  const selectedId = controlledId !== undefined ? controlledId : ownSelectedId;
  const setSelectedId = onSelect ?? setOwnSelectedId;

  if (error) {
    return <p className="sx-error" role="alert">Não foi possível carregar os teus projetos ({error}).</p>;
  }
  if (!data) return <p className="sx-muted">A carregar os teus projetos…</p>;

  const entries = [
    ...data.courseUnits.flatMap((unit) => unit.projects.map((project) => ({ project, unit }))),
    ...data.otherProjects.map((project) => ({ project, unit: null })),
  ];
  const selected = entries.find((entry) => entry.project.contextId === selectedId);

  const select = (project) => {
    setSelectedId(project.contextId);
    if (project.unread) onOpen?.(project.contextId);
  };

  const sections = [
    ...data.courseUnits.map((unit) => ({ key: `u-${unit.id}`, unit, projects: unit.projects })),
    ...(data.otherProjects.length > 0
      ? [{ key: 'others', unit: null, projects: data.otherProjects }]
      : []),
  ];

  return (
    <div className="sx-projects">
      <aside className="sx-card sx-project-list" aria-labelledby="projects-title">
        <h1 id="projects-title">
          Projetos <UnreadBadge count={data.unreadCount + (data.unreadMessages ?? 0)} />
        </h1>
        <p className="sx-muted sx-small">Por cadeira em que estás inscrito.</p>

        {sections.length === 0 && (
          <p className="sx-muted sx-small">Ainda não estás inscrito em nenhuma cadeira.</p>
        )}

        {sections.map(({ key, unit, projects }) => (
          <section key={key} className="sx-unit" aria-label={unit ? `${unit.code} · ${unit.name}` : 'Outros projetos'}>
            <h2>
              {unit ? (
                <>
                  <span className="sx-unit-code mono">{unit.code}</span>
                  {unit.name}
                </>
              ) : 'Outros projetos'}
              <UnreadBadge count={projects.filter((p) => p.unread).length
                + projects.reduce((sum, p) => sum + (p.group?.unreadMessages ?? 0), 0)} />
            </h2>
            {unit && unitLabel(unit) && <p className="sx-muted sx-small">{unitLabel(unit)}</p>}
            <ProjectList projects={projects} selectedId={selectedId} onSelect={select} />
          </section>
        ))}
      </aside>

      <div className="sx-project-detail">
        {selected ? (
          <ProjectDetail
            project={selected.project}
            unit={selected.unit}
            myCompetencies={myCompetencies}
            onChatRead={onChatRead}
            onChanged={onChanged}
            pollMs={pollMs}
            focusEvaluation={focusEvaluation}
          />
        ) : (
          <div className="sx-card sx-project-placeholder">
            <p className="sx-muted">
              Escolhe um projeto para veres o teu grupo, porque ficaste nele e sugestões para o trabalho.
            </p>
          </div>
        )}
      </div>
    </div>
  );
}
