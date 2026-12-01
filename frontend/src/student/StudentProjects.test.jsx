import { act, cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as groupApi from '../api/groupApi';
import * as profileApi from '../api/profileApi';
import StudentHome from './StudentHome.jsx';
import StudentProjects from './StudentProjects.jsx';
import { dueDateHint, dueDateTone } from './dueDate.js';

// "Projetos" (#137): projetos por cadeira, lobby do grupo, porque ficou nele, sugestões e notificações.

vi.mock('../api/groupApi', () => ({
  getStudentProjects: vi.fn(),
  getStudentProjectsUnread: vi.fn(),
  markProjectSeen: vi.fn(),
}));

vi.mock('../api/profileApi', () => ({
  getProfile: vi.fn(),
}));

const inDays = (n) => {
  const d = new Date();
  d.setDate(d.getDate() + n);
  const pad = (x) => String(x).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
};

const GROUP = {
  number: 3,
  generated: true,
  balanced: true,
  members: [
    { id: 7, studentNumber: 'a7', name: 'Ana Ferreira', email: 'ana@teste.pt', me: true, strongestArea: 'ORG' },
    { id: 8, studentNumber: 'a8', name: 'Rui Costa', email: 'rui@teste.pt', me: false, strongestArea: 'PROG' },
    { id: 9, studentNumber: 'a9', name: 'Eva Gomes', email: 'eva@teste.pt', me: false, strongestArea: null },
  ],
  areas: [
    { code: 'ORG', name: 'Organização', covered: true, strongestId: 7, strongestName: 'Ana Ferreira', myLevel: 4.6 },
    { code: 'TEMPO', name: 'Gestão de tempo', covered: false, strongestId: null, strongestName: null, myLevel: 3.0 },
    { code: 'PROG', name: 'Programação', covered: true, strongestId: 8, strongestName: 'Rui Costa', myLevel: 1.8 },
    { code: 'EQUIPA', name: 'Trabalho em grupo', covered: false, strongestId: null, strongestName: null, myLevel: null },
  ],
  reasons: ['Os alunos foram ordenados pela média do perfil e distribuídos em serpentina.', 'Trazes ao grupo Organização.'],
  suggestions: [
    { area: 'PROG', personal: true, text: 'A tua área mais fraca é Programação: trabalha essa parte com Rui Costa.' },
    { area: 'ORG', personal: false, text: 'Tu podes coordenar o planeamento e o quadro de tarefas.' },
  ],
};

const project = (contextId, name, extra = {}) => ({
  contextId, name, description: 'Fazer uma app.', dueDate: inDays(20), groupSize: 3,
  updatedAt: '2026-11-23T10:00:00', unread: false, group: GROUP, ...extra,
});

const DATA = {
  unreadCount: 2,
  courseUnits: [
    { id: 7, code: 'POO', name: 'Programação Orientada a Objetos', academicYear: 1, semester: 2, projects: [] },
    {
      id: 31, code: 'QS', name: 'Qualidade de Software', academicYear: 3, semester: 1,
      projects: [
        project(20, 'Projeto final', { unread: true, dueDate: inDays(2) }),
        project(21, 'Relatório', { dueDate: inDays(6), group: null }),
      ],
    },
  ],
  otherProjects: [project(22, 'Ficha do admin', { unread: true, dueDate: null, description: null })],
};

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('StudentProjects', () => {
  it('lists the projects by enrolled unit with the notification count', () => {
    render(<StudentProjects data={DATA} />);

    const title = screen.getByRole('heading', { name: /Projetos/ });
    expect(within(title).getByRole('img', { name: '2 novidades' })).toHaveTextContent('2');
    const poo = screen.getByRole('region', { name: 'POO · Programação Orientada a Objetos' });
    expect(poo).toHaveTextContent('1.º ano · 2.º semestre');
    expect(within(poo).getByText('Sem projetos nesta cadeira.')).toBeInTheDocument();
    const qs = screen.getByRole('region', { name: 'QS · Qualidade de Software' });
    expect(within(qs).getByRole('img', { name: '1 novidade' })).toBeInTheDocument();
    expect(within(qs).getAllByRole('img', { name: 'Novidades' })).toHaveLength(1);
    expect(within(qs).getByText('Grupos por formar')).toBeInTheDocument();
    expect(screen.getByRole('region', { name: 'Outros projetos' })).toHaveTextContent('Ficha do admin');
  });

  it('colours the due date by how close it is', () => {
    render(<StudentProjects data={DATA} />);
    const qs = screen.getByRole('region', { name: 'QS · Qualidade de Software' });

    expect(within(qs).getByText(/faltam 2 dias/)).toHaveClass('sx-due-red');
    expect(within(qs).getByText(/faltam 6 dias/)).toHaveClass('sx-due-yellow');
    expect(screen.getByText('Sem data de entrega')).toHaveClass('sx-due-none');
  });

  it('opening a new project clears its notification and shows the lobby, why and suggestions', () => {
    const onOpen = vi.fn();
    render(<StudentProjects data={DATA} onOpen={onOpen} />);

    fireEvent.click(screen.getByRole('button', { name: /Projeto final/ }));

    expect(onOpen).toHaveBeenCalledWith(20);
    const detail = screen.getByRole('article', { name: 'Projeto final' });
    const lobby = within(detail).getByRole('region', { name: 'Lobby do grupo 3' });
    expect(lobby).toHaveTextContent('3/3 prontos');
    expect(within(lobby).getByText('Tu')).toBeInTheDocument();
    expect(within(lobby).getByRole('img', { name: 'Pix de Rui Costa: Programação' })).toBeInTheDocument();
    // Sem perfil: o Pix bebé.
    expect(within(lobby).getByRole('img', { name: 'Pix de Eva Gomes' })).toBeInTheDocument();

    expect(within(detail).getByRole('heading', { name: 'Porque ficaste neste grupo' })).toBeInTheDocument();
    expect(detail).toHaveTextContent('Trazes ao grupo Organização.');
    expect(detail).toHaveTextContent('Forte: tu');
    expect(detail).toHaveTextContent('Forte: Rui Costa');
    expect(within(detail).getAllByText('Ninguém forte')).toHaveLength(2);
    expect(within(detail).getByRole('img', { name: 'O teu nível: 5 de 5' })).toBeInTheDocument();
    expect(within(detail).getByText('Tu: sem dados')).toBeInTheDocument();
    expect(within(detail).getByText('Para ti')).toBeInTheDocument();
    // Contactos: só os colegas, com o email.
    expect(within(detail).getByRole('link', { name: 'rui@teste.pt' })).toHaveAttribute('href', 'mailto:rui@teste.pt');
    expect(within(detail).queryByRole('link', { name: 'ana@teste.pt' })).not.toBeInTheDocument();
  });

  it('a project already seen does not call onOpen and a project without groups says so', () => {
    const onOpen = vi.fn();
    render(<StudentProjects data={DATA} onOpen={onOpen} />);

    fireEvent.click(screen.getByRole('button', { name: /Relatório/ }));

    expect(onOpen).not.toHaveBeenCalled();
    expect(screen.getByText(/Ainda não há grupos para este projeto/)).toBeInTheDocument();
    expect(screen.getByText('Fazer uma app.')).toBeVisible();
  });

  it('a project without unit or brief is shown under "Outros projetos"', () => {
    render(<StudentProjects data={DATA} onOpen={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: /Ficha do admin/ }));

    const detail = screen.getByRole('article', { name: 'Ficha do admin' });
    expect(detail).toHaveTextContent('Outros projetos');
    expect(detail).toHaveTextContent('O docente ainda não escreveu o enunciado deste projeto.');
  });

  it('has empty, loading and error states', () => {
    const { rerender } = render(<StudentProjects data={{ unreadCount: 0, courseUnits: [], otherProjects: [] }} />);
    expect(screen.getByText('Ainda não estás inscrito em nenhuma cadeira.')).toBeInTheDocument();
    expect(screen.queryByRole('img', { name: /novidade/ })).not.toBeInTheDocument();

    rerender(<StudentProjects data={null} />);
    expect(screen.getByText('A carregar os teus projetos…')).toBeInTheDocument();

    rerender(<StudentProjects data={null} error="Sem ligação" />);
    expect(screen.getByRole('alert')).toHaveTextContent('Sem ligação');
  });
});

