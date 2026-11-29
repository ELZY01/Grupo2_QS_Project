import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import * as chatApi from '../api/chatApi';
import { HttpError } from '../api/http';
import PeerEvaluationForm from './PeerEvaluationForm.jsx';
import ProjectChats from './ProjectChats.jsx';

// Chats do grupo no projeto (#138) e avaliação entre pares (#26), na área do aluno.

vi.mock('../api/chatApi', () => ({
  getChat: vi.fn(),
  getMessages: vi.fn().mockResolvedValue([]),
  sendMessage: vi.fn(),
  reviewRequest: vi.fn(),
  getAttachment: vi.fn(),
  getEvaluation: vi.fn(),
  submitEvaluation: vi.fn(),
}));

const OVERVIEW = {
  groupId: 5, groupNumber: 2, contextId: 20, projectName: 'Projeto final', courseUnitName: 'QS',
  studentsCanWrite: false, teacherChannel: true, studentsChannel: true, teacher: false,
  members: ['Ana', 'Rui'], unreadTeacher: 1, unreadStudents: 3, pendingRequests: 0,
};

const AREAS = [{ code: 'ORG', name: 'Organização' }, { code: 'PROG', name: 'Programação' }];

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('ProjectChats', () => {
  it('has a group chat and a teacher chat, each with its new messages', async () => {
    chatApi.getChat.mockResolvedValue(OVERVIEW);
    const onRead = vi.fn();
    render(<ProjectChats groupId={5} onRead={onRead} pollMs={0} />);

    const tabs = await screen.findByRole('tablist', { name: 'Chats do grupo' });
    expect(within(tabs).getByRole('tab', { name: /Grupo/ })).toHaveAttribute('aria-selected', 'true');
    expect(within(tabs).getByRole('img', { name: '3 novidades' })).toBeInTheDocument();
    expect(await screen.findByRole('region', { name: 'Chat do grupo' })).toBeInTheDocument();
    await waitFor(() => expect(onRead).toHaveBeenCalled());

    fireEvent.click(within(tabs).getByRole('tab', { name: /Docente/ }));
    expect(await screen.findByRole('region', { name: 'Chat com o docente' })).toBeInTheDocument();
    // O docente fechou o chat: aparece o aviso dos pedidos.
    expect(screen.getByRole('note')).toHaveTextContent('pedido');
    expect(chatApi.getMessages).toHaveBeenLastCalledWith(5, 'teacher');
  });

  it('without a unit there is only the group chat', async () => {
    chatApi.getChat.mockResolvedValue({ ...OVERVIEW, teacherChannel: false });
    render(<ProjectChats groupId={5} pollMs={0} />);

    const tabs = await screen.findByRole('tablist');
    expect(within(tabs).getAllByRole('tab')).toHaveLength(1);
  });

  it('shows the error from the API', async () => {
    chatApi.getChat.mockRejectedValue(new HttpError(403, 'Não fazes parte deste grupo.'));
    render(<ProjectChats groupId={5} pollMs={0} />);
    expect(await screen.findByRole('alert')).toHaveTextContent('Não fazes parte deste grupo.');
  });
});

describe('PeerEvaluationForm', () => {
  it('is closed until the teacher finishes the project', async () => {
    chatApi.getEvaluation.mockResolvedValue({ groupId: 5, open: false, done: false, areas: AREAS,
      colleagues: [], evaluatorsOfMe: 0 });
    render(<PeerEvaluationForm groupId={5} />);

    expect(await screen.findByText(/abre quando o docente terminar o projeto/)).toBeInTheDocument();
  });

  it('asks for a score in every area for every colleague and saves it', async () => {
    const onSaved = vi.fn();
    chatApi.getEvaluation.mockResolvedValue({
      groupId: 5, open: true, done: false, areas: AREAS, evaluatorsOfMe: 1,
      colleagues: [{ id: 8, name: 'Rui Costa', scores: {} }, { id: 9, name: 'Eva Gomes', scores: { ORG: 4 } }],
    });
    chatApi.submitEvaluation.mockResolvedValue({
      groupId: 5, open: true, done: true, areas: AREAS, evaluatorsOfMe: 2,
      colleagues: [{ id: 8, name: 'Rui Costa', scores: { ORG: 5, PROG: 3 } },
        { id: 9, name: 'Eva Gomes', scores: { ORG: 4, PROG: 2 } }],
    });
    render(<PeerEvaluationForm groupId={5} onSaved={onSaved} />);

    const send = await screen.findByRole('button', { name: 'Enviar avaliação' });
    expect(screen.getByText('1 colega já te avaliou.')).toBeInTheDocument();
    // A nota já dada à Eva vem marcada.
    expect(within(screen.getByRole('radiogroup', { name: 'Eva Gomes: Organização' }))
      .getByRole('radio', { name: /^4/ })).toHaveAttribute('aria-checked', 'true');
    expect(send).toBeDisabled();

    const pick = (group, score) => fireEvent.click(
      within(screen.getByRole('radiogroup', { name: group })).getByRole('radio', { name: new RegExp(`^${score}`) }),
    );
    pick('Rui Costa: Organização', 5);
    pick('Rui Costa: Programação', 3);
    expect(send).toBeDisabled();
    pick('Eva Gomes: Programação', 2);
    expect(send).toBeEnabled();
    fireEvent.click(send);

    await waitFor(() => expect(chatApi.submitEvaluation).toHaveBeenCalledWith(5, [
      { studentId: 8, scores: { ORG: 5, PROG: 3 } },
      { studentId: 9, scores: { ORG: 4, PROG: 2 } },
    ]));
    expect(await screen.findByRole('status')).toHaveTextContent('Avaliação guardada');
    expect(screen.getByRole('button', { name: 'Atualizar avaliação' })).toBeInTheDocument();
    expect(screen.getByText('2 colegas já te avaliaram.')).toBeInTheDocument();
    expect(onSaved).toHaveBeenCalled();
  });

  it('shows the errors from the API', async () => {
    chatApi.getEvaluation.mockResolvedValue({
      groupId: 5, open: true, done: true, areas: [AREAS[0]], evaluatorsOfMe: 0,
      colleagues: [{ id: 8, name: 'Rui Costa', scores: { ORG: 3 } }],
    });
    chatApi.submitEvaluation.mockRejectedValue(new HttpError(409, 'A avaliação ainda não abriu.'));
    render(<PeerEvaluationForm groupId={5} />);

    fireEvent.click(await screen.findByRole('button', { name: 'Atualizar avaliação' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('A avaliação ainda não abriu.');

    cleanup();
    chatApi.getEvaluation.mockRejectedValue(new HttpError(403, 'Só os alunos do grupo fazem esta avaliação.'));
    render(<PeerEvaluationForm groupId={5} />);
    expect(await screen.findByRole('alert')).toHaveTextContent('Só os alunos do grupo');
  });
});
