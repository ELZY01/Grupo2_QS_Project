package com.studymatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * Nota de 1 a 5 que um aluno dá a um colega do grupo numa área (V13, Issue #26).
 * É anónima: o avaliado só vê médias.
 */
@Entity
@Table(name = "peer_evaluations",
        uniqueConstraints = @UniqueConstraint(name = "uq_pe_group_pair_area",
                columnNames = {"group_id", "evaluator_id", "evaluated_id", "competency_code"}))
public class PeerEvaluation {

    public static final int MIN_SCORE = 1;
    public static final int MAX_SCORE = 5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Column(name = "evaluator_id", nullable = false)
    private Long evaluatorId;

    @Column(name = "evaluated_id", nullable = false)
    private Long evaluatedId;

    @Column(name = "competency_code", nullable = false, length = 20)
    private String competencyCode;

    @Column(name = "score", nullable = false)
    private Integer score;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected PeerEvaluation() {
    }

    public PeerEvaluation(Long groupId, Long evaluatorId, Long evaluatedId, String competencyCode, int score) {
        this.groupId = groupId;
        this.evaluatorId = evaluatorId;
        this.evaluatedId = evaluatedId;
        this.competencyCode = competencyCode;
        this.score = score;
    }

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public Long getGroupId() {
        return groupId;
    }

    public Long getEvaluatorId() {
        return evaluatorId;
    }

    public Long getEvaluatedId() {
        return evaluatedId;
    }

    public String getCompetencyCode() {
        return competencyCode;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
