import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { HttpError } from '../api/http';
import GroupGradeTab from './GroupGradeTab.jsx';
import { formatGrade, parseGrade, passed } from './grades.js';

// Notas do trabalho por aluno (#26): separador "Avaliação pendente" por cima de cada grupo do docente.

const GRADES = {
  groupId: 7,
  number: 2,
  open: true,
  pending: true,
  students: [
    { studentId: 1, studentNumber: 'a1', name: 'Ana Ferreira', evaluated: true, grade: null, passed: null },
    { studentId: 2, studentNumber: 'a2', name: 'Rui Costa', evaluated: false, grade: 12, passed: true },
    { studentId: 3, studentNumber: 'a3', name: 'Eva Gomes', evaluated: false, grade: null, passed: null },
  ],
};

afterEach(cleanup);

describe('GroupGradeTab', () => {
  it('only appears after the due date', () => {
    const { container } = render(<GroupGradeTab grades={{ ...GRADES, open: false }} onSave={vi.fn()} />);
    expect(container).toBeEmptyDOMElement();
  });

  it('shows "Avaliação pendente" and each student with a grade field', () => {
    render(<GroupGradeTab grades={GRADES} onSave={vi.fn()} />);

    fireEvent.click(screen.getByRole('button', { name: '⏳ Avaliação pendente' }));

    const panel = screen.getByRole('form', { name: 'Notas do grupo 2' });
    expect(within(panel).getByText('Ana Ferreira')).toBeInTheDocument();
    expect(within(panel).getByText(/a1 · avaliou os colegas ✓/)).toBeInTheDocument();
    expect(within(panel).getByRole('textbox', { name: 'Nota de Rui Costa' })).toHaveValue('12');
    expect(within(panel).getAllByText('Sem nota')).toHaveLength(2);
  });

  it('says passed or failed as soon as the grade is typed', () => {
    render(<GroupGradeTab grades={GRADES} onSave={vi.fn()} />);
    fireEvent.click(screen.getByRole('button', { name: /Avaliação pendente/ }));

    const ana = screen.getByRole('textbox', { name: 'Nota de Ana Ferreira' });
    fireEvent.change(ana, { target: { value: '9,5' } });
    expect(ana.closest('li')).toHaveTextContent('Aprovado');
    fireEvent.change(ana, { target: { value: '9.4' } });
    expect(ana.closest('li')).toHaveTextContent('Reprovado');
    fireEvent.change(ana, { target: { value: '21' } });
    expect(ana.closest('li')).toHaveTextContent('Nota inválida');
    expect(screen.getByRole('button', { name: 'Lançar notas' })).toBeDisabled();
  });

  it('pasting a column of grades fills the next students and saves them', async () => {
    const onSave = vi.fn().mockResolvedValue({ ...GRADES, pending: false });
    render(<GroupGradeTab grades={GRADES} onSave={onSave} />);
    fireEvent.click(screen.getByRole('button', { name: /Avaliação pendente/ }));

    fireEvent.paste(screen.getByRole('textbox', { name: 'Nota de Ana Ferreira' }), {
      clipboardData: { getData: () => '15,5\n8\n17\n' },
    });
    expect(screen.getByRole('textbox', { name: 'Nota de Rui Costa' })).toHaveValue('8');
    expect(screen.getByRole('textbox', { name: 'Nota de Eva Gomes' })).toHaveValue('17');
    fireEvent.click(screen.getByRole('button', { name: 'Lançar notas' }));

    await waitFor(() => expect(onSave).toHaveBeenCalledWith(7, [
      { studentId: 1, grade: 15.5 },
      { studentId: 2, grade: 8 },
      { studentId: 3, grade: 17 },
    ]));
    expect(await screen.findByRole('status')).toHaveTextContent('Notas lançadas');
  });

  it('a single pasted value goes to that field only, and errors are shown', async () => {
    const onSave = vi.fn().mockRejectedValue(new HttpError(409, 'Só podes lançar as notas depois da data de entrega.'));
    render(<GroupGradeTab grades={{ ...GRADES, pending: false }} onSave={onSave} />);
    fireEvent.click(screen.getByRole('button', { name: '✓ Avaliado' }));

    fireEvent.paste(screen.getByRole('textbox', { name: 'Nota de Ana Ferreira' }), {
      clipboardData: { getData: () => '14' },
    });
    expect(screen.getByRole('textbox', { name: 'Nota de Rui Costa' })).toHaveValue('12');
    fireEvent.click(screen.getByRole('button', { name: 'Lançar notas' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('depois da data de entrega');
  });
});

describe('grades.js', () => {
  it('reads grades written the Portuguese or English way', () => {
    expect(parseGrade('15,46')).toBe(15.5);
    expect(parseGrade(' 9.5 ')).toBe(9.5);
    expect(parseGrade('20')).toBe(20);
    expect(parseGrade('0')).toBe(0);
    expect(parseGrade('20,1')).toBeNull();
    expect(parseGrade('-1')).toBeNull();
    expect(parseGrade('abc')).toBeNull();
    expect(parseGrade(null)).toBeNull();
  });

  it('passes from 9,5 and formats with a comma', () => {
    expect(passed(9.5)).toBe(true);
    expect(passed(9.4)).toBe(false);
    expect(formatGrade(15.5)).toBe('15,5');
    expect(formatGrade(16)).toBe('16');
  });
});
