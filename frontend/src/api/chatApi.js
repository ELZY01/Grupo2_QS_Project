import { API_URL, HttpError, apiFetch, request } from './http';

// Chats dos grupos (#138) e avaliação entre pares (#26).

const ERRORS = {
  400: 'Pedido inválido.',
  403: 'Não fazes parte deste grupo.',
  404: 'Grupo ou mensagem não encontrados.',
  409: 'Este pedido já foi respondido.',
};

const chat = (groupId) => `/chat/groups/${groupId}`;

const json = (method, body) => ({
  method,
  headers: { 'Content-Type': 'application/json' },
  body: JSON.stringify(body),
});

/** GET /api/chat/groups/{id} — resumo: projeto, membros, se os alunos podem escrever, novidades e pedidos. */
export function getChat(groupId) {
  return request(chat(groupId), {}, ERRORS);
}

/**
 * GET /api/chat/groups/{id}/{channel}/messages — as últimas mensagens (também marca como lido).
 * @param {'teacher' | 'students'} channel
 */
export function getMessages(groupId, channel) {
  return request(`${chat(groupId)}/${channel}/messages`, {}, ERRORS);
}

/**
 * POST /api/chat/groups/{id}/{channel}/messages (multipart) — texto, ficheiro ou os dois.
 * @param {{ text?: string, file?: File, gifUrl?: string }} message (gifUrl: GIF do GIPHY)
 */
export function sendMessage(groupId, channel, { text, file, gifUrl }) {
  const body = new FormData();
  if (text) body.append('text', text);
  if (file) body.append('file', file);
  if (gifUrl) body.append('gifUrl', gifUrl);
  return request(`${chat(groupId)}/${channel}/messages`, { method: 'POST', body }, {
    ...ERRORS,
    413: 'O ficheiro é demasiado grande (máximo 10 MB).',
  });
}

/** PUT /api/chat/groups/{id}/settings — o docente abre ou fecha o chat aos alunos. */
export function setStudentsCanWrite(groupId, studentsCanWrite) {
  return request(`${chat(groupId)}/settings`, json('PUT', { studentsCanWrite }), ERRORS);
}

/** POST .../requests/{messageId}/accept|reject — o docente responde a um pedido. */
export function reviewRequest(groupId, messageId, accept) {
  return request(`${chat(groupId)}/requests/${messageId}/${accept ? 'accept' : 'reject'}`, { method: 'POST' }, ERRORS);
}

/**
 * GET .../messages/{messageId}/attachment — o ficheiro, como Blob.
 * Não pode ser um <img src> direto porque o pedido precisa do token.
 */
export async function getAttachment(groupId, messageId) {
  const response = await apiFetch(`${API_URL}/api${chat(groupId)}/messages/${messageId}/attachment`);
  if (!response.ok) throw new HttpError(response.status, 'Não foi possível abrir o ficheiro.');
  return response.blob();
}

/**
 * GET /api/gifs?q=… — GIFs do GIPHY (sem texto, os em alta).
 * @returns {Promise<{ enabled: boolean, gifs: Array<{ id, title, url, previewUrl, width, height }> }>}
 */
export function searchGifs(query) {
  const q = query?.trim();
  return request(q ? `/gifs?q=${encodeURIComponent(q)}` : '/gifs', {}, {
    503: 'O GIPHY não respondeu. Tenta outra vez.',
  });
}

/** GET /api/teacher/course-units/{id}/chats — grupos da UC do docente, com novidades e pedidos. */
export function getTeacherChats(courseUnitId) {
  return request(`/teacher/course-units/${courseUnitId}/chats`, {}, {
    403: 'Só podes ver os chats das tuas unidades curriculares.',
    404: 'Unidade curricular não encontrada.',
  });
}

// ---------------------------------------------------------------------------
// Avaliação entre pares (#26)
// ---------------------------------------------------------------------------

const EVALUATION_ERRORS = {
  400: 'Dá uma nota de 1 a 5 em todas as áreas a cada colega.',
  403: 'Só os alunos do grupo fazem esta avaliação.',
  409: 'A avaliação ainda não abriu.',
};

/** GET /api/evaluations/groups/{id} — colegas, áreas, notas já dadas e se está aberta. */
export function getEvaluation(groupId) {
  return request(`/evaluations/groups/${groupId}`, {}, EVALUATION_ERRORS);
}

/**
 * PUT /api/evaluations/groups/{id} — guarda (ou muda) as notas para todos os colegas.
 * @param {Array<{ studentId: number, scores: Record<string, number> }>} evaluations
 */
export function submitEvaluation(groupId, evaluations) {
  return request(`/evaluations/groups/${groupId}`, json('PUT', { evaluations }), EVALUATION_ERRORS);
}
