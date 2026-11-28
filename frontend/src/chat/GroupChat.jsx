import { useCallback, useEffect, useRef, useState } from 'react';
import { getAttachment, getMessages, reviewRequest, sendMessage } from '../api/chatApi';
import GiphyPicker from './GiphyPicker.jsx';
import './chat.css';

const EMOJIS = ['😀', '😂', '😍', '🥳', '👍', '👏', '🙏', '🔥', '💡', '✅', '❤️', '😅', '🤔', '😴', '🚀', '📌'];

const MAX_FILE = 10 * 1024 * 1024;

const formatTime = (value) =>
  new Date(value).toLocaleString('pt-PT', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });

const formatSize = (bytes) => (bytes >= 1024 * 1024
  ? `${(bytes / 1024 / 1024).toFixed(1).replace('.', ',')} MB`
  : `${Math.max(1, Math.round(bytes / 1024))} KB`);

/** Imagem ou GIF de uma mensagem: pedida com o token e mostrada a partir de um URL local. */
function AttachmentImage({ groupId, message }) {
  const [url, setUrl] = useState(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let objectUrl = null;
    let alive = true;
    getAttachment(groupId, message.id)
      .then((blob) => {
        if (!alive) return;
        objectUrl = URL.createObjectURL(blob);
        setUrl(objectUrl);
      })
      .catch(() => alive && setFailed(true));
    return () => {
      alive = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [groupId, message.id]);

  if (failed) return <span className="chat-file-error">Não foi possível abrir a imagem.</span>;
  if (!url) return <span className="chat-image-loading" aria-label="A carregar a imagem" />;
  return <img className="chat-image" src={url} alt={message.attachment.name} />;
}

/** Outro ficheiro: botão que descarrega com o token. */
function AttachmentFile({ groupId, message }) {
  const [error, setError] = useState(null);
  const download = async () => {
    setError(null);
    try {
      const blob = await getAttachment(groupId, message.id);
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = message.attachment.name;
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err.message);
    }
  };
  return (
    <>
      <button type="button" className="chat-file" onClick={download}>
        <span aria-hidden="true">📎</span> {message.attachment.name}
        <span className="chat-muted"> · {formatSize(message.attachment.size)}</span>
      </button>
      {error && <span className="chat-file-error">{error}</span>}
    </>
  );
}

function Bubble({ groupId, message, teacher, onReview }) {
  const pending = message.status === 'PENDING';
  const rejected = message.status === 'REJECTED';
  return (
    <li className={`chat-row ${message.mine ? 'mine' : ''}`}>
      <div className={`chat-bubble ${message.fromTeacher ? 'teacher' : ''} ${pending ? 'pending' : ''} ${rejected ? 'rejected' : ''}`}>
        {!message.mine && (
          <span className="chat-author">
            {message.authorName}
            {message.fromTeacher && <span className="chat-role">Docente</span>}
          </span>
        )}
        {message.body && <p className="chat-text">{message.body}</p>}
        {message.gifUrl && (
          <img className="chat-image" src={message.gifUrl} alt="GIF do GIPHY" loading="lazy" referrerPolicy="no-referrer" />
        )}
        {message.attachment && (message.attachment.image
          ? <AttachmentImage groupId={groupId} message={message} />
          : <AttachmentFile groupId={groupId} message={message} />)}
        <span className="chat-time">{formatTime(message.createdAt)}</span>
        {pending && !teacher && <span className="chat-status">Pedido enviado · à espera do docente</span>}
        {rejected && <span className="chat-status">Pedido recusado pelo docente</span>}
        {pending && teacher && (
          <span className="chat-review">
            <span className="chat-status">Pedido de {message.authorName}</span>
            <button type="button" className="chat-accept" onClick={() => onReview(message, true)}>Aceitar</button>
            <button type="button" className="chat-reject" onClick={() => onReview(message, false)}>Recusar</button>
          </span>
        )}
      </div>
    </li>
  );
}

/**
 * Um chat de grupo (#138).
 * - channel "students": só os alunos do grupo.
 * - channel "teacher": o grupo e o docente. Com o chat fechado (studentsCanWrite = false), a mensagem
 *   de um aluno vai como pedido, que o docente aceita ou recusa aqui mesmo.
 * Texto, emojis, GIFs e ficheiros (até 10 MB). Vai buscar mensagens novas a cada `pollMs`.
 *
 * @param {{ groupId: number, channel: 'teacher' | 'students', teacher?: boolean,
 *           studentsCanWrite?: boolean, onRead?: Function, pollMs?: number, label?: string }} props
 */
