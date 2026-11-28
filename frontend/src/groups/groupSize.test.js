import { describe, expect, it } from 'vitest';
import {
  GROUP_SIZE_OPTIONS,
  describeGroupSize,
  describePlan,
  groupSizeError,
  planGroups,
} from './groupPlan.js';

// Máximo de alunos por grupo escolhido pelo docente (#106, R5), igual ao SnakeGroupFormation.

describe('planGroups com máximo escolhido', () => {
  it.each([
    [13, 5, [5, 4, 4]],
    [12, 3, [3, 3, 3, 3]],
    [7, 3, [3, 2, 2]],
    [7, 2, [2, 2, 2, 1]],
    [6, 5, [3, 3]],
    [4, 10, [4]],
  ])('%i alunos, até %i → %j', (n, max, expected) => {
    expect(planGroups(n, max)).toEqual(expected);
  });

  it('accepts the size as text (value of the select)', () => {
    expect(planGroups(7, '3')).toEqual([3, 2, 2]);
  });

  it('without students or with an invalid maximum there is no plan', () => {
    expect(planGroups(0, 3)).toBeNull();
    expect(planGroups(5, 1)).toBeNull();
  });

  it('without a maximum keeps the rule of 4 or 5', () => {
    expect(planGroups(9, null)).toEqual([5, 4]);
    expect(planGroups(7)).toBeNull();
  });
});

describe('textos do tamanho dos grupos', () => {
  it('describes the plan with the chosen maximum', () => {
    expect(describePlan(7, 3)).toBe('7 alunos → 3 grupos (3 + 2 + 2)');
    expect(describePlan(7)).toBe('Com 7 alunos não dá para fazer grupos de 4 ou 5.');
  });

  it('offers balanced plus 2 to 10', () => {
    expect(GROUP_SIZE_OPTIONS[0]).toEqual({ value: '', label: 'Equilibrado (4 ou 5)' });
    expect(GROUP_SIZE_OPTIONS.slice(1).map((o) => o.value)).toEqual(['2', '3', '4', '5', '6', '7', '8', '9', '10']);
    expect(GROUP_SIZE_OPTIONS[2].label).toBe('Até 3 por grupo');
  });

  it('describes the size of a work', () => {
    expect(describeGroupSize(null)).toBe('equilibrado (4 ou 5)');
    expect(describeGroupSize(3)).toBe('até 3 por grupo');
  });
});

describe('groupSizeError com máximo escolhido', () => {
  it('accepts from 1 to the maximum', () => {
    expect(groupSizeError(1, 3)).toBeNull();
    expect(groupSizeError(3, 3)).toBeNull();
    expect(groupSizeError(4, 3)).toBe('Neste trabalho um grupo pode ter até 3 alunos (escolheste 4).');
  });

  it('without a maximum still asks for 4 or 5', () => {
    expect(groupSizeError(3)).toBe('Um grupo tem de ter entre 4 e 5 alunos (escolheste 3).');
    expect(groupSizeError(5, null)).toBeNull();
  });
});
