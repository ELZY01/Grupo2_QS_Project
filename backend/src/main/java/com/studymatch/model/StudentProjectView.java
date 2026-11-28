package com.studymatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/**
 * Quando um aluno abriu um projeto (contexto de grupos) em "Projetos" (V11, Issue #137).
 * Serve para a notificação: o projeto é novo se o aluno nunca o abriu ou se mudou depois.
 */
@Entity
@Table(name = "student_project_views",
        uniqueConstraints = @UniqueConstraint(name = "uq_spv_student_context",
                columnNames = {"student_id", "context_id"}))
public class StudentProjectView {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "context_id", nullable = false)
    private Long contextId;

    @Column(name = "seen_at", nullable = false)
    private LocalDateTime seenAt;

    protected StudentProjectView() {
    }

    public StudentProjectView(Long studentId, Long contextId, LocalDateTime seenAt) {
        this.studentId = studentId;
        this.contextId = contextId;
        this.seenAt = seenAt;
    }

    public Long getId() {
        return id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public Long getContextId() {
        return contextId;
    }

    public LocalDateTime getSeenAt() {
        return seenAt;
    }

    public void setSeenAt(LocalDateTime seenAt) {
        this.seenAt = seenAt;
    }
}
