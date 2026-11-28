package com.studymatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

/** Nota de um aluno no trabalho de grupo, de 0 a 20, lançada pelo docente (V14, Issue #26). */
@Entity
@Table(name = "project_grades",
        uniqueConstraints = @UniqueConstraint(name = "uq_pg_group_student", columnNames = {"group_id", "student_id"}))
public class ProjectGrade {

    public static final double MIN = 0;
    public static final double MAX = 20;

    /** A partir de 9,5 (arredonda para 10) o aluno fica aprovado. */
    public static final double PASS = 9.5;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "grade", nullable = false)
    private Double grade;

    @Column(name = "graded_at", nullable = false)
    private LocalDateTime gradedAt;

    protected ProjectGrade() {
    }

    public ProjectGrade(Long groupId, Long studentId, double grade) {
        this.groupId = groupId;
        this.studentId = studentId;
        setGrade(grade);
    }

    /** {@code true} se a nota aprova (9,5 ou mais). */
    public static boolean passed(double grade) {
        return grade >= PASS;
    }

    public Long getId() {
        return id;
    }

    public Long getGroupId() {
        return groupId;
    }

    public Long getStudentId() {
        return studentId;
    }

    public Double getGrade() {
        return grade;
    }

    /** Muda a nota e a data em que foi lançada. */
    public void setGrade(double grade) {
        this.grade = grade;
        this.gradedAt = LocalDateTime.now();
    }

    public LocalDateTime getGradedAt() {
        return gradedAt;
    }
}
