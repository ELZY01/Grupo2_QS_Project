import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as groupApi from '../api/groupApi';
import * as profileApi from '../api/profileApi';
import EvaluationRequired from './EvaluationRequired.jsx';
import ProjectStatus from './ProjectStatus.jsx';
import StudentHome from './StudentHome.jsx';
import { pendingEvaluations, projectStatus } from './projectStatus.js';

// Fim do trabalho de grupo (#26): avaliação obrigatória, "Concluído · pendente" e a nota.

vi.mock('../api/groupApi', () => ({
  getStudentProjects: vi.fn(),
  markProjectSeen: vi.fn(),
}));

vi.mock('../api/profileApi', () => ({
  getProfile: vi.fn(),
}));

vi.mock('../api/chatApi', () => ({
  getChat: vi.fn().mockResolvedValue({ studentsChannel: true, teacherChannel: false, unreadStudents: 0,
    unreadTeacher: 0, studentsCanWrite: true }),
  getMessages: vi.fn().mockResolvedValue([]),
  getEvaluation: vi.fn().mockResolvedValue({ groupId: 5, open: true, done: false, areas: [], colleagues: [],
    evaluatorsOfMe: 0 }),
  submitEvaluation: vi.fn(),
  sendMessage: vi.fn(),
  reviewRequest: vi.fn(),
  getAttachment: vi.fn(),
  searchGifs: vi.fn(),
}));

const GROUP = {
  id: 5, number: 1, unreadMessages: 0, generated: true, balanced: true,
  members: [{ id: 7, studentNumber: 'a7', name: 'Ana', email: 'a@x.pt', me: true, strongestArea: 'ORG' }],
  areas: [], reasons: [], suggestions: [],
};

const project = (contextId, name, extra = {}) => ({
  contextId, name, description: null, dueDate: '2026-11-01', groupSize: null, updatedAt: '2026-11-01T10:00:00',
  unread: false, group: GROUP, evaluationOpen: true, evaluationDone: false, grade: null, passed: null, ...extra,
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('projectStatus', () => {
  it('has no state before the work ends or without a group', () => {
    expect(projectStatus(project(1, 'A', { evaluationOpen: false }))).toBeNull();
    expect(projectStatus(project(1, 'A', { group: null }))).toBeNull();
    expect(projectStatus(null)).toBeNull();
  });

  it('asks to evaluate, then waits for the grade, then is done with the grade', () => {
    expect(projectStatus(project(1, 'A'))).toEqual({ kind: 'evaluate' });
    expect(projectStatus(project(1, 'A', { evaluationDone: true }))).toEqual({ kind: 'pending' });
    expect(projectStatus(project(1, 'A', { evaluationDone: true, grade: 15.5, passed: true })))
      .toEqual({ kind: 'done', grade: 15.5, passed: true });
  });

  it('lists the projects still to evaluate', () => {
    const data = {
      courseUnits: [{ projects: [project(1, 'A'), project(2, 'B', { evaluationDone: true })] }],
      otherProjects: [project(3, 'C')],
    };
    expect(pendingEvaluations(data).map((p) => p.contextId)).toEqual([1, 3]);
    expect(pendingEvaluations(null)).toEqual([]);
  });
});

describe('ProjectStatus', () => {
  it('shows the yellow clock while the grade is missing', () => {
    render(<ProjectStatus project={project(1, 'A', { evaluationDone: true })} large />);
    expect(screen.getByText(/Concluído · pendente/)).toHaveClass('sx-status-pending');
    expect(screen.getByText(/o docente ainda não lançou a nota/)).toBeInTheDocument();
  });

  it('shows "Trabalho de grupo concluído" with the grade and the result', () => {
    const { rerender } = render(
      <ProjectStatus project={project(1, 'A', { evaluationDone: true, grade: 15.5, passed: true })} />,
    );
    expect(screen.getByText(/✓ Trabalho de grupo concluído/)).toHaveClass('sx-status-done');
    expect(screen.getByText('Nota 15,5 · Aprovado')).toBeInTheDocument();

    rerender(<ProjectStatus project={project(1, 'A', { evaluationDone: true, grade: 8, passed: false })} />);
    expect(screen.getByText('Nota 8 · Reprovado')).toBeInTheDocument();
  });

  it('asks to evaluate the colleagues', () => {
    render(<ProjectStatus project={project(1, 'A')} />);
    expect(screen.getByText('Avaliar colegas')).toHaveClass('sx-status-evaluate');
  });
});

describe('EvaluationRequired', () => {
  it('cannot be closed: only "Avaliar agora" or leaving the account', () => {
    const onEvaluate = vi.fn();
    const onLogout = vi.fn();
    render(<EvaluationRequired projects={[project(1, 'Projeto final')]} onEvaluate={onEvaluate} onLogout={onLogout} />);

    const dialog = screen.getByRole('alertdialog', { name: 'Avaliação dos colegas' });
    expect(dialog).toHaveTextContent('O trabalho Projeto final terminou');
    expect(within(dialog).queryByRole('button', { name: /Fechar/ })).not.toBeInTheDocument();
    fireEvent.click(within(dialog).getByRole('button', { name: 'Avaliar agora' }));
    expect(onEvaluate).toHaveBeenCalledWith(1);
    fireEvent.click(within(dialog).getByRole('button', { name: 'Sair' }));
    expect(onLogout).toHaveBeenCalled();
  });

  it('counts several finished works and is gone when there is nothing to evaluate', () => {
    const { container, rerender } = render(
      <EvaluationRequired projects={[project(1, 'A'), project(2, 'B')]} onEvaluate={vi.fn()} onLogout={vi.fn()} />,
    );
    expect(screen.getByText(/Terminaram 2 trabalhos/)).toBeInTheDocument();

    rerender(<EvaluationRequired projects={[]} onEvaluate={vi.fn()} onLogout={vi.fn()} />);
    expect(container).toBeEmptyDOMElement();
  });
});

describe('avaliação obrigatória na área do aluno', () => {
  beforeEach(() => {
    profileApi.getProfile.mockResolvedValue({ studentName: 'Ana', competencies: [{ code: 'ORG', level: 4 }] });
    groupApi.getStudentProjects.mockResolvedValue({
      unreadCount: 0, unreadMessages: 0,
      courseUnits: [{ id: 31, code: 'QS', name: 'Qualidade de Software', academicYear: 3, semester: 1,
        projects: [project(20, 'Projeto final')] }],
      otherProjects: [],
    });
    groupApi.markProjectSeen.mockResolvedValue(null);
  });

  it('the notice opens the project at the peer evaluation and counts on the tab', async () => {
    render(<StudentHome studentId={7} onLogout={vi.fn()} />);

    const dialog = await screen.findByRole('alertdialog', { name: 'Avaliação dos colegas' });
    const tab = screen.getByRole('button', { name: /Projetos/ });
    expect(within(tab).getByRole('img', { name: '1 novidade' })).toBeInTheDocument();

    fireEvent.click(within(dialog).getByRole('button', { name: 'Avaliar agora' }));

    await waitFor(() => expect(screen.queryByRole('alertdialog')).not.toBeInTheDocument());
    expect(screen.getByRole('article', { name: 'Projeto final' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: /Avaliação entre pares/ })).toBeInTheDocument();
    expect(screen.getByText('Avalia os teus colegas para concluíres o trabalho')).toBeInTheDocument();

    // Se for para outro separador sem avaliar, o aviso volta.
    fireEvent.click(screen.getByRole('button', { name: 'O meu Pix' }));
    expect(await screen.findByRole('alertdialog')).toBeInTheDocument();
  });
});
