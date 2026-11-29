package com.studymatch.grouping;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Máximo de alunos por grupo escolhido pelo docente (Issue #106, R5:
 * "tamanho 4–5 por omissão, configurável por contexto").
 */
class ChosenGroupSizeTest {

    private static final List<String> CODES = List.of("ORG", "TEMPO", "PROG", "EQUIPA");

    private final SnakeGroupFormation formation = new SnakeGroupFormation();

    @ParameterizedTest(name = "{0} alunos, até {1} → {2}")
    @CsvSource({
            "13, 5, 5 4 4",
            "12, 3, 3 3 3 3",
            "7, 3, 3 2 2",
            "7, 2, 2 2 2 1",
            "6, 5, 3 3",
            "4, 10, 4",
            "1, 2, 1",
            "20, 4, 4 4 4 4 4",
    })
    void planSizesNeverPassTheMaximumAndAreAsEvenAsPossible(int n, int max, String expected) {
        List<Integer> sizes = SnakeGroupFormation.planSizes(n, max);

        assertEquals(Arrays.stream(expected.split(" ")).map(Integer::valueOf).toList(), sizes);
        assertEquals(n, sizes.stream().mapToInt(Integer::intValue).sum());
        assertTrue(sizes.stream().allMatch(size -> size <= max));
        int biggest = sizes.stream().mapToInt(Integer::intValue).max().orElseThrow();
        int smallest = sizes.stream().mapToInt(Integer::intValue).min().orElseThrow();
        assertTrue(biggest - smallest <= 1, "os grupos diferem no máximo 1 aluno");
    }

    @Test
    void withoutAMaximumTheRuleOfFourOrFiveStays() {
        assertEquals(SnakeGroupFormation.planSizes(23), SnakeGroupFormation.planSizes(23, null));
        assertThrows(ImpossibleGroupConfigurationException.class, () -> SnakeGroupFormation.planSizes(7, null));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 1, 11, 50})
    void aMaximumOutsideTwoToTenIsRejected(int max) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> SnakeGroupFormation.planSizes(10, max));
        assertTrue(e.getMessage().contains("entre 2 e 10"));
    }

    @Test
    void withoutStudentsThereIsNothingToForm() {
        assertThrows(ImpossibleGroupConfigurationException.class, () -> SnakeGroupFormation.planSizes(0, 3));
    }

    @Test
    void distributeUsesTheChosenMaximumAndPutsEveryStudentInOneGroup() {
        List<GroupCandidate> students = students(13);

        List<List<GroupCandidate>> groups = formation.distribute(students, 3);

        assertEquals(5, groups.size());
        assertTrue(groups.stream().allMatch(g -> g.size() <= 3));
        Set<Long> seen = new HashSet<>();
        groups.forEach(g -> g.forEach(s -> assertTrue(seen.add(s.studentId()), "aluno repetido")));
        assertEquals(13, seen.size());
    }

    @Test
    void formWithAMaximumKeepsTheSizesAfterImprovingComplementarity() {
        GroupFormationResult result = formation.form(CODES, students(10), 2);

        assertEquals(5, result.groups().size());
        assertTrue(result.groups().stream().allMatch(g -> g.members().size() == 2));
    }

    @Test
    void formWithoutAMaximumIsTheSameAsBefore() {
        List<GroupCandidate> students = students(9);

        assertEquals(formation.form(CODES, students).groups().stream().map(FormedGroup::members).toList(),
                formation.form(CODES, students, null).groups().stream().map(FormedGroup::members).toList());
    }

    @Test
    void anOldStrategyAcceptsNoMaximumButRefusesAChosenOne() {
        GroupFormationResult fixed = new GroupFormationResult(List.of(), 0.0);
        GroupFormation old = (codes, candidates) -> fixed;

        assertSame(fixed, old.form(CODES, List.of(), null));
        assertThrows(UnsupportedOperationException.class, () -> old.form(CODES, List.of(), 3));
    }

    @Test
    void theLimitsOfAManualGroupFollowTheChosenMaximum() {
        assertSame(GroupSizeLimits.DEFAULT, GroupSizeLimits.forGroupSize(null));

        GroupSizeLimits upToThree = GroupSizeLimits.forGroupSize(3);
        assertEquals(1, upToThree.min());
        assertEquals(3, upToThree.max());
        assertTrue(upToThree.allows(1));
        assertTrue(upToThree.allows(3));
        assertFalse(upToThree.allows(4));
    }

    private static List<GroupCandidate> students(int n) {
        List<GroupCandidate> list = new ArrayList<>();
        for (int i = 1; i <= n; i++) {
            double level = 1 + (i % 5);
            list.add(new GroupCandidate((long) i, String.format("a%03d", i), "Aluno " + i,
                    Map.of("ORG", level, "TEMPO", 6 - level, "PROG", level, "EQUIPA", 3.0)));
        }
        return list;
    }
}
