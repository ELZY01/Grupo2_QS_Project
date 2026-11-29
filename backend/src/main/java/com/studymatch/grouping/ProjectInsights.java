package com.studymatch.grouping;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Explicação e sugestões que o aluno vê no seu grupo, em "Projetos" (Issue #137).
 *
 * <p>Diz porque o aluno ficou naquele grupo, que áreas o grupo tem cobertas e quais faltam,
 * e sugere um papel a cada um conforme as áreas fortes. Respeita a RN26: dos colegas só se usa
 * a área mais forte e quem é o mais forte do grupo em cada área, nunca os níveis. Os níveis
 * numéricos só aparecem para o próprio aluno ({@link Area#myLevel()}). Também não se mostram
 * médias do grupo: com dois membros, a média deixaria adivinhar o nível do colega.
 */
public final class ProjectInsights {

    /** Papel sugerido a quem é forte em cada área. */
    static final Map<String, String> ROLES = Map.of(
            "ORG", "coordenar o planeamento e o quadro de tarefas",
            "TEMPO", "gerir o calendário e lembrar os prazos",
            "PROG", "liderar a parte técnica e rever o código",
            "EQUIPA", "organizar as reuniões e fazer a ponte com o docente");

    /** O que fazer quando ninguém do grupo é forte numa área. */
    static final Map<String, String> GAP_TIPS = Map.of(
            "ORG", "usem um quadro de tarefas (por exemplo, o GitHub Projects) desde o primeiro dia",
            "TEMPO", "marquem entregas intermédias todas as semanas",
            "PROG", "programem em pares e tirem dúvidas cedo com o docente",
            "EQUIPA", "combinem uma reunião curta por semana e registem quem faz o quê");

    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd/MM");

    private ProjectInsights() {
    }

    /**
     * Uma área do grupo.
     *
     * @param code          código da competência
     * @param name          nome da competência
     * @param covered       {@code true} se alguém do grupo tem nível de {@value GroupFormation#STRONG_LEVEL} ou mais
     * @param strongestId   quem é o mais forte do grupo nesta área (só quando está coberta)
     * @param strongestName nome dessa pessoa
     * @param myLevel       nível do próprio aluno nesta área (1 a 5, uma casa decimal), ou {@code null} sem dados
     */
    public record Area(String code, String name, boolean covered, Long strongestId, String strongestName,
                       Double myLevel) {
    }

    /**
     * Uma sugestão.
     *
     * @param area     área a que diz respeito
     * @param personal {@code true} se é só para o próprio aluno (a sua área mais fraca)
     * @param text     o texto
     */
    public record Suggestion(String area, boolean personal, String text) {
    }

    /** Tudo o que o aluno vê sobre o seu grupo. */
    public record Result(List<Area> areas, List<String> reasons, List<Suggestion> suggestions) {
    }

    /**
     * @param codes      competências, pela ordem do perfil (ex.: ORG, TEMPO, PROG, EQUIPA)
     * @param names      nome de cada competência
     * @param group      membros do grupo do aluno, com os níveis do perfil
     * @param me         ID do aluno que está a ver
     * @param stats      estatísticas do grupo do aluno ({@link GroupStatistics#ofAll})
     * @param groupCount nº de grupos da geração
     * @param generated  {@code true} se os grupos vieram do algoritmo; {@code false} se foram feitos à mão
     * @param dueDate    data de entrega, ou {@code null}
     */
    public static Result of(List<String> codes, Map<String, String> names, List<GroupCandidate> group, Long me,
                            GroupStatistics stats, int groupCount, boolean generated, LocalDate dueDate) {
        Objects.requireNonNull(codes, "As competências são obrigatórias.");
        Objects.requireNonNull(group, "O grupo é obrigatório.");
        Objects.requireNonNull(stats, "As estatísticas do grupo são obrigatórias.");
        GroupCandidate mine = group.stream().filter(c -> c.studentId().equals(me)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("O aluno " + me + " não está neste grupo."));
        Map<String, GroupCandidate> strongest = GroupStatistics.strongestByArea(codes, group);

        List<Area> areas = new ArrayList<>();
        for (String code : codes) {
            GroupCandidate best = strongest.get(code);
            boolean covered = best != null && best.level(code) >= GroupFormation.STRONG_LEVEL;
            Double myLevel = mine.level(code);
            areas.add(new Area(code, name(names, code), covered,
                    covered ? best.studentId() : null,
                    covered ? best.name() : null,
                    myLevel == null ? null : Math.round(myLevel * 10) / 10.0));
        }

        List<String> reasons = reasons(codes, names, areas, mine, me, stats, groupCount, generated);
        List<Suggestion> suggestions = suggestions(codes, names, areas, mine, me, dueDate);
        return new Result(areas, reasons, suggestions);
    }

    private static List<String> reasons(List<String> codes, Map<String, String> names, List<Area> areas,
                                        GroupCandidate mine, Long me, GroupStatistics stats, int groupCount,
                                        boolean generated) {
        List<String> reasons = new ArrayList<>();
        reasons.add(generated
                ? "Os alunos foram ordenados pela média do perfil e distribuídos em serpentina (G1, G2, …, G2, G1), "
                        + "para os grupos ficarem com médias parecidas. Depois, o algoritmo trocou alunos entre grupos "
                        + "para cada grupo ter alguém forte no maior número de áreas."
                : "Este grupo foi formado à mão pelo docente.");

        if (groupCount <= 1) {
            reasons.add("É o único grupo deste projeto.");
        } else if (stats.balanced()) {
            reasons.add("O teu grupo ficou equilibrado: a média dele está a menos de "
                    + decimal(GroupFormation.MAX_AVERAGE_GAP) + " da média dos outros grupos.");
        } else {
            reasons.add("O teu grupo ficou um pouco " + (stats.gapToOthers() > 0 ? "acima" : "abaixo")
                    + " da média dos outros grupos.");
        }

        List<String> bringing = areas.stream()
                .filter(a -> me.equals(a.strongestId()))
                .map(Area::name)
                .toList();
        String myBest = bestArea(codes, mine);
        if (!bringing.isEmpty()) {
            reasons.add("Trazes ao grupo " + joinNames(bringing) + ": és quem está mais forte "
                    + (bringing.size() == 1 ? "nessa área." : "nessas áreas."));
        } else if (myBest != null) {
            reasons.add("A tua área mais forte é " + name(names, myBest) + ".");
        } else {
            reasons.add("Ainda não tens perfil (quiz ou notas), por isso contaste com uma média neutra de "
                    + decimal(GroupCandidate.NEUTRAL_AVERAGE) + ".");
        }

        List<String> covered = areas.stream().filter(Area::covered).map(Area::name).toList();
        List<String> missing = areas.stream().filter(a -> !a.covered()).map(Area::name).toList();
        if (missing.isEmpty()) {
            reasons.add("O grupo tem alguém forte em todas as áreas.");
        } else if (covered.isEmpty()) {
            reasons.add("Ainda ninguém do grupo está forte (nível " + decimal(GroupFormation.STRONG_LEVEL)
                    + " ou mais) em nenhuma área.");
        } else {
            reasons.add("O grupo tem alguém forte em " + covered.size() + " de " + areas.size() + " áreas ("
                    + joinNames(covered) + "); falta alguém forte em " + joinNames(missing) + ".");
        }
        return reasons;
    }

    private static List<Suggestion> suggestions(List<String> codes, Map<String, String> names, List<Area> areas,
                                                GroupCandidate mine, Long me, LocalDate dueDate) {
        List<Suggestion> suggestions = new ArrayList<>();
        String due = dueDate == null ? "" : " até " + dueDate.format(DAY_MONTH);

        // Só para o próprio aluno: a área em que está mais fraco.
        String weakest = weakestArea(codes, mine);
        if (weakest != null) {
            Area area = areas.stream().filter(a -> a.code().equals(weakest)).findFirst().orElseThrow();
            String text = area.covered() && !me.equals(area.strongestId())
                    ? "A tua área mais fraca é " + area.name() + ": trabalha essa parte com "
                            + area.strongestName() + ", que é quem está mais forte nela."
                    : "A tua área mais fraca é " + area.name() + ": aproveita este projeto para a treinares.";
            suggestions.add(new Suggestion(weakest, true, text));
        }

        for (Area area : areas) {
            String extra = "TEMPO".equals(area.code()) ? due : "";
            if (area.covered()) {
                String who = me.equals(area.strongestId()) ? "Tu podes" : area.strongestName() + " pode";
                suggestions.add(new Suggestion(area.code(), false,
                        who + " " + ROLES.getOrDefault(area.code(), "ajudar os colegas em " + area.name()) + extra + "."));
            } else {
                suggestions.add(new Suggestion(area.code(), false,
                        "Ninguém se destaca em " + area.name() + ": "
                                + GAP_TIPS.getOrDefault(area.code(), "dividam esta parte por todos") + extra + "."));
            }
        }
        return suggestions;
    }

    /** Área com o nível mais alto do aluno (empate: a primeira pela ordem das competências), ou null sem dados. */
    public static String bestArea(List<String> codes, GroupCandidate candidate) {
        String best = null;
        for (String code : codes) {
            Double level = candidate.level(code);
            if (level != null && (best == null || level > candidate.level(best))) {
                best = code;
            }
        }
        return best;
    }

    /** Área com o nível mais baixo do aluno (empate: a primeira), ou null sem dados. */
    static String weakestArea(List<String> codes, GroupCandidate candidate) {
        String weakest = null;
        for (String code : codes) {
            Double level = candidate.level(code);
            if (level != null && (weakest == null || level < candidate.level(weakest))) {
                weakest = code;
            }
        }
        return weakest;
    }

    /** "A", "A e B", "A, B e C". */
    static String joinNames(List<String> items) {
        if (items.size() <= 1) {
            return items.isEmpty() ? "" : items.get(0);
        }
        return String.join(", ", items.subList(0, items.size() - 1)) + " e " + items.get(items.size() - 1);
    }

    private static String name(Map<String, String> names, String code) {
        return names == null ? code : names.getOrDefault(code, code);
    }

    private static String decimal(double value) {
        return String.valueOf(value).replace('.', ',');
    }
}
