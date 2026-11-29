import { cleanup, render, screen } from '@testing-library/react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import CompetencyProfile from './CompetencyProfile';

// Avaliação entre pares no "Como é calculado" (#26): a média dos colegas pesa 20% no nível.

const competency = (extra) => ({
  code: 'PROG', name: 'Programação', level: 3.4, origin: 'MIXED', quizWeight: 0.5, quizLevel: 3.0,
  historyLevel: 3.0, contributions: [], peerLevel: null, peerEvaluators: 0, levelBeforePeers: null, ...extra,
});

const profile = (competencies) => ({
  studentId: 7, studentName: 'Ana Silva', completedCourseUnits: 1, quizWeight: 0.5, quizCompleted: true, competencies,
});

const jsonResponse = (body) => ({ ok: true, status: 200, json: async () => body });

describe('CompetencyProfile com a avaliação dos colegas', () => {
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it('explains how the colleagues changed the level', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(jsonResponse(profile([
      competency({ peerLevel: 5.0, peerEvaluators: 2, levelBeforePeers: 3.0 }),
    ])));
    render(<CompetencyProfile studentId={7} />);

    expect(await screen.findByText('Colegas')).toBeInTheDocument();
    expect(screen.getByText(/2 colegas · conta 20% \(o nível passou de 3,0 para 3,4\)/)).toBeInTheDocument();
  });

  it('says nothing about colleagues when nobody evaluated', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(jsonResponse(profile([competency({})])));
    render(<CompetencyProfile studentId={7} />);

    await screen.findAllByText(/Programação/);
    expect(screen.queryByText('Colegas')).not.toBeInTheDocument();
  });

  it('uses the singular with one colleague', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValue(jsonResponse(profile([
      competency({ level: 2.8, peerLevel: 1.0, peerEvaluators: 1, levelBeforePeers: 3.25 }),
    ])));
    render(<CompetencyProfile studentId={7} />);

    expect(await screen.findByText(/1 colega · conta 20%/)).toBeInTheDocument();
  });
});
