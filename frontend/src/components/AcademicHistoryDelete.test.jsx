import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import * as enrollmentApi from '../api/enrollmentApi';
import { HttpError } from '../api/http';
import AcademicHistory from './AcademicHistory';
import EnrollmentForm from './EnrollmentForm';
import { unitsOfSemester } from './enrollmentUnits.js';

// Apagar uma inscrição do histórico (só o admin) e UCs filtradas pelo semestre do plano.

vi.mock('../api/enrollmentApi', () => ({
  getCourseUnits: vi.fn(),
  getEnrollments: vi.fn(),
  createEnrollment: vi.fn(),
  deleteEnrollment: vi.fn(),
}));

const UNITS = [
  { id: 1, code: 'PROG1', name: 'Algoritmia e Programação', academicYear: 1, semester: 1 },
  { id: 2, code: 'POO', name: 'Programação Orientada a Objetos', academicYear: 1, semester: 2 },
  { id: 3, code: 'BD', name: 'Bases de Dados', academicYear: 2, semester: 2 },
  { id: 4, code: 'AED', name: 'Algoritmos e Estruturas de Dados', academicYear: 2, semester: 1 },
];

const attempt = (id, attemptNumber, schoolYear, extra = {}) => ({
  id, studentId: 7, courseUnitId: 1, schoolYear, semester: 1, attemptNumber, grade: 8, status: 'REPROVADO', ...extra,
});

describe('apagar uma inscrição do histórico', () => {
  beforeEach(() => {
    enrollmentApi.getCourseUnits.mockResolvedValue(UNITS);
    enrollmentApi.getEnrollments.mockResolvedValue([attempt(10, 1, 2024), attempt(11, 2, 2025)]);
  });

  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('asks for confirmation in the row, deletes and reloads the renumbered history', async () => {
    const onChange = vi.fn();
    enrollmentApi.deleteEnrollment.mockResolvedValue(null);
    render(<AcademicHistory studentId={7} onChange={onChange} />);

    fireEvent.click(await screen.findByRole('button', { name: 'Apagar Algoritmia e Programação, tentativa 1' }));
    // Ainda não apagou: a linha mostra Confirmar e Cancelar.
    expect(enrollmentApi.deleteEnrollment).not.toHaveBeenCalled();

    enrollmentApi.getEnrollments.mockResolvedValue([attempt(11, 1, 2025)]);
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar apagar Algoritmia e Programação, tentativa 1' }));

    expect(await screen.findByRole('status')).toHaveTextContent('Inscrição apagada: Algoritmia e Programação, 2024/2025.');
    expect(enrollmentApi.deleteEnrollment).toHaveBeenCalledWith(7, 10);
    const rows = screen.getAllByRole('row');
    expect(rows).toHaveLength(2);
    expect(rows[1]).toHaveTextContent('2025/2026');
    expect(rows[1]).toHaveTextContent('1.ª');
    expect(onChange).toHaveBeenCalledTimes(1);
  });

  it('cancels without deleting', async () => {
    render(<AcademicHistory studentId={7} />);

    fireEvent.click(await screen.findByRole('button', { name: 'Apagar Algoritmia e Programação, tentativa 2' }));
    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));

    expect(screen.queryByRole('button', { name: /Confirmar/ })).not.toBeInTheDocument();
    expect(enrollmentApi.deleteEnrollment).not.toHaveBeenCalled();
    expect(screen.getAllByRole('row')).toHaveLength(3);
  });

  it('shows the error from the API and keeps the row', async () => {
    enrollmentApi.deleteEnrollment.mockRejectedValue(new HttpError(403, 'Só o administrador pode apagar inscrições.'));
    render(<AcademicHistory studentId={7} />);

    fireEvent.click(await screen.findByRole('button', { name: 'Apagar Algoritmia e Programação, tentativa 1' }));
    fireEvent.click(screen.getByRole('button', { name: /Confirmar apagar/ }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Só o administrador pode apagar inscrições.');
    expect(screen.getAllByRole('row')).toHaveLength(3);
  });

  it('has no delete button when read only (student and teacher)', async () => {
    render(<AcademicHistory studentId={7} readOnly />);

    await screen.findByRole('table');
    expect(screen.queryByRole('button', { name: /Apagar/ })).not.toBeInTheDocument();
    expect(screen.queryByRole('columnheader', { name: 'Ações' })).not.toBeInTheDocument();
  });
});

describe('UCs do semestre escolhido', () => {
  afterEach(cleanup);

  it('groups the units of one semester by curricular year', () => {
    expect(unitsOfSemester(UNITS, 2)).toEqual([
      { year: 1, units: [UNITS[1]] },
      { year: 2, units: [UNITS[2]] },
    ]);
    expect(unitsOfSemester(UNITS, '1').map((g) => g.units.map((u) => u.code))).toEqual([['PROG1'], ['AED']]);
  });

  it('keeps units without a semester in both', () => {
    const free = { id: 9, code: 'X', name: 'Sem semestre', academicYear: null, semester: null };
    expect(unitsOfSemester([free], 2)).toEqual([{ year: 0, units: [free] }]);
  });

  it('only offers the units of the chosen semester and clears a unit of the other one', () => {
    const onSubmit = vi.fn().mockResolvedValue(true);
    render(<EnrollmentForm courseUnits={UNITS} onSubmit={onSubmit} error={null} saving={false} />);
    const unitSelect = screen.getByRole('combobox', { name: 'Unidade curricular' });

    const offered = () => within(unitSelect).getAllByRole('option').map((o) => o.textContent);
    expect(offered()).toEqual([
      'Escolher UC do 1.º semestre…',
      'PROG1 · Algoritmia e Programação',
      'AED · Algoritmos e Estruturas de Dados',
    ]);
    expect(within(unitSelect).getAllByRole('group').map((g) => g.getAttribute('label'))).toEqual(['1.º ano', '2.º ano']);

    fireEvent.change(unitSelect, { target: { value: '1' } });
    fireEvent.change(screen.getByRole('combobox', { name: 'Semestre' }), { target: { value: '2' } });

    expect(unitSelect).toHaveValue('');
    expect(offered()).toContain('BD · Bases de Dados');
    expect(offered()).not.toContain('PROG1 · Algoritmia e Programação');
  });

  it('sends the unit and the semester chosen', async () => {
    const onSubmit = vi.fn().mockResolvedValue(true);
    render(<EnrollmentForm courseUnits={UNITS} onSubmit={onSubmit} error={null} saving={false} />);

    fireEvent.change(screen.getByRole('combobox', { name: 'Semestre' }), { target: { value: '2' } });
    fireEvent.change(screen.getByRole('combobox', { name: 'Unidade curricular' }), { target: { value: '3' } });
    fireEvent.change(screen.getByRole('spinbutton', { name: 'Nota (0–20)' }), { target: { value: '15' } });
    fireEvent.click(screen.getByRole('button', { name: 'Registar inscrição' }));

    await waitFor(() => expect(onSubmit).toHaveBeenCalled());
    expect(onSubmit.mock.calls[0][0]).toMatchObject({ courseUnitId: 3, semester: 2, grade: 15, status: 'APROVADO' });
  });
});
