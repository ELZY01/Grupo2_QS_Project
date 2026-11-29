import { useEffect, useState } from 'react';
import { getEvaluation, submitEvaluation } from '../api/chatApi';
import { AREAS } from '../mascot/mascot.js';

const SCORES = [1, 2, 3, 4, 5];
const SCORE_LABEL = { 1: 'Muito fraco', 2: 'Fraco', 3: 'Razoável', 4: 'Bom', 5: 'Excelente' };

/**
 * Avaliação entre pares no fim do trabalho (#26): uma nota de 1 a 5 por área a cada colega.
 * É anónima e pode ser mudada enquanto estiver aberta. A média dos colegas pesa 20% no nível
 * de cada área do perfil (pode subir ou descer).
 *
 * @param {{ groupId: number, onSaved?: Function }} props
 */
export default function PeerEvaluationForm({ groupId, onSaved }) {
  const [form, setForm] = useState(null);
  const [scores, setScores] = useState({});
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    getEvaluation(groupId)
      .then((result) => {
        setForm(result);
        setScores(Object.fromEntries(result.colleagues.map((c) => [c.id, { ...c.scores }])));
      })
      .catch((err) => setError(err.message));
  }, [groupId]);

  if (error && !form) return <p className="sx-error" role="alert">{error}</p>;
  if (!form) return <p className="sx-muted sx-small">A abrir a avaliação…</p>;

  if (!form.open) {
    return (
      <p className="sx-group-pending">
        A avaliação dos colegas abre quando o docente terminar o projeto ou depois da data de entrega.
      </p>
    );
  }

  const complete = form.colleagues.every((c) => form.areas.every((a) => scores[c.id]?.[a.code]));

  const pick = (colleagueId, code, score) => {
    setSaved(false);
    setScores((current) => ({ ...current, [colleagueId]: { ...current[colleagueId], [code]: score } }));
  };

  const submit = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError(null);
    try {
      const result = await submitEvaluation(groupId, form.colleagues.map((c) => ({
        studentId: c.id,
        scores: scores[c.id],
      })));
      setForm(result);
      setSaved(true);
      onSaved?.();
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <form className="sx-eval" onSubmit={submit} aria-label="Avaliação dos colegas">
      <p className="sx-muted sx-small">
        Dá a cada colega uma nota de 1 a 5 em cada área. É anónima: ninguém vê o que deste, só médias.
        A média que os colegas te dão pesa 20% no nível de cada área do teu perfil.
      </p>

      {form.colleagues.map((colleague) => (
        <fieldset key={colleague.id} className="sx-eval-colleague">
          <legend>{colleague.name}</legend>
          {form.areas.map((area) => {
            const info = AREAS[area.code];
            const value = scores[colleague.id]?.[area.code];
            return (
              <div key={area.code} className={`sx-eval-row ${info ? `sx-area-${info.key}` : ''}`}>
                <span className="sx-area-name">
                  <span className="sx-area-swatch" aria-hidden="true" />
                  {area.name}
                </span>
                <span className="sx-eval-scores" role="radiogroup" aria-label={`${colleague.name}: ${area.name}`}>
                  {SCORES.map((score) => (
                    <button
                      key={score}
                      type="button"
                      role="radio"
                      aria-checked={value === score}
                      aria-label={`${score} (${SCORE_LABEL[score]})`}
                      className={value === score ? 'on' : ''}
                      onClick={() => pick(colleague.id, area.code, score)}
                    >
                      {score}
                    </button>
                  ))}
                </span>
              </div>
            );
          })}
        </fieldset>
      ))}

      {error && <p className="sx-error" role="alert">{error}</p>}
      {saved && (
        <p className="sx-eval-saved" role="status">
          Avaliação guardada ✓. Podes mudá-la enquanto estiver aberta.
        </p>
      )}

      <div className="sx-eval-actions">
        <button type="submit" className="btn-primary" disabled={!complete || saving}>
          {saving ? 'A guardar…' : form.done ? 'Atualizar avaliação' : 'Enviar avaliação'}
        </button>
        <span className="sx-muted sx-small">
          {form.evaluatorsOfMe === 1 ? '1 colega já te avaliou.' : `${form.evaluatorsOfMe} colegas já te avaliaram.`}
        </span>
      </div>
    </form>
  );
}
