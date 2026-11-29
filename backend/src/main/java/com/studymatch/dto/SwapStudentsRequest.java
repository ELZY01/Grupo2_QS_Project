package com.studymatch.dto;

/**
 * Pedido para trocar dois alunos entre grupos de um contexto (Issue #112).
 */
public record SwapStudentsRequest(
        Long firstStudentId,
        Long secondStudentId
) {
}