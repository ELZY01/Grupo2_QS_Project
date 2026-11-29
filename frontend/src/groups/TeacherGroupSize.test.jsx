import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import GroupContexts from './GroupContexts.jsx';

// "Alunos por grupo" no separador "Grupos" do docente (#106, R5).

const STUDENTS = Array.from({ length: 7 }, (_, i) => ({ id: i + 1, name: `Aluno ${i + 1}`, studentNumber: `a${i + 1}` }));

const CONTEXT = {
  id: 20, name: 'Projeto final', studentCount: 7, generatedAt: null, generationNumber: null,
  description: 'Enunciado', dueDate: '2026-12-18', groupSize: null,
};

const EMPTY_GROUPS = {
  contextId: 20, contextName: 'Projeto final', generationNumber: null, maxAverageGap: 0.5,
  averageSpread: 0, balanced: true, groups: [], unassigned: [],
};

let api;

beforeEach(() => {
  api = {
    students: vi.fn().mockResolvedValue(STUDENTS),
    list: vi.fn().mockResolvedValue([CONTEXT]),
    create: vi.fn(),
    generate: vi.fn(),
    groups: vi.fn().mockResolvedValue(EMPTY_GROUPS),
    createGroup: vi.fn(),
    updateGroup: vi.fn(),
    deleteGroup: vi.fn(),
    updateContext: vi.fn(),
  };
});

afterEach(() => {
  cleanup();
  vi.clearAllMocks();
});

describe('alunos por grupo (docente)', () => {
  it('creating a context with a maximum shows the plan and sends the size', async () => {
    api.create.mockResolvedValue({ ...CONTEXT, id: 21, name: 'Fichas', groupSize: 3 });
    render(<GroupContexts api={api} manage />);
    const form = await screen.findByRole('form', { name: 'Novo contexto' });

    fireEvent.change(within(form).getByRole('textbox', { name: 'Nome da atividade' }), { target: { value: 'Fichas' } });
    fireEvent.click(await within(form).findByRole('checkbox', { name: /Todos/ }));
    // 7 alunos não dão grupos de 4 ou 5...
    expect(within(form).getByText('Com 7 alunos não dá para fazer grupos de 4 ou 5.')).toBeInTheDocument();
    // ...mas dão com "até 3 por grupo".
    fireEvent.change(within(form).getByRole('combobox', { name: 'Alunos por grupo' }), { target: { value: '3' } });
    expect(within(form).getByText('7 alunos → 3 grupos (3 + 2 + 2)')).toBeInTheDocument();

    fireEvent.click(within(form).getByRole('button', { name: 'Criar contexto' }));

    await waitFor(() => expect(api.create).toHaveBeenCalled());
    expect(api.create.mock.calls[0][0]).toEqual({ name: 'Fichas', studentIds: [1, 2, 3, 4, 5, 6, 7], groupSize: 3 });
  });

  it('balanced keeps the old request without groupSize', async () => {
    api.students.mockResolvedValue(STUDENTS.slice(0, 4));
    api.create.mockResolvedValue({ ...CONTEXT, id: 22, studentCount: 4 });
    render(<GroupContexts api={api} manage />);
    const form = await screen.findByRole('form', { name: 'Novo contexto' });

    fireEvent.change(within(form).getByRole('textbox', { name: 'Nome da atividade' }), { target: { value: 'Quatro' } });
    fireEvent.click(await within(form).findByRole('checkbox', { name: /Todos/ }));
    fireEvent.click(within(form).getByRole('button', { name: 'Criar contexto' }));

    await waitFor(() => expect(api.create).toHaveBeenCalled());
    expect(api.create.mock.calls[0][0]).toEqual({ name: 'Quatro', studentIds: [1, 2, 3, 4] });
  });

  it('changing the size next to "Gerar grupos" saves it in the work and keeps the rest', async () => {
    api.updateContext.mockResolvedValue({ ...CONTEXT, groupSize: 2 });
    render(<GroupContexts api={api} manage />);
    fireEvent.click(await screen.findByRole('button', { name: /Projeto final/ }));

    // Há dois seletores: o do formulário "Novo contexto" e o do contexto aberto.
    await waitFor(() => expect(screen.getAllByRole('combobox', { name: 'Alunos por grupo' })).toHaveLength(2));
    const header = screen.getAllByRole('combobox', { name: 'Alunos por grupo' })[1].closest('header');
    expect(within(header).getByText(/equilibrado \(4 ou 5\)/)).toBeInTheDocument();

    fireEvent.change(within(header).getByRole('combobox', { name: 'Alunos por grupo' }), { target: { value: '2' } });

    await waitFor(() => expect(api.updateContext).toHaveBeenCalledWith(20, {
      name: 'Projeto final', description: 'Enunciado', dueDate: '2026-12-18', groupSize: 2,
    }));
    expect(await within(header).findByText(/até 2 por grupo/)).toBeInTheDocument();
  });

  it('the admin screen has no size selector', async () => {
    const { updateContext, ...adminLike } = api;
    render(<GroupContexts api={adminLike} />);
    await screen.findByRole('form', { name: 'Novo contexto' });

    expect(updateContext).toBeDefined();
    expect(screen.queryByRole('combobox', { name: 'Alunos por grupo' })).not.toBeInTheDocument();
  });
});
