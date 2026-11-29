package com.studymatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Registo transacional de uma troca manual de dois alunos entre grupos (Issue #112, RN25).
 */
@Entity
@Table(name = "group_swap_logs")
public class GroupSwapLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "context_id", nullable = false)
    private GroupContext context;

    @Column(name = "generation_number", nullable = false)
    private Integer generationNumber;

    @Column(name = "performed_by", nullable = false)
    private String performedBy;

    @Column(name = "swapped_at", nullable = false)
    private LocalDateTime swappedAt;

    @Column(name = "first_student_id", nullable = false)
    private Long firstStudentId;

    @Column(name = "first_previous_group_number", nullable = false)
    private Integer firstPreviousGroupNumber;

    @Column(name = "second_student_id", nullable = false)
    private Long secondStudentId;

    @Column(name = "second_previous_group_number", nullable = false)
    private Integer secondPreviousGroupNumber;

    public GroupSwapLog() {
    }

    public GroupSwapLog(GroupContext context,
                        Integer generationNumber,
                        String performedBy,
                        Long firstStudentId,
                        Integer firstPreviousGroupNumber,
                        Long secondStudentId,
                        Integer secondPreviousGroupNumber) {
        this.context = context;
        this.generationNumber = generationNumber;
        this.performedBy = performedBy;
        this.firstStudentId = firstStudentId;
        this.firstPreviousGroupNumber = firstPreviousGroupNumber;
        this.secondStudentId = secondStudentId;
        this.secondPreviousGroupNumber = secondPreviousGroupNumber;
    }

    @PrePersist
    protected void onCreate() {
        if (swappedAt == null) {
            swappedAt = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public GroupContext getContext() {
        return context;
    }

    public Integer getGenerationNumber() {
        return generationNumber;
    }

    public String getPerformedBy() {
        return performedBy;
    }

    public LocalDateTime getSwappedAt() {
        return swappedAt;
    }

    public Long getFirstStudentId() {
        return firstStudentId;
    }

    public Integer getFirstPreviousGroupNumber() {
        return firstPreviousGroupNumber;
    }

    public Long getSecondStudentId() {
        return secondStudentId;
    }

    public Integer getSecondPreviousGroupNumber() {
        return secondPreviousGroupNumber;
    }
}