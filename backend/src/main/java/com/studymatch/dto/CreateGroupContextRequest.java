package com.studymatch.dto;

import java.util.List;

/**
 * Pedido para criar um contexto de grupos (um trabalho).
 *
 * @param name       nome do trabalho
 * @param studentIds alunos elegíveis
 * @param groupSize  máximo de alunos por grupo escolhido pelo docente; {@code null} = equilibrado (4 ou 5)
 */
public record CreateGroupContextRequest(
        String name,
        List<Long> studentIds,
        Integer groupSize
) {

    /** Pedido sem tamanho escolhido: grupos equilibrados de 4 ou 5. */
    public CreateGroupContextRequest(String name, List<Long> studentIds) {
        this(name, studentIds, null);
    }
}
