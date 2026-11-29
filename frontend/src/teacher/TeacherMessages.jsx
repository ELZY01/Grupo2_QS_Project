import { useCallback, useEffect, useState } from 'react';
import { getTeacherChats, setStudentsCanWrite } from '../api/chatApi';
import GroupChat from '../chat/GroupChat.jsx';

/**
 * Separador "Mensagens" do docente (#138): o chat de cada grupo da UC com o docente.
 * O docente escolhe se os alunos podem escrever; com o chat fechado, as mensagens dos alunos
 * chegam como pedidos, que aceita ou recusa no próprio chat.
 *
 * @param {{ courseUnitId: number, pollMs?: number }} props
 */
export default function TeacherMessages({ courseUnitId, pollMs = 10000 }) {
  const [chats, setChats] = useState(null);
  const [error, setError] = useState(null);
  const [selectedId, setSelectedId] = useState(null);
  const [saving, setSaving] = useState(false);

  const load = useCallback(() => {
    getTeacherChats(courseUnitId)
      .then((list) => {
        setChats(list);
        setError(null);
      })
      .catch((err) => setError(err.message));
  }, [courseUnitId]);

  useEffect(() => {
    load();
    if (!pollMs) return undefined;
    const id = setInterval(load, pollMs);
    return () => clearInterval(id);
  }, [load, pollMs]);

  if (error && !chats) return <p className="teacher-error" role="alert">{error}</p>;
  if (!chats) return <p>A carregar mensagens…</p>;
  if (chats.length === 0) {
    return (
      <div className="card teacher-empty">
        <p>Ainda não há grupos nesta UC. Quando formares grupos num trabalho, o chat de cada grupo aparece aqui.</p>
      </div>
    );
  }

  const selected = chats.find((c) => c.groupId === selectedId);
  const projects = [...new Map(chats.map((c) => [c.contextId, c.projectName])).entries()];

  const toggle = async () => {
    setSaving(true);
    try {
      const overview = await setStudentsCanWrite(selected.groupId, !selected.studentsCanWrite);
      setChats((list) => list.map((c) => (c.groupId === selected.groupId
        ? { ...c, studentsCanWrite: overview.studentsCanWrite }
        : c)));
    } catch (err) {
      setError(err.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <section className="msg-layout">
      <nav className="card msg-list" aria-label="Chats dos grupos">
        {projects.map(([contextId, name]) => (
          <div key={contextId} className="msg-project">
            <h2>{name}</h2>
            <ul>
              {chats.filter((c) => c.contextId === contextId).map((c) => (
                <li key={c.groupId}>
                  <button
                    type="button"
                    className={c.groupId === selectedId ? 'active' : ''}
                    aria-current={c.groupId === selectedId ? 'true' : undefined}
                    onClick={() => setSelectedId(c.groupId)}
                  >
                    <span className="msg-group">
                      Grupo {c.groupNumber}
                      {c.unread > 0 && (
                        <span className="msg-badge" role="img" aria-label={`${c.unread} mensagens novas`}>{c.unread}</span>
                      )}
                      {c.pendingRequests > 0 && (
                        <span className="msg-requests">
                          {c.pendingRequests === 1 ? '1 pedido' : `${c.pendingRequests} pedidos`}
                        </span>
                      )}
                    </span>
                    <span className="msg-members">{c.members.join(', ')}</span>
                  </button>
                </li>
              ))}
            </ul>
          </div>
        ))}
      </nav>

      {selected ? (
        <div className="card msg-detail">
          <header className="msg-head">
            <div>
              <h2>{selected.projectName} · Grupo {selected.groupNumber}</h2>
              <p className="msg-members">{selected.members.join(', ')}</p>
            </div>
            <label className="msg-switch">
              <input type="checkbox" role="switch" checked={selected.studentsCanWrite} onChange={toggle}
                disabled={saving} />
              <span>
                {selected.studentsCanWrite
                  ? 'Os alunos podem escrever'
                  : 'Chat fechado: as mensagens dos alunos chegam como pedidos'}
              </span>
            </label>
          </header>
          {error && <p className="teacher-error" role="alert">{error}</p>}
          <GroupChat
            key={selected.groupId}
            groupId={selected.groupId}
            channel="teacher"
            teacher
            studentsCanWrite={selected.studentsCanWrite}
            onRead={load}
            label={`Chat do grupo ${selected.groupNumber} com o docente`}
          />
        </div>
      ) : (
        <div className="card msg-detail msg-placeholder">
          <p>Escolhe um grupo para abrir o chat.</p>
        </div>
      )}
    </section>
  );
}
