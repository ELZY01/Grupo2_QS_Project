import { useEffect, useMemo, useRef, useState } from 'react';
import { importDocumentText, teacherGroupApi } from '../api/groupApi';
import { getCourseUnitStudents } from '../api/teacherApi';
import { GROUP_SIZE_OPTIONS, describeGroupSize } from '../groups/groupPlan.js';

const ACCEPTED = '.pdf,.docx,.txt,.md';

const formatDueDate = (value) =>
  value ? new Date(`${value}T00:00:00`).toLocaleDateString('pt-PT', { day: 'numeric', month: 'long', year: 'numeric' }) : null;

/** Valores do formulário a partir de um trabalho (contexto de grupos). */
function toForm(work) {
  return {
    name: work.name ?? '',
    dueDate: work.dueDate ?? '',
    groupSize: work.groupSize ? String(work.groupSize) : '',
    description: work.description ?? '',
  };
}

/**
 * Separador "Trabalho" da área do docente (#106): a informação de cada trabalho da UC.
 * O docente escreve o enunciado ou importa-o de um PDF, Word (.docx) ou TXT (o texto vai
 * para o editor, para rever antes de guardar), e escolhe a data de entrega e quantos alunos
 * quer por grupo. Os alunos veem tudo isto em "O meu grupo" (#137).
 *
 * Um trabalho é um contexto de grupos: o que se cria aqui aparece no separador "Grupos".
 *
 * @param {{ courseUnitId: number }} props
 */
