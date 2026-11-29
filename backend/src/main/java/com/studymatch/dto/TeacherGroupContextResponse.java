package com.studymatch.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Contexto de agrupamento de uma UC, visto na área do docente (Issue #106, US10).
 * É também o trabalho: tem o enunciado, a data de entrega e o tamanho dos grupos.
 *
 * @param id               ID do contexto
 * @param courseUnitId     UC a que pertence
 * @param name             nome da atividade
 * @param studentCount     nº de alunos elegíveis
 * @param createdAt        data de criação
 * @param generatedAt      data da última geração automática, ou {@code null}
 * @param generationNumber geração mais recente com grupos, ou {@code null} se ainda não há grupos
 * @param description      enunciado do trabalho, ou {@code null}
 * @param dueDate          data de entrega, ou {@code null}
 * @param groupSize        máximo de alunos por grupo, ou {@code null} se é equilibrado (4 ou 5)
 * @param finishedAt       quando o docente terminou o projeto (abre a avaliação entre pares, #26), ou {@code null}
 */
public record TeacherGroupContextResponse(
        Long id,
        Long courseUnitId,
        String name,
        int studentCount,
        LocalDateTime createdAt,
        LocalDateTime generatedAt,
        Integer generationNumber,
        String description,
        LocalDate dueDate,
        Integer groupSize,
        LocalDateTime finishedAt) {

    /** Contexto sem informação do trabalho (equilibrado, sem enunciado nem data). */
    public TeacherGroupContextResponse(Long id, Long courseUnitId, String name, int studentCount,
                                       LocalDateTime createdAt, LocalDateTime generatedAt,
                                       Integer generationNumber) {
        this(id, courseUnitId, name, studentCount, createdAt, generatedAt, generationNumber, null, null, null, null);
    }
}
