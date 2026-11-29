import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as groupApi from '../api/groupApi';
import { HttpError } from '../api/http';
import * as teacherApi from '../api/teacherApi';
import CourseUnitWork from './CourseUnitWork.jsx';

// Separador "Trabalho" do docente (#106): enunciado escrito ou importado, entrega e alunos por grupo.

const api = {
  list: vi.fn(),
  create: vi.fn(),
  updateContext: vi.fn(),
  finish: vi.fn(),
  reopen: vi.fn(),
};

vi.mock('../api/groupApi', () => ({
  teacherGroupApi: vi.fn(() => api),
  importDocumentText: vi.fn(),
}));

vi.mock('../api/teacherApi', () => ({
  getCourseUnitStudents: vi.fn(),
}));

const WORK = {
  id: 20,
  courseUnitId: 10,
  name: 'Projeto final',
  studentCount: 9,
  generationNumber: null,
  description: 'Fazer uma app.',
  dueDate: '2026-12-18',
  groupSize: null,
};

const editor = () => screen.getByRole('textbox', { name: 'Enunciado' });

describe('CourseUnitWork', () => {
  beforeEach(() => {
    api.list.mockResolvedValue([WORK]);
  });

  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('opens the first work of the unit with its information', async () => {
    render(<CourseUnitWork courseUnitId={10} />);

    expect(await screen.findByRole('heading', { name: 'Projeto final' })).toBeInTheDocument();
    expect(groupApi.teacherGroupApi).toHaveBeenCalledWith(10);
    expect(screen.getByLabelText('Data de entrega')).toHaveValue('2026-12-18');
    expect(screen.getByRole('combobox', { name: 'Alunos por grupo' })).toHaveValue('');
    expect(editor()).toHaveValue('Fazer uma app.');
    expect(screen.getByText(/Entrega a 18 de dezembro de 2026/)).toBeInTheDocument();
    // Sem alterações, não há nada para guardar.
    expect(screen.getByRole('button', { name: 'Guardar' })).toBeDisabled();
  });

  it('saves the name, brief, due date and the chosen group size', async () => {
    api.updateContext.mockResolvedValue({ ...WORK, description: 'Novo enunciado', dueDate: '2027-01-08', groupSize: 3 });
    render(<CourseUnitWork courseUnitId={10} />);
    await screen.findByRole('heading', { name: 'Projeto final' });

    fireEvent.change(editor(), { target: { value: 'Novo enunciado' } });
    fireEvent.change(screen.getByLabelText('Data de entrega'), { target: { value: '2027-01-08' } });
    fireEvent.change(screen.getByRole('combobox', { name: 'Alunos por grupo' }), { target: { value: '3' } });
    expect(screen.getByText('Há alterações por guardar.')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Guardar' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Informação do trabalho guardada');
    expect(api.updateContext).toHaveBeenCalledWith(20, {
      name: 'Projeto final',
      description: 'Novo enunciado',
      dueDate: '2027-01-08',
      groupSize: 3,
    });
    expect(screen.getByText(/até 3 por grupo/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Guardar' })).toBeDisabled();
  });

  it('sends empty fields as null (balanced groups, no date, no brief)', async () => {
    api.list.mockResolvedValue([{ ...WORK, groupSize: 4 }]);
    api.updateContext.mockResolvedValue({ ...WORK, description: null, dueDate: null });
    render(<CourseUnitWork courseUnitId={10} />);
    await screen.findByRole('heading', { name: 'Projeto final' });

    fireEvent.change(editor(), { target: { value: '   ' } });
    fireEvent.change(screen.getByLabelText('Data de entrega'), { target: { value: '' } });
    fireEvent.change(screen.getByRole('combobox', { name: 'Alunos por grupo' }), { target: { value: '' } });
    fireEvent.click(screen.getByRole('button', { name: 'Guardar' }));

    await waitFor(() => expect(api.updateContext).toHaveBeenCalled());
    expect(api.updateContext.mock.calls[0][1]).toEqual({
      name: 'Projeto final', description: null, dueDate: null, groupSize: null,
    });
  });

  it('imports the text of a document into the editor and can undo it', async () => {
    groupApi.importDocumentText.mockResolvedValue({ fileName: 'enunciado.pdf', text: 'Texto do PDF', truncated: true });
    render(<CourseUnitWork courseUnitId={10} />);
    await screen.findByRole('heading', { name: 'Projeto final' });

    const file = new File(['%PDF'], 'enunciado.pdf', { type: 'application/pdf' });
    fireEvent.change(screen.getByTestId('brief-file'), { target: { files: [file] } });

    expect(await screen.findByRole('status')).toHaveTextContent(
      'Texto importado de enunciado.pdf. Revê-o e carrega em Guardar. O documento era muito grande e só entrou o início.',
    );
    expect(groupApi.importDocumentText).toHaveBeenCalledWith(file);
    expect(editor()).toHaveValue('Texto do PDF');
    // Importar não guarda: o docente revê primeiro.
    expect(api.updateContext).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Desfazer' }));
    expect(editor()).toHaveValue('Fazer uma app.');
  });

  it('shows why a document could not be read', async () => {
    groupApi.importDocumentText.mockRejectedValue(new HttpError(400, 'O PDF está protegido por palavra-passe.'));
    render(<CourseUnitWork courseUnitId={10} />);
    await screen.findByRole('heading', { name: 'Projeto final' });

    fireEvent.change(screen.getByTestId('brief-file'), { target: { files: [new File(['x'], 'a.pdf')] } });

    expect(await screen.findByRole('alert')).toHaveTextContent('O PDF está protegido por palavra-passe.');
    expect(editor()).toHaveValue('Fazer uma app.');
  });

  it('creates a work with every student enrolled in the unit', async () => {
    api.list.mockResolvedValue([]);
    teacherApi.getCourseUnitStudents.mockResolvedValue([{ id: 1 }, { id: 2 }, { id: 3 }]);
    api.create.mockResolvedValue({ ...WORK, id: 21, name: 'Relatório', description: null, dueDate: null, studentCount: 3 });
    render(<CourseUnitWork courseUnitId={10} />);

    expect(await screen.findByText('Ainda não há trabalhos nesta UC.')).toBeInTheDocument();
    fireEvent.change(screen.getByRole('textbox', { name: 'Novo trabalho' }), { target: { value: ' Relatório ' } });
    fireEvent.click(screen.getByRole('button', { name: 'Criar trabalho' }));

    expect(await screen.findByRole('heading', { name: 'Relatório' })).toBeInTheDocument();
    expect(api.create).toHaveBeenCalledWith({ name: 'Relatório', studentIds: [1, 2, 3] });
    expect(screen.getByText('Sem data de entrega')).toBeInTheDocument();
  });

  it('does not create a work without a name or without students', async () => {
    api.list.mockResolvedValue([]);
    teacherApi.getCourseUnitStudents.mockResolvedValue([]);
    render(<CourseUnitWork courseUnitId={10} />);
    await screen.findByText('Ainda não há trabalhos nesta UC.');

    fireEvent.click(screen.getByRole('button', { name: 'Criar trabalho' }));
    expect(screen.getByRole('alert')).toHaveTextContent('Indica o nome do trabalho.');

    fireEvent.change(screen.getByRole('textbox', { name: 'Novo trabalho' }), { target: { value: 'Ficha' } });
    fireEvent.click(screen.getByRole('button', { name: 'Criar trabalho' }));
    expect(await screen.findByRole('alert')).toHaveTextContent('Ainda não há alunos inscritos nesta UC.');
    expect(api.create).not.toHaveBeenCalled();
  });

  it('shows the error when saving fails', async () => {
    api.updateContext.mockRejectedValue(new HttpError(400, 'O número de alunos por grupo tem de estar entre 2 e 10.'));
    render(<CourseUnitWork courseUnitId={10} />);
    await screen.findByRole('heading', { name: 'Projeto final' });

    fireEvent.change(editor(), { target: { value: 'Outro' } });
    fireEvent.click(screen.getByRole('button', { name: 'Guardar' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('entre 2 e 10');
  });

  it('finishes the project to open the peer evaluation and can reopen it', async () => {
    api.finish.mockResolvedValue({ ...WORK, finishedAt: '2026-11-25T10:00:00' });
    api.reopen.mockResolvedValue({ ...WORK, finishedAt: null });
    render(<CourseUnitWork courseUnitId={10} />);
    await screen.findByRole('heading', { name: 'Projeto final' });
    expect(screen.getByText('Em curso')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Terminar projeto e abrir avaliação' }));

    expect(await screen.findByText(/Terminado a .* · avaliação entre pares aberta/)).toBeInTheDocument();
    expect(api.finish).toHaveBeenCalledWith(20);
    expect(screen.getByRole('status')).toHaveTextContent('os alunos já podem avaliar os colegas');

    fireEvent.click(screen.getByRole('button', { name: 'Reabrir projeto' }));
    expect(await screen.findByText('Em curso')).toBeInTheDocument();
    expect(api.reopen).toHaveBeenCalledWith(20);
    expect(screen.getByRole('status')).toHaveTextContent('a avaliação entre pares fechou');
  });

  it('shows the error when finishing fails', async () => {
    api.finish.mockRejectedValue(new HttpError(403, 'Só podes gerir grupos das tuas unidades curriculares.'));
    render(<CourseUnitWork courseUnitId={10} />);
    await screen.findByRole('heading', { name: 'Projeto final' });

    fireEvent.click(screen.getByRole('button', { name: 'Terminar projeto e abrir avaliação' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Só podes gerir grupos');
  });
});
