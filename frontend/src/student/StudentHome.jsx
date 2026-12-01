import { useCallback, useEffect, useRef, useState } from 'react';
import { getStudentProjects, getStudentProjectsUnread, markProjectSeen } from '../api/groupApi';
import { getProfile } from '../api/profileApi';
import AcademicHistory from '../components/AcademicHistory';
import CompetencyProfile from '../components/CompetencyProfile';
import '../components/StudentRecords.css';
import Mascot from '../mascot/Mascot.jsx';
import { AREAS, pickMascot } from '../mascot/mascot.js';
import EvaluationRequired from './EvaluationRequired.jsx';
import StudentProjects from './StudentProjects.jsx';
import { pendingEvaluations } from './projectStatus.js';
import UnreadBadge from './UnreadBadge.jsx';
import { useTabBar } from './useTabBar.js';

// O que cada área acrescenta ao Pix em cada nível (igual à folha de design).
const UNLOCKS = {
  ORG: { 2: 'manchas azuis', 3: 'corpo azul', 4: 'prancheta', 5: 'caneca de café' },
  TEMPO: { 2: 'crista laranja', 3: 'corpo amarelo', 4: 'relógio de bolso', 5: 'brilhos dourados' },
  PROG: { 2: 'faísca de código', 3: 'corpo verde-água e portátil', 4: 'monóculo', 5: 'cartola' },
  EQUIPA: { 2: 'corações na barriga', 3: 'corpo rosa', 4: 'cachecol', 5: 'balão de coração' },
};

const TABS = [
  { id: 'pix', label: 'O meu Pix' },
  { id: 'grades', label: 'As minhas cadeiras' },
  { id: 'projects', label: 'Projetos' },
  { id: 'profile', label: 'Como é calculado' },
];

/**
 * Página do estudante depois de o Pix nascer.
 */
