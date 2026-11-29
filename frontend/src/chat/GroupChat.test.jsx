import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as chatApi from '../api/chatApi';
import { HttpError } from '../api/http';
import GroupChat from './GroupChat.jsx';

// Chat de um grupo (#138): mensagens, GIFs e ficheiros, pedidos ao docente.

vi.mock('../api/chatApi', () => ({
  getMessages: vi.fn(),
  sendMessage: vi.fn(),
  reviewRequest: vi.fn(),
  getAttachment: vi.fn(),
  searchGifs: vi.fn(),
}));

const GIFS = {
  enabled: true,
  gifs: [
    { id: 'a', title: 'Party', url: 'https://media2.giphy.com/media/a/200.gif', previewUrl: 'https://media2.giphy.com/media/a/100.gif' },
    { id: 'b', title: 'Thumbs up', url: 'https://media1.giphy.com/media/b/200.gif', previewUrl: 'https://media1.giphy.com/media/b/100.gif' },
  ],
};

const message = (id, extra = {}) => ({
  id, channel: 'STUDENTS', authorId: 1, authorName: 'Rui Costa', fromTeacher: false, mine: false,
  status: 'VISIBLE', body: `Mensagem ${id}`, createdAt: '2026-11-24T10:00:00', attachment: null, ...extra,
});

