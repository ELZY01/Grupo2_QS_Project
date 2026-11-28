package com.studymatch.repository;

import com.studymatch.model.PeerEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Avaliações entre pares (V13, Issue #26). */
public interface PeerEvaluationRepository extends JpaRepository<PeerEvaluation, Long> {

    /** O que um aluno deu aos colegas de um grupo. */
    List<PeerEvaluation> findByGroupIdAndEvaluatorId(Long groupId, Long evaluatorId);

    /** Quantos colegas diferentes já avaliaram um aluno num grupo. */
    @Query("select count(distinct e.evaluatorId) from PeerEvaluation e "
            + "where e.groupId = :groupId and e.evaluatedId = :evaluatedId")
    long countEvaluators(@Param("groupId") Long groupId, @Param("evaluatedId") Long evaluatedId);

    /** Todas as notas que um aluno recebeu (de todos os projetos): para o perfil. */
    List<PeerEvaluation> findByEvaluatedId(Long evaluatedId);
}
