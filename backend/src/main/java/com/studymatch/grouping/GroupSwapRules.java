package com.studymatch.grouping;

import java.util.Objects;

/**
 * Regras puras para validar a troca manual de dois alunos entre grupos (Issue #112).
 */
public final class GroupSwapRules {

    private GroupSwapRules() {
    }

    /**
     * Valida que os dois alunos são distintos e pertencem a grupos diferentes
     * do mesmo contexto/geração.
     *
     * @param firstStudentId       ID do primeiro aluno
     * @param firstGroupId         ID do grupo atual do primeiro aluno
     * @param secondStudentId      ID do segundo aluno
     * @param secondGroupId        ID do grupo atual do segundo aluno
     * @throws IllegalArgumentException se os alunos forem iguais ou estiverem no mesmo grupo
     */
    public static void validateDifferentGroups(Long firstStudentId,
                                               Long firstGroupId,
                                               Long secondStudentId,
                                               Long secondGroupId) {
        Objects.requireNonNull(firstStudentId, "O ID do primeiro aluno é obrigatório.");
        Objects.requireNonNull(secondStudentId, "O ID do segundo aluno é obrigatório.");
        Objects.requireNonNull(firstGroupId, "O grupo do primeiro aluno é obrigatório.");
        Objects.requireNonNull(secondGroupId, "O grupo do segundo aluno é obrigatório.");

        if (firstStudentId.equals(secondStudentId)) {
            throw new IllegalArgumentException(
                    "Os dois alunos a trocar têm de ser diferentes."
            );
        }

        if (firstGroupId.equals(secondGroupId)) {
            throw new IllegalArgumentException(
                    "Os dois alunos têm de estar em grupos diferentes do mesmo contexto."
            );
        }
    }
}