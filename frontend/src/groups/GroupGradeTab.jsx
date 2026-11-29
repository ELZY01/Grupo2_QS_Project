import { useState } from 'react';
import { PASS_GRADE, parseGrade, passed } from './grades.js';

const format = (value) => (value == null ? '' : String(value).replace('.', ','));

/**
 * Separador por cima de cada grupo na área do docente (#26), depois da data de entrega:
 * "Avaliação pendente" enquanto falta a nota de algum aluno, "Avaliado ✓" com todas.
 * Ao abrir, mostra os alunos com um campo de nota cada (0 a 20) e, logo ao escrever,
 * se fica Aprovado (9,5 ou mais) ou Reprovado. Pode colar-se uma coluna de notas (ex.: do Excel).
 *
 * @param {{ grades: { groupId: number, open: boolean, pending: boolean, students: Array }, onSave: Function }} props
 *   onSave(groupId, [{ studentId, grade }]) devolve o grupo atualizado
 */
export default function GroupGradeTab({ grades, onSave }) {
  const [openPanel, setOpenPanel] = useState(false);
  const [values, setValues] = useState(() =>
    Object.fromEntries(grades.students.map((s) => [s.studentId, format(s.grade)])));
  const [error, setError] = useState(null);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);

  if (!grades.open) return null;

  const change = (studentId, text) => {
    setSaved(false);
    setValues((current) => ({ ...current, [studentId]: text }));
  };

  // Colar várias notas (uma por linha, ou separadas por tabs/;) preenche os alunos seguintes.
  const paste = (index, event) => {
    const text = event.clipboardData?.getData('text') ?? '';
    const parts = text.split(/[\n\t;]+/).map((p) => p.trim()).filter(Boolean);
    if (parts.length < 2) return;
    event.preventDefault();
    setSaved(false);
    setValues((current) => {
      const next = { ...current };
      parts.forEach((part, offset) => {
        const student = grades.students[index + offset];
        if (student) next[student.studentId] = part;
      });
      return next;
    });
  };

  const invalid = grades.students.some((s) => values[s.studentId]?.trim() && parseGrade(values[s.studentId]) === null);

  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError(null);
    try {
      await onSave(grades.groupId, grades.students.map((s) => ({
        studentId: s.studentId,
        grade: values[s.studentId]?.trim() ? parseGrade(values[s.studentId]) : null,
      })));
      setSaved(true);
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="grade-tab-wrap">
      <button
        type="button"
        className={`grade-tab ${grades.pending ? 'pending' : 'done'}`}
        aria-expanded={openPanel}
        onClick={() => setOpenPanel((v) => !v)}
      >
        {grades.pending ? '⏳ Avaliação pendente' : '✓ Avaliado'}
      </button>

      {openPanel && (
        <form className="grade-panel" onSubmit={save} aria-label={`Notas do grupo ${grades.number}`}>
          <p className="grade-hint">Nota de 0 a 20. A partir de {format(PASS_GRADE)} fica aprovado.</p>
          <ul>
            {grades.students.map((s, index) => {
              const text = values[s.studentId] ?? '';
              const value = parseGrade(text);
              const result = text.trim() === '' ? null : value === null ? 'invalid' : passed(value) ? 'pass' : 'fail';
              return (
                <li key={s.studentId}>
                  <span className="grade-student">
                    {s.name}
                    <span className="grade-muted">
                      {s.studentNumber} · {s.evaluated ? 'avaliou os colegas ✓' : 'ainda não avaliou os colegas'}
                    </span>
                  </span>
                  <input
                    type="text"
                    inputMode="decimal"
                    value={text}
                    onChange={(e) => change(s.studentId, e.target.value)}
                    onPaste={(e) => paste(index, e)}
                    aria-label={`Nota de ${s.name}`}
                    placeholder="0–20"
                  />
                  <span className={`grade-result ${result ?? 'empty'}`} aria-live="polite">
                    {result === 'pass' && 'Aprovado'}
                    {result === 'fail' && 'Reprovado'}
                    {result === 'invalid' && 'Nota inválida'}
                    {result === null && 'Sem nota'}
                  </span>
                </li>
              );
            })}
          </ul>
          {error && <p className="grade-error" role="alert">{error}</p>}
          {saved && <p className="grade-saved" role="status">Notas lançadas. Os alunos veem-nas depois de avaliarem os colegas.</p>}
          <button type="submit" className="btn-primary" disabled={saving || invalid}>
            {saving ? 'A lançar…' : 'Lançar notas'}
          </button>
        </form>
      )}
    </div>
  );
}