export default function GroupChat({
  groupId, channel, teacher = false, studentsCanWrite = true, onRead, pollMs = 4000, label,
}) {
  const [messages, setMessages] = useState(null);
  const [error, setError] = useState(null);
  const [text, setText] = useState('');
  const [file, setFile] = useState(null);
  const [sending, setSending] = useState(false);
  const [emojis, setEmojis] = useState(false);
  const [giphy, setGiphy] = useState(false);
  const list = useRef(null);
  const fileInput = useRef(null);
  const lastCount = useRef(0);
  const onReadRef = useRef(onRead);
  onReadRef.current = onRead;

  const asRequest = channel === 'teacher' && !teacher && !studentsCanWrite;
  // Com o chat fechado, o aluno só pode ter um pedido à espera de cada vez.
  const waiting = asRequest && (messages ?? []).some((m) => m.mine && m.status === 'PENDING');

  const load = useCallback(async () => {
    try {
      const result = await getMessages(groupId, channel);
      setMessages(result);
      setError(null);
      onReadRef.current?.();
    } catch (err) {
      setError(err.message);
    }
  }, [groupId, channel]);

  useEffect(() => {
    setMessages(null);
    load();
    if (!pollMs) return undefined;
    const id = setInterval(load, pollMs);
    return () => clearInterval(id);
  }, [load, pollMs]);

  // Desce até à última mensagem quando chegam mensagens novas.
  useEffect(() => {
    const count = messages?.length ?? 0;
    if (count !== lastCount.current && list.current) {
      list.current.scrollTop = list.current.scrollHeight;
    }
    lastCount.current = count;
  }, [messages]);

  const choose = (event) => {
    const chosen = event.target.files?.[0];
    event.target.value = '';
    if (!chosen) return;
    if (chosen.size > MAX_FILE) {
      setError('O ficheiro pode ter até 10 MB.');
      return;
    }
    setError(null);
    setFile(chosen);
  };

  const deliver = async (message) => {
    setSending(true);
    setError(null);
    try {
      const created = await sendMessage(groupId, channel, message);
      setMessages((current) => [...(current ?? []), created]);
      return true;
    } catch (err) {
      setError(err.message);
      return false;
    } finally {
      setSending(false);
    }
  };

  const send = async (event) => {
    event?.preventDefault();
    if ((!text.trim() && !file) || waiting) return;
    if (await deliver({ text: text.trim(), file })) {
      setText('');
      setFile(null);
      setEmojis(false);
    }
  };

  const pickGif = async (gif) => {
    if (await deliver({ gifUrl: gif.url })) setGiphy(false);
  };

  const review = async (message, accept) => {
    try {
      const updated = await reviewRequest(groupId, message.id, accept);
      setMessages((current) => current
        .map((m) => (m.id === updated.id ? updated : m))
        // O docente deixa de ver os pedidos que recusou.
        .filter((m) => m.status !== 'REJECTED' || m.mine));
      onReadRef.current?.();
    } catch (err) {
      setError(err.message);
    }
  };

  const keyDown = (event) => {
    if (event.key === 'Enter' && !event.shiftKey) send(event);
  };

  return (
    <section className="chat" aria-label={label ?? (channel === 'teacher' ? 'Chat com o docente' : 'Chat do grupo')}>
      {asRequest && (
        <p className="chat-banner" role="note">
          O docente fechou este chat: o que escreveres vai como <strong>pedido</strong>, e só aparece aos colegas
          quando o docente o aceitar.
        </p>
      )}

      <ol className="chat-list" ref={list} aria-live="polite">
        {messages === null && <li className="chat-empty">A carregar mensagens…</li>}
        {messages?.length === 0 && (
          <li className="chat-empty">Ainda não há mensagens. Diz olá! 👋</li>
        )}
        {messages?.map((message) => (
          <Bubble key={message.id} groupId={groupId} message={message} teacher={teacher} onReview={review} />
        ))}
      </ol>

      {error && <p className="chat-error" role="alert">{error}</p>}

      {file && (
        <p className="chat-chosen">
          <span aria-hidden="true">{file.type === 'image/gif' ? '🎞️' : '📎'}</span> {file.name}
          <span className="chat-muted"> · {formatSize(file.size)}</span>
          <button type="button" className="chat-link" onClick={() => setFile(null)}>Tirar</button>
        </p>
      )}

      {waiting && (
        <p className="chat-banner" role="status">
          Tens um pedido à espera do docente. Podes enviar outro quando ele o aceitar.
        </p>
      )}

      {giphy && !waiting && <GiphyPicker onPick={pickGif} />}

      {emojis && (
        <div className="chat-emojis" role="group" aria-label="Emojis">
          {EMOJIS.map((emoji) => (
            <button key={emoji} type="button" onClick={() => setText((t) => t + emoji)} aria-label={`Emoji ${emoji}`}>
              {emoji}
            </button>
          ))}
        </div>
      )}

      <form className="chat-composer" onSubmit={send}>
        <button type="button" className="chat-tool" onClick={() => setEmojis((v) => !v)} aria-label="Emojis"
          aria-pressed={emojis} disabled={waiting}>😊</button>
        <button type="button" className="chat-tool chat-gif" onClick={() => setGiphy((v) => !v)}
          aria-label="GIFs do GIPHY" aria-pressed={giphy} disabled={waiting}>GIF</button>
        <button type="button" className="chat-tool" onClick={() => fileInput.current?.click()}
          aria-label="Anexar ficheiro" disabled={waiting}>📎</button>
        <input ref={fileInput} type="file" hidden onChange={choose} data-testid="chat-file" />
        <textarea
          disabled={waiting}
          rows={1}
          value={text}
          onChange={(e) => setText(e.target.value)}
          onKeyDown={keyDown}
          placeholder={asRequest ? 'Escreve um pedido ao docente…' : 'Escreve uma mensagem…'}
          aria-label="Mensagem"
          maxLength={4000}
        />
        <button type="submit" className="btn-primary chat-send" disabled={waiting || sending || (!text.trim() && !file)}>
          {sending ? 'A enviar…' : asRequest ? 'Enviar pedido' : 'Enviar'}
        </button>
      </form>
    </section>
  );
}
