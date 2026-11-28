import { useCallback, useEffect, useState } from 'react';
import { getProfile } from '../api/profileApi';
import Mascot from '../mascot/Mascot.jsx';
import { pickMascot } from '../mascot/mascot.js';

const ORIGIN = {
  QUIZ: { label: 'Quiz', text: 'Vem só do quiz inicial: ainda não há notas nas UCs desta competência.' },
  HISTORY: { label: 'Histórico', text: 'Vem só das notas: o quiz já não conta para esta competência.' },
  HISTORY_NO_QUIZ: { label: 'Histórico', text: 'Vem só das notas, porque ainda não fizeste o quiz inicial.' },
  MIXED: { label: 'Misto', text: 'Combina o quiz inicial com as notas das UCs.' },
  NO_DATA: { label: 'Sem dados', text: 'Ainda não há quiz nem notas para calcular esta competência.' },
};

const decimal = (value) =>
  value == null ? '—' : value.toLocaleString('pt-PT', { minimumFractionDigits: 1, maximumFractionDigits: 1 });
const percent = (value) => `${Math.round(value * 100)}%`;

/**
 * Perfil de competências de um estudante e a explicação de cada nível
 * (Issue #50, UC07 e US16).
 *
 * @param {number} studentId estudante selecionado
 * @param {number} refreshKey muda quando o histórico é alterado, para recalcular o perfil
 */
/**
 * @param {boolean} forStudent true quando é o próprio aluno a ver (textos na 2.ª pessoa);
 *                             false para o docente (textos sobre "este aluno").
 */
export default function CompetencyProfile({ studentId, refreshKey = 0, forStudent = true }) {
  const [profile, setProfile] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      setProfile(await getProfile(studentId));
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }, [studentId]);

  useEffect(() => {
    load();
  }, [load, refreshKey]);

  return (
    <section className="record-card" aria-labelledby="profile-title">
      <h3 id="profile-title">Perfil de competências</h3>

      {loading && !profile && <p className="loading">A calcular o perfil…</p>}

      {error && (
        <p className="record-error" role="alert">
          Não foi possível carregar o perfil ({error}).
        </p>
      )}

      {profile && !error && (
        <>
          <ProfileMascot competencies={profile.competencies} name={profile.studentName} forStudent={forStudent} />

          <p className="profile-summary">
            {profile.completedCourseUnits} UC(s) concluída(s) ·{' '}
            {profile.quizCompleted ? (
              <>
                o quiz conta <strong>{percent(profile.quizWeight)}</strong> no perfil
              </>
            ) : (
              'sem quiz feito, o perfil vem só das notas'
            )}
          </p>

          {!profile.quizCompleted && (
            <p className="profile-hint">
              {forStudent
                ? 'Ainda não respondeste ao quiz inicial. Faz o quiz para teres um perfil desde já.'
                : 'Este aluno ainda não respondeu ao quiz inicial.'}
            </p>
          )}

          <ul className="competency-list">
            {profile.competencies.map((c) => (
              <CompetencyItem key={c.code} competency={c} quizCompleted={profile.quizCompleted} />
            ))}
          </ul>
        </>
      )}
    </section>
  );
}

function ProfileMascot({ competencies, name, forStudent }) {
  const mascot = pickMascot(competencies);
  const text = mascot.area
    ? `Pix ${mascot.area.title} · nível ${mascot.level}`
    : 'Pix ainda é bebé';
  const hint = mascot.area
    ? mascot.tie
      ? 'Tens mais do que uma área no topo: a cor vem da primeira e os acessórios mostram todas.'
      : `A cor vem da ${forStudent ? 'tua ' : ''}área mais forte (${mascot.area.label}); os acessórios mostram as outras.`
    : forStudent
      ? 'Faz o quiz ou regista notas para o Pix evoluir.'
      : 'Ainda não há quiz nem notas para o Pix evoluir.';

  return (
    <div className="profile-mascot">
      <Mascot layers={mascot.layers} alt={`Mascote de ${name}: ${text}`} size={110} />
      <div>
        <p className="profile-mascot-title">{text}</p>
        <p className="profile-mascot-hint">{hint}</p>
      </div>
    </div>
  );
}

function CompetencyItem({ competency: c, quizCompleted }) {
  // Sem quiz feito, "Histórico" não pode dizer que o quiz deixou de contar (#89).
  const key = c.origin === 'HISTORY' && !quizCompleted ? 'HISTORY_NO_QUIZ' : c.origin;
  const origin = ORIGIN[key] ?? ORIGIN.NO_DATA;
  const noData = c.origin === 'NO_DATA' || c.level == null;
  const width = noData ? 0 : Math.max(0, Math.min(100, (c.level / 5) * 100));

  return (
    <li className={`competency competency-area-${c.code?.toLowerCase()}`}>
      <details>
        <summary>
          <span className="competency-name">{c.name}</span>
          <span className="competency-bar" aria-hidden="true">
            <span style={{ width: `${width}%` }} />
          </span>
          <span className="competency-level">{noData ? '—' : `${decimal(c.level)} / 5`}</span>
          <span className={`origin origin-${c.origin.toLowerCase()}`}>{origin.label}</span>
        </summary>

        <div className="competency-detail">
          <p>{origin.text}</p>

          {noData ? (
            <p className="profile-hint">
              Para teres um nível aqui, faz o quiz inicial ou regista notas nas UCs desta competência.
            </p>
          ) : (
            <>
              <dl className="competency-facts">
                <dt>Quiz</dt>
                <dd>
                  {decimal(c.quizLevel)} · conta {percent(c.quizWeight)}
                </dd>
                <dt>Notas</dt>
                <dd>
                  {decimal(c.historyLevel)} · conta {percent(1 - c.quizWeight)}
                </dd>
                {c.peerLevel != null && (
                  <>
                    <dt>Colegas</dt>
                    <dd>
                      {decimal(c.peerLevel)} · {c.peerEvaluators === 1 ? '1 colega' : `${c.peerEvaluators} colegas`}
                      {' '}· conta 20% (o nível passou de {decimal(c.levelBeforePeers)} para {decimal(c.level)})
                    </dd>
                  </>
                )}
              </dl>

              {c.contributions.length > 0 && (
                <div className="record-table-wrap">
                  <table className="record-table">
                    <caption>UCs que contam para esta competência</caption>
                    <thead>
                      <tr>
                        <th>UC</th>
                        <th>Melhor nota</th>
                        <th>Nível (1–5)</th>
                        <th>Peso</th>
                        <th>Parte do nível</th>
                      </tr>
                    </thead>
                    <tbody>
                      {c.contributions.map((u) => (
                        <tr key={u.courseUnitCode}>
                          <td>
                            {u.courseUnitCode} · {u.courseUnitName}
                          </td>
                          <td>{u.grade}</td>
                          <td>{decimal(u.gradeLevel)}</td>
                          <td>{decimal(u.weight)}</td>
                          <td>{percent(u.share)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}
        </div>
      </details>
    </li>
  );
}
