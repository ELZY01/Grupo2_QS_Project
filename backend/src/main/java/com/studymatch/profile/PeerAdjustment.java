package com.studymatch.profile;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Avaliação entre pares no perfil (Issue #26).
 *
 * <p>Em cada área, a média das notas que os colegas deram ao aluno (1 a 5) pesa
 * {@value #PEER_WEIGHT} no nível: {@code nível = 80% × nível do quiz e das notas + 20% × média dos colegas}.
 * Se os colegas dão mais do que o nível atual, o nível sobe; se dão menos, desce.
 * Uma área sem dados (nem quiz nem notas) não muda: a avaliação ajusta, não cria níveis.
 */
public final class PeerAdjustment {

    /** Peso da média dos colegas no nível de cada área. */
    public static final double PEER_WEIGHT = 0.2;

    private PeerAdjustment() {
    }

    /**
     * Média de uma área e quantos colegas diferentes avaliaram.
     */
    public record PeerScore(double average, int evaluators) {
    }

    /** Uma nota recebida: quem avaliou, em que área e quanto. */
    public record Rating(Long evaluatorId, String competencyCode, int score) {
    }

    /** Média por área e nº de colegas que avaliaram, a partir das notas recebidas. */
    public static Map<String, PeerScore> averages(List<Rating> ratings) {
        Map<String, double[]> sums = new HashMap<>();
        Map<String, Set<Long>> evaluators = new HashMap<>();
        for (Rating rating : ratings) {
            double[] acc = sums.computeIfAbsent(rating.competencyCode(), code -> new double[2]);
            acc[0] += rating.score();
            acc[1]++;
            evaluators.computeIfAbsent(rating.competencyCode(), code -> new HashSet<>()).add(rating.evaluatorId());
        }
        Map<String, PeerScore> result = new HashMap<>();
        sums.forEach((code, acc) -> result.put(code, new PeerScore(acc[0] / acc[1], evaluators.get(code).size())));
        return result;
    }

    /** O perfil com a média dos colegas aplicada a cada área com dados. */
    public static StudentProfile apply(StudentProfile profile, Map<String, PeerScore> peers) {
        Objects.requireNonNull(profile, "O perfil é obrigatório.");
        if (peers == null || peers.isEmpty()) {
            return profile;
        }
        List<CompetencyLevel> adjusted = profile.competencies().stream()
                .map(level -> {
                    PeerScore peer = peers.get(level.competencyCode());
                    Double value = adjust(level.level(), peer);
                    return Objects.equals(value, level.level())
                            ? level
                            : new CompetencyLevel(level.competencyCode(), value, level.origin(), level.quizWeight(),
                                    level.quizLevel(), level.historyLevel(), level.contributions());
                })
                .toList();
        return new StudentProfile(profile.completedCourseUnits(), profile.quizWeight(), adjusted);
    }

    /** O nível com a média dos colegas; sem nível ou sem avaliações fica igual. */
    public static Double adjust(Double level, PeerScore peer) {
        if (level == null || peer == null) {
            return level;
        }
        double value = (1 - PEER_WEIGHT) * level + PEER_WEIGHT * peer.average();
        return Math.min(5.0, Math.max(1.0, value));
    }
}
