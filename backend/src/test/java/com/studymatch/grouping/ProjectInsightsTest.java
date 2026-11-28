package com.studymatch.grouping;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Explicação e sugestões do grupo em "Projetos" (Issue #137), com a RN26:
 * dos colegas só se usa a área mais forte e quem é o mais forte em cada área.
 */
class ProjectInsightsTest {

    private static final List<String> CODES = List.of("ORG", "TEMPO", "PROG", "EQUIPA");
    private static final Map<String, String> NAMES = Map.of(
            "ORG", "Organização", "TEMPO", "Gestão de tempo", "PROG", "Programação", "EQUIPA", "Trabalho em grupo");

    // Ana: forte em ORG, fraca em PROG. Rui: forte em PROG. Eva: forte em EQUIPA. Ninguém forte em TEMPO.
    private static final GroupCandidate ANA = candidate(1, "Ana", 4.6, 3.0, 1.8, 3.0);
    private static final GroupCandidate RUI = candidate(2, "Rui", 2.0, 2.5, 4.8, 2.0);
    private static final GroupCandidate EVA = candidate(3, "Eva", 3.0, 3.2, 2.5, 4.0);
    private static final List<GroupCandidate> GROUP = List.of(ANA, RUI, EVA);

    @Test
    void eachAreaSaysIfItIsCoveredAndWhoIsTheStrongestButOnlyMyLevel() {
        ProjectInsights.Result result = insights(GROUP, 1L, 3, true, null);

        ProjectInsights.Area org = area(result, "ORG");
        assertTrue(org.covered());
        assertEquals("Ana", org.strongestName());
        assertEquals(4.6, org.myLevel());
        ProjectInsights.Area prog = area(result, "PROG");
        assertEquals("Rui", prog.strongestName());
        // RN26: o nível que aparece é o da própria Ana, não o do Rui.
        assertEquals(1.8, prog.myLevel());
        ProjectInsights.Area tempo = area(result, "TEMPO");
        assertFalse(tempo.covered());
        assertNull(tempo.strongestId());
        assertNull(tempo.strongestName());
    }

    @Test
    void theReasonsExplainTheAlgorithmTheBalanceWhatIBringAndWhatIsMissing() {
        List<String> reasons = insights(GROUP, 1L, 3, true, null).reasons();

        assertTrue(reasons.get(0).contains("serpentina"));
        assertTrue(reasons.get(1).startsWith("O teu grupo ficou equilibrado"));
        assertEquals("Trazes ao grupo Organização: és quem está mais forte nessa área.", reasons.get(2));
        assertEquals("O grupo tem alguém forte em 3 de 4 áreas (Organização, Programação e Trabalho em grupo); "
                + "falta alguém forte em Gestão de tempo.", reasons.get(3));
    }

    @Test
    void myWeakestAreaIsPairedWithTheStrongestColleagueAndEveryAreaGetsARoleOrATip() {
        List<ProjectInsights.Suggestion> suggestions = insights(GROUP, 1L, 3, true, LocalDate.of(2026, 12, 18))
                .suggestions();

        ProjectInsights.Suggestion personal = suggestions.get(0);
        assertTrue(personal.personal());
        assertEquals("PROG", personal.area());
        assertEquals("A tua área mais fraca é Programação: trabalha essa parte com Rui, que é quem está mais forte nela.",
                personal.text());
        assertEquals("Tu podes coordenar o planeamento e o quadro de tarefas.", suggestions.get(1).text());
        assertEquals("Ninguém se destaca em Gestão de tempo: marquem entregas intermédias todas as semanas até 18/12.",
                suggestions.get(2).text());
        assertEquals("Rui pode liderar a parte técnica e rever o código.", suggestions.get(3).text());
        assertEquals("Eva pode organizar as reuniões e fazer a ponte com o docente.", suggestions.get(4).text());
        assertEquals(5, suggestions.size());
    }

    @Test
    void whenIAmTheStrongestInMyWeakestAreaThereIsNobodyToPairWith() {
        GroupCandidate low = candidate(4, "Leo", 2.0, 1.0, 2.0, 2.0);
        GroupCandidate lower = candidate(5, "Mia", 1.0, 1.0, 1.0, 1.0);

        List<ProjectInsights.Suggestion> suggestions = insights(List.of(low, lower), 4L, 2, true, null).suggestions();

        assertEquals("A tua área mais fraca é Gestão de tempo: aproveita este projeto para a treinares.",
                suggestions.get(0).text());
        // Ninguém é forte em nada: só dicas para as lacunas.
        assertTrue(suggestions.stream().skip(1).allMatch(s -> s.text().startsWith("Ninguém se destaca em")));
    }

    @Test
    void withoutAProfileTheStudentCountedAsNeutralAndHasNoPersonalTip() {
        GroupCandidate noData = new GroupCandidate(9L, "a9", "Novo", new HashMap<>());

        ProjectInsights.Result result = insights(List.of(ANA, noData), 9L, 2, true, null);

        assertTrue(result.reasons().contains(
                "Ainda não tens perfil (quiz ou notas), por isso contaste com uma média neutra de 3,0."));
        assertTrue(result.suggestions().stream().noneMatch(ProjectInsights.Suggestion::personal));
        assertNull(area(result, "ORG").myLevel());
    }

    @Test
    void aColleagueWhoIsStrongerEverywhereLeavesMeWithMyBestArea() {
        GroupCandidate me = candidate(7, "Zé", 3.0, 3.6, 3.0, 3.0);
        GroupCandidate star = candidate(8, "Bia", 5.0, 5.0, 5.0, 5.0);

        List<String> reasons = insights(List.of(me, star), 7L, 2, true, null).reasons();

        assertTrue(reasons.contains("A tua área mais forte é Gestão de tempo."));
        assertTrue(reasons.contains("O grupo tem alguém forte em todas as áreas."));
    }

    @Test
    void theBalanceAndHowTheGroupWasMadeAreDescribed() {
        GroupStatistics above = new GroupStatistics(1, 3, 4.0, 0.9, false, List.of());
        GroupStatistics below = new GroupStatistics(1, 3, 2.0, -0.9, false, List.of());

        assertEquals("O teu grupo ficou um pouco acima da média dos outros grupos.",
                ProjectInsights.of(CODES, NAMES, GROUP, 1L, above, 3, true, null).reasons().get(1));
        assertEquals("O teu grupo ficou um pouco abaixo da média dos outros grupos.",
                ProjectInsights.of(CODES, NAMES, GROUP, 1L, below, 3, true, null).reasons().get(1));
        List<String> single = insights(GROUP, 1L, 1, false, null).reasons();
        assertEquals("Este grupo foi formado à mão pelo docente.", single.get(0));
        assertEquals("É o único grupo deste projeto.", single.get(1));
    }

    @Test
    void anAreaWithoutAKnownRoleOrNameStillGetsATextAndNoNamesUseTheCodes() {
        GroupCandidate a = new GroupCandidate(1L, "a1", "Ana", new LinkedHashMap<>(Map.of("XYZ", 4.0)));
        GroupCandidate b = new GroupCandidate(2L, "a2", "Rui", new LinkedHashMap<>(Map.of("XYZ", 2.0, "ABC", 1.0)));
        GroupStatistics stats = GroupStatistics.ofAll(List.of("XYZ", "ABC"), List.of(List.of(a, b))).get(0);

        ProjectInsights.Result result = ProjectInsights.of(List.of("XYZ", "ABC"), null, List.of(a, b), 2L, stats, 1,
                true, null);

        assertTrue(result.suggestions().contains(new ProjectInsights.Suggestion("XYZ", false, "Ana pode ajudar os colegas em XYZ.")));
        assertTrue(result.suggestions().contains(new ProjectInsights.Suggestion("ABC", false,
                "Ninguém se destaca em ABC: dividam esta parte por todos.")));
        assertTrue(result.reasons().contains("O grupo tem alguém forte em 1 de 2 áreas (XYZ); falta alguém forte em ABC."));
        assertTrue(result.suggestions().get(0).personal());
        assertEquals("A tua área mais fraca é ABC: aproveita este projeto para a treinares.",
                result.suggestions().get(0).text());
    }

    @Test
    void aStudentOutsideTheGroupIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> insights(GROUP, 99L, 3, true, null));
    }

    @Test
    void bestAndWeakestAreaUseTheFirstOneOnTies() {
        GroupCandidate flat = candidate(1, "Flat", 3.0, 3.0, 3.0, 3.0);

        assertEquals("ORG", ProjectInsights.bestArea(CODES, flat));
        assertEquals("ORG", ProjectInsights.weakestArea(CODES, flat));
        assertEquals("PROG", ProjectInsights.weakestArea(CODES, ANA));
        assertNull(ProjectInsights.bestArea(CODES, new GroupCandidate(2L, "a2", "X", Map.of())));
    }

    @Test
    void namesAreJoinedInPortuguese() {
        assertEquals("", ProjectInsights.joinNames(List.of()));
        assertEquals("A", ProjectInsights.joinNames(List.of("A")));
        assertEquals("A e B", ProjectInsights.joinNames(List.of("A", "B")));
        assertEquals("A, B e C", ProjectInsights.joinNames(List.of("A", "B", "C")));
    }

    // --- Ajudas -----------------------------------------------------------

    private static ProjectInsights.Result insights(List<GroupCandidate> group, Long me, int groupCount,
                                                   boolean generated, LocalDate dueDate) {
        GroupStatistics stats = GroupStatistics.ofAll(CODES, List.of(group)).get(0);
        return ProjectInsights.of(CODES, NAMES, group, me, stats, groupCount, generated, dueDate);
    }

    private static ProjectInsights.Area area(ProjectInsights.Result result, String code) {
        return result.areas().stream().filter(a -> a.code().equals(code)).findFirst().orElseThrow();
    }

    private static GroupCandidate candidate(long id, String name, double org, double tempo, double prog, double equipa) {
        Map<String, Double> levels = new LinkedHashMap<>();
        levels.put("ORG", org);
        levels.put("TEMPO", tempo);
        levels.put("PROG", prog);
        levels.put("EQUIPA", equipa);
        return new GroupCandidate(id, "a" + id, name, levels);
    }
}
