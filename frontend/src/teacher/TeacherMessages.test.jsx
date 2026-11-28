import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import * as chatApi from '../api/chatApi';
import TeacherMessages from './TeacherMessages.jsx';

// Separador "Mensagens" do docente (#138).

vi.mock('../api/chatApi', () => ({
  getTeacherChats: vi.fn(),
  setStudentsCanWrite: vi.fn(),
  getMessages: vi.fn().mockResolvedValue([]),
  sendMessage: vi.fn(),
  reviewRequest: vi.fn(),
  getAttachment: vi.fn(),
}));

const CHATS = [
  { groupId: 1, groupNumber: 1, contextId: 20, projectName: 'Projeto final', members: ['Ana', 'Rui'],
    studentsCanWrite: false, unread: 2, pendingRequests: 1 },
  { groupId: 2, groupNumber: 2, contextId: 20, projectName: 'Projeto final', members: ['Eva'],
    studentsCanWrite: true, unread: 0, pendingRequests: 0 },
];

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('TeacherMessages', () => {
  it('lists the groups by project with new messages and requests', async () => {
    chatApi.getTeacherChats.mockResolvedValue(CHATS);
    render(<TeacherMessages courseUnitId={31} pollMs={0} />);

    const nav = await screen.findByRole('navigation', { name: 'Chats dos grupos' });
    expect(within(nav).getByRole('heading', { name: 'Projeto final' })).toBeInTheDocument();
    expect(within(nav).getByRole('img', { name: '2 mensagens novas' })).toBeInTheDocument();
    expect(within(nav).getByText('1 pedido')).toBeInTheDocument();
    expect(within(nav).getByText('Ana, Rui')).toBeInTheDocument();
    expect(screen.getByText('Escolhe um grupo para abrir o chat.')).toBeInTheDocument();
  });

  it('opens a group chat and opens or closes it to the students', async () => {
    chatApi.getTeacherChats.mockResolvedValue(CHATS);
    chatApi.setStudentsCanWrite.mockResolvedValue({ studentsCanWrite: true });
    render(<TeacherMessages courseUnitId={31} pollMs={0} />);

    fireEvent.click(await screen.findByRole('button', { name: /Grupo 1/ }));

    expect(screen.getByRole('heading', { name: 'Projeto final · Grupo 1' })).toBeInTheDocument();
    expect(await screen.findByRole('region', { name: 'Chat do grupo 1 com o docente' })).toBeInTheDocument();
    const toggle = screen.getByRole('switch');
    expect(toggle).not.toBeChecked();
    expect(screen.getByText('Chat fechado: as mensagens dos alunos chegam como pedidos')).toBeInTheDocument();

    fireEvent.click(toggle);
    await waitFor(() => expect(chatApi.setStudentsCanWrite).toHaveBeenCalledWith(1, true));
    expect(await screen.findByText('Os alunos podem escrever')).toBeInTheDocument();
    expect(screen.getByRole('switch')).toBeChecked();
  });

  it('has empty and error states', async () => {
    chatApi.getTeacherChats.mockResolvedValueOnce([]);
    const { unmount } = render(<TeacherMessages courseUnitId={31} pollMs={0} />);
    expect(await screen.findByText(/Ainda não há grupos nesta UC/)).toBeInTheDocument();
    unmount();

    chatApi.getTeacherChats.mockRejectedValueOnce(new Error('Sem ligação'));
    render(<TeacherMessages courseUnitId={31} pollMs={0} />);
    expect(await screen.findByRole('alert')).toHaveTextContent('Sem ligação');
  });
});
