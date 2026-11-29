package com.studymatch.dto;

import java.time.LocalDate;

/**
 * Informação de um trabalho que o docente edita no separador "Trabalho".
 *
 * @param name        nome do trabalho (obrigatório)
 * @param description enunciado, escrito ou importado de um documento (pode ficar vazio)
 * @param dueDate     data de entrega (opcional)
 * @param groupSize   máximo de alunos por grupo; {@code null} = equilibrado (4 ou 5)
 */
public record UpdateGroupContextRequest(
        String name,
        String description,
        LocalDate dueDate,
        Integer groupSize
) {
}