beforeEach(() => {
  globalThis.URL.createObjectURL = vi.fn(() => 'blob:gif');
  globalThis.URL.revokeObjectURL = vi.fn();
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('GroupChat', () => {
  it('shows the messages with the author, mine on the other side, and marks them as read', async () => {
    const onRead = vi.fn();
    chatApi.getMessages.mockResolvedValue([
      message(1, { body: 'Olá!' }),
      message(2, { body: 'Bom dia', mine: true, authorName: 'Ana' }),
    ]);
    render(<GroupChat groupId={5} channel="students" onRead={onRead} pollMs={0} />);

    const chat = await screen.findByRole('region', { name: 'Chat do grupo' });
    expect(await within(chat).findByText('Olá!')).toBeInTheDocument();
    expect(within(chat).getByText('Rui Costa')).toBeInTheDocument();
    expect(within(chat).getByText('Bom dia').closest('li')).toHaveClass('mine');
    expect(chatApi.getMessages).toHaveBeenCalledWith(5, 'students');
    expect(onRead).toHaveBeenCalled();
  });

  it('sends a message with Enter and adds emojis', async () => {
    chatApi.getMessages.mockResolvedValue([]);
    chatApi.sendMessage.mockResolvedValue(message(3, { body: 'Vamos lá 🚀', mine: true }));
    render(<GroupChat groupId={5} channel="students" pollMs={0} />);
    await screen.findByText('Ainda não há mensagens. Diz olá! 👋');

    const box = screen.getByRole('textbox', { name: 'Mensagem' });
    fireEvent.change(box, { target: { value: 'Vamos lá ' } });
    fireEvent.click(screen.getByRole('button', { name: 'Emojis' }));
    fireEvent.click(screen.getByRole('button', { name: 'Emoji 🚀' }));
    expect(box).toHaveValue('Vamos lá 🚀');
    fireEvent.keyDown(box, { key: 'Enter' });

    await waitFor(() => expect(chatApi.sendMessage).toHaveBeenCalledWith(5, 'students', { text: 'Vamos lá 🚀', file: null }));
    expect(await screen.findByText('Vamos lá 🚀')).toBeInTheDocument();
    expect(box).toHaveValue('');
  });

  it('shows uploaded images and GIPHY GIFs inside the chat, and sends a GIF file with the clip', async () => {
    chatApi.getMessages.mockResolvedValue([
      message(4, { body: null, attachment: { name: 'festa.gif', type: 'image/gif', size: 2048, image: true } }),
      message(6, { body: null, gifUrl: 'https://media2.giphy.com/media/a/200.gif' }),
    ]);
    chatApi.getAttachment.mockResolvedValue(new Blob(['GIF89a']));
    chatApi.sendMessage.mockResolvedValue(message(5, { mine: true, body: null,
      attachment: { name: 'yay.gif', type: 'image/gif', size: 100, image: true } }));
    render(<GroupChat groupId={5} channel="students" pollMs={0} />);

    expect(await screen.findByRole('img', { name: 'festa.gif' })).toHaveAttribute('src', 'blob:gif');
    expect(chatApi.getAttachment).toHaveBeenCalledWith(5, 4);
    expect(screen.getByRole('img', { name: 'GIF do GIPHY' }))
      .toHaveAttribute('src', 'https://media2.giphy.com/media/a/200.gif');

    const gif = new File(['GIF89a'], 'yay.gif', { type: 'image/gif' });
    fireEvent.change(screen.getByTestId('chat-file'), { target: { files: [gif] } });
    expect(screen.getByText('yay.gif')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Enviar' }));

    await waitFor(() => expect(chatApi.sendMessage).toHaveBeenCalledWith(5, 'students', { text: '', file: gif }));
  });

  it('searches GIPHY and sends the chosen GIF', async () => {
    chatApi.getMessages.mockResolvedValue([]);
    chatApi.searchGifs.mockResolvedValue(GIFS);
    chatApi.sendMessage.mockResolvedValue(message(7, { mine: true, body: null, gifUrl: GIFS.gifs[1].url }));
    render(<GroupChat groupId={5} channel="students" pollMs={0} />);
    await screen.findByText('Ainda não há mensagens. Diz olá! 👋');

    fireEvent.click(screen.getByRole('button', { name: 'GIFs do GIPHY' }));
    const picker = await screen.findByRole('dialog', { name: 'GIFs do GIPHY' });
    expect(chatApi.searchGifs).toHaveBeenCalledWith('');
    expect(within(picker).getByText('Powered by GIPHY')).toBeInTheDocument();

    fireEvent.change(within(picker).getByRole('searchbox', { name: 'Pesquisar GIFs' }), { target: { value: 'boa' } });
    await waitFor(() => expect(chatApi.searchGifs).toHaveBeenLastCalledWith('boa'));
    fireEvent.click(await within(picker).findByRole('button', { name: 'Enviar GIF Thumbs up' }));

    await waitFor(() => expect(chatApi.sendMessage).toHaveBeenCalledWith(5, 'students', { gifUrl: GIFS.gifs[1].url }));
    await waitFor(() => expect(screen.queryByRole('dialog', { name: 'GIFs do GIPHY' })).not.toBeInTheDocument());
  });

  it('without a GIPHY key the picker says so', async () => {
    chatApi.getMessages.mockResolvedValue([]);
    chatApi.searchGifs.mockResolvedValue({ enabled: false, gifs: [] });
    render(<GroupChat groupId={5} channel="students" pollMs={0} />);
    await screen.findByText('Ainda não há mensagens. Diz olá! 👋');

    fireEvent.click(screen.getByRole('button', { name: 'GIFs do GIPHY' }));

    expect(await screen.findByText(/não está disponível neste servidor/)).toBeInTheDocument();
  });

  it('with a request waiting, the student cannot send another one', async () => {
    chatApi.getMessages.mockResolvedValue([
      message(8, { channel: 'TEACHER', mine: true, status: 'PENDING', body: 'Podemos usar React?' }),
    ]);
    render(<GroupChat groupId={5} channel="teacher" studentsCanWrite={false} pollMs={0} />);

    expect(await screen.findByRole('status')).toHaveTextContent('Podes enviar outro quando ele o aceitar.');
    expect(screen.getByRole('textbox', { name: 'Mensagem' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Enviar pedido' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'GIFs do GIPHY' })).toBeDisabled();
  });

  it('other files are downloaded and files over 10 MB are refused', async () => {
    chatApi.getMessages.mockResolvedValue([
      message(6, { body: 'Notas', attachment: { name: 'notas.pdf', type: 'application/pdf', size: 3 * 1024 * 1024, image: false } }),
    ]);
    chatApi.getAttachment.mockResolvedValue(new Blob(['%PDF']));
    // O jsdom não navega: o clique no link de download fica simulado.
    const click = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(() => {});
    render(<GroupChat groupId={5} channel="students" pollMs={0} />);

    fireEvent.click(await screen.findByRole('button', { name: /notas\.pdf/ }));
    await waitFor(() => expect(click).toHaveBeenCalled());
    expect(chatApi.getAttachment).toHaveBeenCalledWith(5, 6);
    click.mockRestore();
    expect(screen.getByText(/3,0 MB/)).toBeInTheDocument();

    const big = new File(['x'], 'grande.zip');
    Object.defineProperty(big, 'size', { value: 11 * 1024 * 1024 });
    fireEvent.change(screen.getByTestId('chat-file'), { target: { files: [big] } });
    expect(screen.getByRole('alert')).toHaveTextContent('O ficheiro pode ter até 10 MB.');
  });

  it('when the teacher closed the chat, a student sends a request', async () => {
    chatApi.getMessages.mockResolvedValue([
      message(7, { channel: 'TEACHER', mine: true, status: 'PENDING', body: 'Podemos usar React?' }),
      message(8, { channel: 'TEACHER', mine: true, status: 'REJECTED', body: 'Spam' }),
      message(9, { channel: 'TEACHER', fromTeacher: true, authorName: 'Docente', body: 'Lembrem-se da entrega.' }),
    ]);
    render(<GroupChat groupId={5} channel="teacher" studentsCanWrite={false} pollMs={0} />);

    expect(await screen.findByRole('note')).toHaveTextContent('pedido');
    expect(screen.getByText('Pedido enviado · à espera do docente')).toBeInTheDocument();
    expect(screen.getByText('Pedido recusado pelo docente')).toBeInTheDocument();
    expect(screen.getAllByText('Docente').length).toBeGreaterThan(0);
    expect(screen.getByRole('button', { name: 'Enviar pedido' })).toBeInTheDocument();
  });

  it('the teacher accepts or rejects requests in the chat', async () => {
    chatApi.getMessages.mockResolvedValue([
      message(10, { channel: 'TEACHER', status: 'PENDING', body: 'Pergunta', authorName: 'Ana' }),
      message(11, { channel: 'TEACHER', status: 'PENDING', body: 'Outra', authorName: 'Rui' }),
    ]);
    chatApi.reviewRequest
      .mockResolvedValueOnce(message(10, { channel: 'TEACHER', status: 'VISIBLE', body: 'Pergunta', authorName: 'Ana' }))
      .mockResolvedValueOnce(message(11, { channel: 'TEACHER', status: 'REJECTED', body: 'Outra', authorName: 'Rui' }));
    render(<GroupChat groupId={5} channel="teacher" teacher pollMs={0} />);

    expect(screen.queryByRole('note')).not.toBeInTheDocument();
    const [accept] = await screen.findAllByRole('button', { name: 'Aceitar' });
    fireEvent.click(accept);
    await waitFor(() => expect(chatApi.reviewRequest).toHaveBeenCalledWith(5, 10, true));
    await waitFor(() => expect(screen.queryByText('Pedido de Ana')).not.toBeInTheDocument());

    fireEvent.click(screen.getByRole('button', { name: 'Recusar' }));
    await waitFor(() => expect(chatApi.reviewRequest).toHaveBeenCalledWith(5, 11, false));
    await waitFor(() => expect(screen.queryByText('Outra')).not.toBeInTheDocument());
  });

  it('shows the API errors and polls for new messages', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    chatApi.getMessages.mockRejectedValueOnce(new HttpError(403, 'Não fazes parte deste grupo.'))
      .mockResolvedValue([message(12)]);
    render(<GroupChat groupId={5} channel="students" pollMs={1000} />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Não fazes parte deste grupo.');
    vi.advanceTimersByTime(1100);
    expect(await screen.findByText('Mensagem 12')).toBeInTheDocument();
    vi.useRealTimers();
  });
});