export default function StudentHome({ studentId, onLogout }) {
  const [tab, setTab] = useState('pix');
  // Projeto aberto em "Projetos" e pedido para descer até à avaliação (aviso obrigatório, #26).
  const [selectedProject, setSelectedProject] = useState(null);
  const [focusEvaluation, setFocusEvaluation] = useState(0);
  const [profile, setProfile] = useState(null);
  const [error, setError] = useState(null);
  // Projetos (#137): carregados logo à entrada, para a notificação aparecer no separador.
  const [projects, setProjects] = useState(null);
  const [projectsError, setProjectsError] = useState(null);

  const load = useCallback(() => {
    getProfile(studentId)
      .then(setProfile)
      .catch((err) => setError(err.message));
  }, [studentId]);

  useEffect(() => {
    load();
  }, [load]);

  // Contadores da última lista carregada, para saber se há novidades.
  const counters = useRef(null);

  const reloadProjects = useCallback(() => {
    getStudentProjects(studentId)
      .then((data) => {
        counters.current = { unreadCount: data.unreadCount, unreadMessages: data.unreadMessages };
        setProjects(data);
        setProjectsError(null);
      })
      .catch((err) => setProjectsError(err.message));
  }, [studentId]);

  // A cada 20 s só pergunta os contadores (projetos e mensagens dos chats), que são baratos;
  // a lista completa calcula o perfil de cada colega e só se volta a carregar se eles mudarem.
  // Com o separador do browser escondido não pergunta nada; ao voltar, pergunta logo.
  useEffect(() => {
    reloadProjects();
    const check = () => {
      if (document.hidden || !counters.current) return;
      getStudentProjectsUnread(studentId)
        .then((now) => {
          const before = counters.current;
          if (before && (now.unreadCount !== before.unreadCount || now.unreadMessages !== before.unreadMessages)) {
            reloadProjects();
          }
        })
        .catch(() => {});
    };
    const id = setInterval(check, 20000);
    document.addEventListener('visibilitychange', check);
    return () => {
      clearInterval(id);
      document.removeEventListener('visibilitychange', check);
    };
  }, [reloadProjects, studentId]);

  // Abrir um projeto com novidades apaga a notificação (aqui e no backend).
  const openProject = (contextId) => {
    setProjects((current) => {
      if (!current) return current;
      const clear = (list) => list.map((p) => (p.contextId === contextId ? { ...p, unread: false } : p));
      return {
        ...current,
        unreadCount: Math.max(0, current.unreadCount - 1),
        courseUnits: current.courseUnits.map((u) => ({ ...u, projects: clear(u.projects) })),
        otherProjects: clear(current.otherProjects),
      };
    });
    markProjectSeen(studentId, contextId).catch(() => {});
  };

  const mascot = profile ? pickMascot(profile.competencies) : null;
  const navRef = useRef(null);
  const bar = useTabBar(navRef, tab);
  const firstName = profile?.studentName?.split(' ')[0] ?? '';

  return (
    <div className="sx-home">
      <header className="sx-topbar">
        <p className="sx-brand">StudyMatch</p>
        <nav className="sx-tabs" aria-label="A minha área" ref={navRef}>
          {TABS.map((t) => (
            <button
              key={t.id}
              type="button"
              className={tab === t.id ? 'active' : ''}
              aria-current={tab === t.id ? 'page' : undefined}
              onClick={() => setTab(t.id)}
            >
              {t.label}
              {t.id === 'projects' && (
                <UnreadBadge count={(projects?.unreadCount ?? 0) + (projects?.unreadMessages ?? 0)
                  + pendingEvaluations(projects).length} />
              )}
            </button>
          ))}
          {bar && (
            <span
              className="sx-tab-bar"
              aria-hidden="true"
              style={{ width: bar.width, transform: `translateX(${bar.left}px)` }}
            />
          )}
        </nav>
        <button type="button" className="sx-link" onClick={onLogout}>
          Sair
        </button>
      </header>

      <main className="sx-page view-enter" key={tab}>
        {error && (
          <p className="sx-error" role="alert">
            Não foi possível carregar o teu perfil ({error}).
          </p>
        )}

        {tab === 'pix' && profile && mascot && (
          <>
            <section className="sx-card sx-pix">
              <div className="sx-pix-art">
                <Mascot layers={mascot.layers} alt={`O teu Pix: ${mascot.area?.title ?? 'bebé'}`} size={190} />
              </div>
              <div className="sx-pix-text">
                <p className="sx-muted">Olá, {firstName}!</p>
                <h1>{mascot.area ? `O teu Pix é ${mascot.area.title}` : 'O teu Pix ainda é bebé'}</h1>
                <p className="sx-lead">
                  {mascot.area
                    ? `A cor vem da tua área mais forte (${mascot.area.label}). Os acessórios mostram as outras. Quando o administrador lançar as tuas notas, o Pix evolui.`
                    : 'Quando o administrador lançar as tuas notas, o Pix ganha cor e acessórios.'}
                </p>
                <button type="button" className="btn-primary" onClick={() => setTab('grades')}>
                  Ver as minhas cadeiras
                </button>
              </div>
            </section>

            <section className="sx-card sx-areas" aria-labelledby="areas-title">
              <div className="sx-areas-head">
                <h2 id="areas-title">Competências</h2>
                <p className="sx-muted sx-small">Cada nível acrescenta um acessório ao Pix.</p>
              </div>
              <ul className="sx-area-list">
                {Object.entries(AREAS).map(([code, area], row) => {
                  const level = mascot.levels[code] ?? 1;
                  const next = level < 5 ? UNLOCKS[code][level + 1] : null;
                  return (
                    <li key={code} className={`sx-area sx-area-${area.key}`} style={{ '--row': row }}>
                      <span className="sx-area-name">
                        <span className="sx-area-swatch" aria-hidden="true" />
                        {area.label}
                      </span>
                      <span className="sx-dots" role="img" aria-label={`Nível ${level} de 5`}>
                        {[1, 2, 3, 4, 5].map((n) => (
                          <span key={n} className={n <= level ? 'on' : ''} style={{ '--n': n }} />
                        ))}
                      </span>
                      <span className="sx-level mono">{level}/5</span>
                      <span className="sx-area-next">
                        {next ? (
                          <>
                            Nível {level + 1}: <strong>{next}</strong>
                          </>
                        ) : (
                          'Todos os acessórios desbloqueados'
                        )}
                      </span>
                    </li>
                  );
                })}
              </ul>
            </section>
          </>
        )}

        {tab === 'grades' && (
          <AcademicHistory studentId={studentId} readOnly />
        )}

        {tab === 'projects' && (
          <StudentProjects
            data={projects}
            error={projectsError}
            myCompetencies={profile?.competencies}
            onOpen={openProject}
            onChatRead={reloadProjects}
            onChanged={reloadProjects}
            selectedId={selectedProject}
            onSelect={setSelectedProject}
            focusEvaluation={focusEvaluation}
          />
        )}

        {tab === 'profile' && <CompetencyProfile studentId={studentId} />}
      </main>

      {/* Avaliação obrigatória: só desaparece quando o aluno está no projeto a avaliar. */}
      <EvaluationRequired
        projects={pendingEvaluations(projects).filter(
          (p) => !(tab === 'projects' && selectedProject === p.contextId),
        )}
        onEvaluate={(contextId) => {
          setTab('projects');
          setSelectedProject(contextId);
          const project = pendingEvaluations(projects).find((p) => p.contextId === contextId);
          if (project?.unread) openProject(contextId);
          setFocusEvaluation((n) => n + 1);
        }}
        onLogout={onLogout}
      />
    </div>
  );
}
