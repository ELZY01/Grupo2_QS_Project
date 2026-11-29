import { useCallback, useEffect, useState } from 'react';
import { getChat } from '../api/chatApi';
import GroupChat from '../chat/GroupChat.jsx';
import UnreadBadge from './UnreadBadge.jsx';

/**
 * Chats do grupo no projeto do aluno (#138): "Grupo" (só os alunos) e "Docente"
 * (o grupo e o docente da UC), cada um com o contador de mensagens novas.
 *
 * @param {{ groupId: number, onRead?: Function, pollMs?: number }} props
 *   onRead: chamado depois de ler mensagens (para atualizar a notificação do separador)
 */
export default function ProjectChats({ groupId, onRead, pollMs }) {
  const [overview, setOverview] = useState(null);
  const [channel, setChannel] = useState('students');
  const [error, setError] = useState(null);

  const refresh = useCallback(() => {
    getChat(groupId)
      .then(setOverview)
      .catch((err) => setError(err.message));
  }, [groupId]);

  useEffect(() => {
    refresh();
  }, [refresh]);

  const read = useCallback(() => {
    refresh();
    onRead?.();
  }, [refresh, onRead]);

  if (error) return <p className="sx-error" role="alert">{error}</p>;
  if (!overview) return <p className="sx-muted sx-small">A abrir os chats…</p>;

  const tabs = [
    { id: 'students', label: 'Grupo', unread: overview.unreadStudents, show: overview.studentsChannel },
    { id: 'teacher', label: 'Docente', unread: overview.unreadTeacher, show: overview.teacherChannel },
  ].filter((tab) => tab.show);
  const current = tabs.some((tab) => tab.id === channel) ? channel : tabs[0]?.id;

  return (
    <div className="sx-chats">
      <div className="sx-chat-tabs" role="tablist" aria-label="Chats do grupo">
        {tabs.map((tab) => (
          <button
            key={tab.id}
            type="button"
            role="tab"
            aria-selected={current === tab.id}
            className={current === tab.id ? 'active' : ''}
            onClick={() => setChannel(tab.id)}
          >
            {tab.label}
            <UnreadBadge count={tab.unread} />
          </button>
        ))}
      </div>
      {current && (
        <GroupChat
          key={current}
          groupId={groupId}
          channel={current}
          studentsCanWrite={overview.studentsCanWrite}
          onRead={read}
          pollMs={pollMs}
          label={current === 'teacher' ? 'Chat com o docente' : 'Chat do grupo'}
        />
      )}
    </div>
  );
}
