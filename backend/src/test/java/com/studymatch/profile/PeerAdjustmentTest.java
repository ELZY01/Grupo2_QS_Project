package com.studymatch.profile;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Avaliação entre pares no perfil (Issue #26): a média dos colegas pesa 20% no nível de cada área.
 */
class PeerAdjustmentTest {

    @Test
    void theColleaguesAverageWeighsTwentyPercent() {
        assertEquals(0.8 * 3.0 + 0.2 * 5.0, PeerAdjustment.adjust(3.0, new PeerAdjustment.PeerScore(5.0, 2)), 1e-9);
        assertEquals(0.8 * 4.0 + 0.2 * 1.0, PeerAdjustment.adjust(4.0, new PeerAdjustment.PeerScore(1.0, 3)), 1e-9);
    }

    @Test
    void goodRatingsRaiseTheLevelAndBadRatingsLowerIt() {
        PeerAdjustment.PeerScore high = new PeerAdjustment.PeerScore(5.0, 1);
        PeerAdjustment.PeerScore low = new PeerAdjustment.PeerScore(1.0, 1);

        assertEquals(true, PeerAdjustment.adjust(3.0, high) > 3.0);
        assertEquals(true, PeerAdjustment.adjust(3.0, low) < 3.0);
        assertEquals(3.0, PeerAdjustment.adjust(3.0, new PeerAdjustment.PeerScore(3.0, 1)), 1e-9);
    }

    @Test
    void theLevelStaysBetweenOneAndFive() {
        assertEquals(5.0, PeerAdjustment.adjust(5.0, new PeerAdjustment.PeerScore(5.0, 1)));
        assertEquals(1.0, PeerAdjustment.adjust(1.0, new PeerAdjustment.PeerScore(1.0, 1)));
    }

    @Test
    void withoutDataOrWithoutRatingsNothingChanges() {
        assertNull(PeerAdjustment.adjust(null, new PeerAdjustment.PeerScore(5.0, 1)));
        assertEquals(2.5, PeerAdjustment.adjust(2.5, null));
    }

    @Test
    void averagesCountEachEvaluatorOncePerArea() {
        Map<String, PeerAdjustment.PeerScore> averages = PeerAdjustment.averages(List.of(
                new PeerAdjustment.Rating(1L, "PROG", 5),
                new PeerAdjustment.Rating(2L, "PROG", 4),
                new PeerAdjustment.Rating(1L, "ORG", 2),
                // A mesma pessoa noutro projeto: conta para a média, mas é o mesmo avaliador.
                new PeerAdjustment.Rating(1L, "ORG", 4)));

        assertEquals(4.5, averages.get("PROG").average(), 1e-9);
        assertEquals(2, averages.get("PROG").evaluators());
        assertEquals(3.0, averages.get("ORG").average(), 1e-9);
        assertEquals(1, averages.get("ORG").evaluators());
        assertEquals(Map.of(), PeerAdjustment.averages(List.of()));
    }

    @Test
    void applyAdjustsOnlyTheAreasWithRatingsAndData() {
        CompetencyLevel prog = level("PROG", 3.0);
        CompetencyLevel org = level("ORG", 4.0);
        CompetencyLevel equipa = level("EQUIPA", null);
        StudentProfile profile = new StudentProfile(2, 0.5, List.of(prog, org, equipa));

        StudentProfile adjusted = PeerAdjustment.apply(profile, Map.of(
                "PROG", new PeerAdjustment.PeerScore(5.0, 2),
                "EQUIPA", new PeerAdjustment.PeerScore(5.0, 2)));

        assertEquals(3.4, adjusted.competencies().get(0).level(), 1e-9);
        // Sem avaliações em ORG e sem dados em EQUIPA: ficam iguais (o mesmo objeto).
        assertSame(org, adjusted.competencies().get(1));
        assertSame(equipa, adjusted.competencies().get(2));
        assertEquals(2, adjusted.completedCourseUnits());
        assertEquals(0.5, adjusted.quizWeight());
        assertSame(profile, PeerAdjustment.apply(profile, Map.of()));
        assertSame(profile, PeerAdjustment.apply(profile, null));
        assertThrows(NullPointerException.class, () -> PeerAdjustment.apply(null, Map.of()));
    }

    private static CompetencyLevel level(String code, Double value) {
        return new CompetencyLevel(code, value, value == null ? LevelOrigin.NO_DATA : LevelOrigin.QUIZ, 1.0, value,
                null, List.of());
    }
}
