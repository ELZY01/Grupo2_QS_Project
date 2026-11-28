package com.studymatch.dto;

import java.util.List;
import java.util.Map;

/** Pedidos e respostas da avaliação entre pares (Issue #26). */
public final class PeerEvaluationDtos {

    private PeerEvaluationDtos() {
    }

    /** Uma área do perfil (código e nome). */
    public record Area(String code, String name) {
    }

    /**
     * Um colega a avaliar e as notas que o aluno já lhe deu (vazio se ainda não avaliou).
     */
    public record Colleague(Long id, String name, Map<String, Integer> scores) {
    }

    /**
     * O formulário da avaliação de um grupo.
     *
     * @param open           se a avaliação está aberta (projeto terminado ou prazo passado)
     * @param done           se o aluno já avaliou todos os colegas em todas as áreas
     * @param evaluatorsOfMe quantos colegas já avaliaram o próprio aluno neste grupo
     */
    public record Form(Long groupId, String projectName, boolean open, boolean done, List<Area> areas,
                       List<Colleague> colleagues, long evaluatorsOfMe) {
    }

    /** As notas para um colega: área → 1 a 5. */
    public record Scores(Long studentId, Map<String, Integer> scores) {
    }

    /** O aluno envia as notas para todos os colegas. */
    public record Submit(List<Scores> evaluations) {
    }
}
