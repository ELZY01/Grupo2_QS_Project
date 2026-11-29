package com.studymatch.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Resposta da troca de dois alunos entre grupos de um contexto (Issue #112).
 *
 * @param contextId        ID do contexto
 * @param generationNumber geração atualizada
 * @param maxAverageGap    limite de equilíbrio entre médias de grupos (RN24: 0,5)
 * @param averageSpread    diferença atual entre a maior e a menor média de grupo
 * @param balanced         {@code true} se {@code averageSpread} <= {@code maxAverageGap}
 * @param warning          aviso caso a diferença de médias ultrapasse 0,5; {@code null} caso contrário
 * @param swap             dados da troca registada (RN25)
 * @param groups           grupos da geração com as médias recalculadas
 */
public record SwapStudentsResponse(
        Long contextId,
        Integer generationNumber,
        double maxAverageGap,
        double averageSpread,
        boolean balanced,
        String warning,
        SwapAudit swap,
        List<GeneratedGroupResponse> groups
) {

    public SwapStudentsResponse {
        groups = List.copyOf(groups);
    }

    /**
     * Registo da troca efetuada (RN25: quem, quando, que alunos).
     */
    public record SwapAudit(
            Long id,
            String performedBy,
            LocalDateTime swappedAt,
            Long firstStudentId,
            Integer firstPreviousGroupNumber,
            Long secondStudentId,
            Integer secondPreviousGroupNumber
    ) {
    }
}