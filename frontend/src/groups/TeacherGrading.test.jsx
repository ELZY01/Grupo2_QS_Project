import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import GroupContexts from './GroupContexts.jsx';

// "Avaliação pendente" por cima de cada grupo, no separador "Grupos" do docente (#26).

const groupView = (id, number, ids) => ({
  id, number, memberCount: ids.length, average: 3, gapToOthers: 0, balanced: true, gaps: [], areas: [],
  members: ids.map((m) => ({ studentId: m, name: `Aluno ${m}`, studentNumber: `a${m}` })), strongestByArea: [],
});

const GENERATION = {
  contextId: 20, contextName: 'Projeto final', generationNumber: 1, maxAverageGap: 0.5, averageSpread: 0,
  balanced: true, groups: [groupView(100, 1, [1, 2]), groupView(101, 2, [3])], unassigned: [],
};

const CONTEXT = { id: 20, name: 'Projeto final', studentCount: 3, generatedAt: '2026-11-01T10:00:00',
  generationNumber: 1, finishedAt: '2026-11-20T10:00:00' };

const grades = (open) => [
  { groupId: 100, number: 1, open, pending: true, students: [
    { studentId: 1, studentNumber: 'a1', name: 'Aluno 1', evaluated: true, grade: null, passed: null },
    { studentId: 2, studentNumber: 'a2', name: 'Aluno 2', evaluated: true, grade: null, passed: null }] },
  { groupId: 101, number: 2, open, pending: false, students: [
    { studentId: 3, studentNumber: 'a3', name: 'Aluno 3', evaluated: true, grade: 16, passed: true }] },
];

const makeApi = (open) => ({
  students: vi.fn().mockResolvedValue([]),
  list: vi.fn().mockResolvedValue([CONTEXT]),
  create: vi.fn(),
  generate: vi.fn(),
  groups: vi.fn().mockResolvedValue(GENERATION),
  createGroup: vi.fn(),
  updateGroup: vi.fn(),
  deleteGroup: vi.fn(),
  updateContext: vi.fn(),
  grades: vi.fn().mockResolvedValue(grades(open)),
  setGrades: vi.fn(),
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('avaliação pendente nos grupos do docente', () => {
  it('each group has its tab after the due date and saving updates it', async () => {
    const api = makeApi(true);
    api.setGrades.mockResolvedValue({ ...grades(true)[0], pending: false, students: grades(true)[0].students
      .map((s) => ({ ...s, grade: 14, passed: true })) });
    render(<GroupContexts api={api} manage />);
    fireEvent.click(await screen.findByRole('button', { name: /Projeto final/ }));

    const group1 = await screen.findByRole('article', { name: 'Grupo 1' });
    const group2 = screen.getByRole('article', { name: 'Grupo 2' });
    expect(api.grades).toHaveBeenCalledWith(20);
    fireEvent.click(await within(group1).findByRole('button', { name: '⏳ Avaliação pendente' }));
    expect(within(group2).getByRole('button', { name: '✓ Avaliado' })).toBeInTheDocument();

    fireEvent.change(within(group1).getByRole('textbox', { name: 'Nota de Aluno 1' }), { target: { value: '14' } });
    fireEvent.change(within(group1).getByRole('textbox', { name: 'Nota de Aluno 2' }), { target: { value: '14' } });
    fireEvent.click(within(group1).getByRole('button', { name: 'Lançar notas' }));

    await waitFor(() => expect(api.setGrades).toHaveBeenCalledWith(20, 100, [
      { studentId: 1, grade: 14 }, { studentId: 2, grade: 14 },
    ]));
    expect(await within(group1).findByRole('button', { name: '✓ Avaliado' })).toBeInTheDocument();
  });

  it('before the due date there is no tab', async () => {
    const api = makeApi(false);
    render(<GroupContexts api={api} manage />);
    fireEvent.click(await screen.findByRole('button', { name: /Projeto final/ }));

    const group1 = await screen.findByRole('article', { name: 'Grupo 1' });
    await waitFor(() => expect(api.grades).toHaveBeenCalled());
    expect(within(group1).queryByRole('button', { name: /Avaliação pendente/ })).not.toBeInTheDocument();
  });
});