export default function CourseUnitWork({ courseUnitId }) {
  const api = useMemo(() => teacherGroupApi(courseUnitId), [courseUnitId]);
  const [works, setWorks] = useState(null);
  const [loadError, setLoadError] = useState(null);
  const [selectedId, setSelectedId] = useState(null);
  const [form, setForm] = useState(null);

  const [newName, setNewName] = useState('');
  const [creating, setCreating] = useState(false);
  const [createError, setCreateError] = useState(null);

  const [saving, setSaving] = useState(false);
  const [finishing, setFinishing] = useState(false);
  const [importing, setImporting] = useState(false);
  const [error, setError] = useState(null);
  const [notice, setNotice] = useState(null);
  const [undoText, setUndoText] = useState(null);
  const fileInput = useRef(null);

  useEffect(() => {
    api.list()
      .then((list) => {
        setWorks(list);
        if (list.length > 0) {
          setSelectedId(list[0].id);
          setForm(toForm(list[0]));
        }
      })
      .catch((err) => setLoadError(err.message));
  }, [api]);

  const selected = works?.find((w) => w.id === selectedId) ?? null;
  const dirty = selected && form && JSON.stringify(toForm(selected)) !== JSON.stringify(form);

  const choose = (work) => {
    setSelectedId(work.id);
    setForm(toForm(work));
    setError(null);
    setNotice(null);
    setUndoText(null);
  };

  const change = (field) => (event) => setForm((f) => ({ ...f, [field]: event.target.value }));

  const handleCreate = async (event) => {
    event.preventDefault();
    setCreateError(null);
    if (!newName.trim()) {
      setCreateError('Indica o nome do trabalho.');
      return;
    }
    setCreating(true);
    try {
      // Todos os alunos inscritos na UC ficam elegíveis; no separador "Grupos" escolhem-se outros.
      const students = await getCourseUnitStudents(courseUnitId);
      if (students.length === 0) {
        setCreateError('Ainda não há alunos inscritos nesta UC.');
        return;
      }
      const created = await api.create({ name: newName.trim(), studentIds: students.map((s) => s.id) });
      setWorks((list) => [created, ...(list ?? [])]);
      setNewName('');
      choose(created);
      setNotice('Trabalho criado. Escreve ou importa o enunciado e carrega em Guardar.');
    } catch (err) {
      setCreateError(err.message);
    } finally {
      setCreating(false);
    }
  };

  const handleImport = async (event) => {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) return;
    setImporting(true);
    setError(null);
    setNotice(null);
    try {
      const result = await importDocumentText(file);
      setUndoText(form.description);
      setForm((f) => ({ ...f, description: result.text }));
      setNotice(
        `Texto importado de ${result.fileName ?? file.name}. Revê-o e carrega em Guardar.`
        + (result.truncated ? ' O documento era muito grande e só entrou o início.' : ''),
      );
    } catch (err) {
      setError(err.message);
    } finally {
      setImporting(false);
    }
  };

  const handleUndo = () => {
    setForm((f) => ({ ...f, description: undoText ?? '' }));
    setUndoText(null);
    setNotice('Voltou o texto que estava antes da importação.');
  };

  const handleSave = async (event) => {
    event.preventDefault();
    setError(null);
    setNotice(null);
    if (!form.name.trim()) {
      setError('Indica o nome do trabalho.');
      return;
    }
    setSaving(true);
    try {
      const saved = await api.updateContext(selected.id, {
        name: form.name.trim(),
        description: form.description.trim() ? form.description : null,
        dueDate: form.dueDate || null,
        groupSize: form.groupSize ? Number(form.groupSize) : null,
      });
      setWorks((list) => list.map((w) => (w.id === saved.id ? saved : w)));
      setForm(toForm(saved));
      setUndoText(null);
      setNotice('Informação do trabalho guardada. Os alunos já a veem em “O meu grupo”.');
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  // Terminar o projeto abre a avaliação entre pares (#26); reabrir fecha-a.
  const handleFinish = async () => {
    setFinishing(true);
    setError(null);
    setNotice(null);
    try {
      const saved = selected.finishedAt ? await api.reopen(selected.id) : await api.finish(selected.id);
      setWorks((list) => list.map((w) => (w.id === saved.id ? saved : w)));
      setNotice(saved.finishedAt
        ? 'Projeto terminado: os alunos já podem avaliar os colegas em “Projetos”.'
        : 'Projeto reaberto: a avaliação entre pares fechou.');
    } catch (err) {
      setError(err.message);
    } finally {
      setFinishing(false);
    }
  };

  if (loadError) return <p className="teacher-error" role="alert">{loadError}</p>;
  if (!works) return <p>A carregar trabalhos…</p>;

  return (
    <section className="work-layout">
      <div className="card work-list">
        <h2>Trabalhos</h2>
        {works.length === 0 ? (
          <p className="work-muted">Ainda não há trabalhos nesta UC.</p>
        ) : (
          <ul>
            {works.map((w) => (
              <li key={w.id}>
                <button
                  type="button"
                  className={w.id === selectedId ? 'active' : ''}
                  aria-current={w.id === selectedId ? 'true' : undefined}
                  onClick={() => choose(w)}
                >
                  <span className="work-list-name">{w.name}</span>
                  <span className="work-muted">
                    {w.dueDate ? `Entrega a ${formatDueDate(w.dueDate)}` : 'Sem data de entrega'}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        )}

        <form className="work-new" onSubmit={handleCreate} aria-label="Novo trabalho">
          <label>
            Novo trabalho
            <input
              type="text"
              value={newName}
              onChange={(e) => setNewName(e.target.value)}
              placeholder="ex.: Projeto final"
            />
          </label>
          {createError && <p className="teacher-error" role="alert">{createError}</p>}
          <button type="submit" disabled={creating}>{creating ? 'A criar…' : 'Criar trabalho'}</button>
        </form>
      </div>

      {selected && form ? (
        <form className="card work-editor" onSubmit={handleSave} aria-label="Informação do trabalho">
          <header className="work-editor-header">
            <h2>{selected.name}</h2>
            <p className="work-muted">
              {[
                `${selected.studentCount} alunos`,
                describeGroupSize(selected.groupSize),
                selected.generationNumber ? 'grupos feitos' : 'grupos por fazer',
              ].join(' · ')}
            </p>
            <div className="work-finish">
              <span className={`work-state ${selected.finishedAt ? 'done' : ''}`}>
                {selected.finishedAt
                  ? `Terminado a ${new Date(selected.finishedAt).toLocaleDateString('pt-PT')} · avaliação entre pares aberta`
                  : 'Em curso'}
              </span>
              <button type="button" onClick={handleFinish} disabled={finishing}>
                {finishing ? 'A guardar…' : selected.finishedAt ? 'Reabrir projeto' : 'Terminar projeto e abrir avaliação'}
              </button>
            </div>
          </header>

          <label>
            Nome do trabalho
            <input type="text" value={form.name} onChange={change('name')} maxLength={255} />
          </label>

          <div className="work-row">
            <label>
              Data de entrega
              <input type="date" value={form.dueDate} onChange={change('dueDate')} />
            </label>
            <label>
              Alunos por grupo
              <select value={form.groupSize} onChange={change('groupSize')}>
                {GROUP_SIZE_OPTIONS.map((o) => (
                  <option key={o.value} value={o.value}>{o.label}</option>
                ))}
              </select>
            </label>
          </div>

          <div className="work-brief">
            <div className="work-brief-bar">
              <span id="brief-label">Enunciado</span>
              <span className="work-muted">{form.description.length.toLocaleString('pt-PT')} caracteres</span>
              <button
                type="button"
                onClick={() => fileInput.current?.click()}
                disabled={importing}
              >
                {importing ? 'A ler o ficheiro…' : 'Importar PDF, Word ou TXT'}
              </button>
              <input
                ref={fileInput}
                type="file"
                accept={ACCEPTED}
                onChange={handleImport}
                hidden
                data-testid="brief-file"
              />
            </div>
            <textarea
              aria-labelledby="brief-label"
              value={form.description}
              onChange={change('description')}
              rows={16}
              placeholder="Objetivos, entregáveis, critérios de avaliação, datas intermédias…"
            />
          </div>

          {notice && (
            <p className="work-notice" role="status">
              {notice}
              {undoText !== null && (
                <button type="button" className="work-link" onClick={handleUndo}>Desfazer</button>
              )}
            </p>
          )}
          {error && <p className="teacher-error" role="alert">{error}</p>}

          <div className="work-actions">
            <button type="submit" className="btn-primary" disabled={saving || !dirty}>
              {saving ? 'A guardar…' : 'Guardar'}
            </button>
            {dirty && <span className="work-muted">Há alterações por guardar.</span>}
          </div>
        </form>
      ) : (
        <div className="card work-editor">
          <p className="work-muted">Cria um trabalho para escrever o enunciado e escolher os grupos.</p>
        </div>
      )}
    </section>
  );
}