describe('notificação no separador "Projetos"', () => {
  beforeEach(() => {
    profileApi.getProfile.mockResolvedValue({
      studentName: 'Ana Ferreira',
      competencies: [{ code: 'ORG', level: 4.6 }, { code: 'PROG', level: 1.8 }],
    });
    groupApi.getStudentProjects.mockResolvedValue(DATA);
    groupApi.markProjectSeen.mockResolvedValue(null);
  });

  it('shows the unread count on the tab and lowers it when a project is opened', async () => {
    render(<StudentHome studentId={7} onLogout={vi.fn()} />);

    const tab = await screen.findByRole('button', { name: /Projetos/ });
    await waitFor(() => expect(within(tab).getByRole('img', { name: '2 novidades' })).toBeInTheDocument());

    fireEvent.click(tab);
    fireEvent.click(screen.getByRole('button', { name: /Projeto final/ }));

    expect(groupApi.markProjectSeen).toHaveBeenCalledWith(7, 20);
    expect(within(tab).getByRole('img', { name: '1 novidade' })).toBeInTheDocument();
    // O próprio aluno aparece com o seu Pix completo.
    expect(screen.getByRole('img', { name: 'Pix de Ana Ferreira: Organização' })).toBeInTheDocument();
  });

  it('every 20 s only asks for the counters and reloads the list when they change', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    groupApi.getStudentProjects.mockClear();
    groupApi.getStudentProjects.mockResolvedValue({ ...DATA, unreadMessages: 0 });
    try {
      groupApi.getStudentProjectsUnread
        .mockResolvedValueOnce({ unreadCount: 2, unreadMessages: 0 })
        .mockResolvedValueOnce({ unreadCount: 2, unreadMessages: 1 });
      render(<StudentHome studentId={7} onLogout={vi.fn()} />);
      const tab = await screen.findByRole('button', { name: /Projetos/ });
      await waitFor(() => expect(within(tab).getByRole('img', { name: '2 novidades' })).toBeInTheDocument());

      // Nada mudou: não volta a carregar a lista (que calcula o perfil de cada colega).
      await act(() => vi.advanceTimersByTimeAsync(20000));
      expect(groupApi.getStudentProjectsUnread).toHaveBeenCalledWith(7);
      expect(groupApi.getStudentProjects).toHaveBeenCalledTimes(1);

      // Chegou uma mensagem: carrega a lista outra vez.
      await act(() => vi.advanceTimersByTimeAsync(20000));
      await waitFor(() => expect(groupApi.getStudentProjects).toHaveBeenCalledTimes(2));

      // Com o separador do browser escondido não pergunta nada.
      Object.defineProperty(document, 'hidden', { configurable: true, get: () => true });
      await act(() => vi.advanceTimersByTimeAsync(20000));
      expect(groupApi.getStudentProjectsUnread).toHaveBeenCalledTimes(2);
    } finally {
      delete document.hidden;
      vi.useRealTimers();
    }
  });
});

describe('prazos', () => {
  const today = new Date(2026, 10, 24, 15, 30);

  it('counts calendar days to the due date', () => {
    expect(dueDateHint('2026-11-24', today)).toBe('entrega hoje');
    expect(dueDateHint('2026-11-25', today)).toBe('falta 1 dia');
    expect(dueDateHint('2026-12-04', today)).toBe('faltam 10 dias');
    expect(dueDateHint('2026-11-23', today)).toBe('o prazo já passou');
  });

  it('is red up to 3 days, yellow up to a week and green after', () => {
    expect(dueDateTone('2026-11-24', today)).toBe('red');
    expect(dueDateTone('2026-11-27', today)).toBe('red');
    expect(dueDateTone('2026-11-28', today)).toBe('yellow');
    expect(dueDateTone('2026-12-01', today)).toBe('yellow');
    expect(dueDateTone('2026-12-02', today)).toBe('green');
    expect(dueDateTone('2026-11-20', today)).toBe('past');
  });
});
