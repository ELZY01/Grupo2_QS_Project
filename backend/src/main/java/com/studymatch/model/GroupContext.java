
package com.studymatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Representa um contexto de formacao de grupos.
 *
 * Um contexto guarda os estudantes selecionados
 * e permite gerar diferentes versoes de grupos.
 */
@Entity
@Table(name = "group_contexts")
public class GroupContext {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "generated_at")
    private LocalDateTime generatedAt;

    /**
     * UC a que o contexto pertence (Issue #106, R4). Fica vazio nos contextos
     * criados pelo admin em /api/group-contexts.
     */
    @Column(name = "course_unit_id")
    private Long courseUnitId;

    /**
     * Enunciado do trabalho, escrito pelo docente ou importado de um PDF/Word/TXT (V10).
     */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /** Data de entrega do trabalho (V10). */
    @Column(name = "due_date")
    private LocalDate dueDate;

    /**
     * Máximo de alunos por grupo escolhido pelo docente (V10).
     * Vazio = equilibrado, com grupos de 4 ou 5 (GroupFormation).
     */
    @Column(name = "group_size")
    private Integer groupSize;

    /**
     * Última alteração do trabalho ou dos grupos (V10). O aluno vê o projeto como novo
     * em "Projetos" se o abriu antes disto (Issue #137).
     */
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /** Quando o docente terminou o projeto: abre a avaliação entre pares (V13, Issue #26). */
    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    public GroupContext() {
    }

    public GroupContext(String name) {
        this.name = name;
    }

    public GroupContext(String name, Long courseUnitId) {
        this.name = name;
        this.courseUnitId = courseUnitId;
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (updatedAt == null) {
            updatedAt = createdAt;
        }
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }

    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }

    public Long getCourseUnitId() {
        return courseUnitId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public Integer getGroupSize() {
        return groupSize;
    }

    public void setGroupSize(Integer groupSize) {
        this.groupSize = groupSize;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /** Marca que o trabalho ou os grupos mudaram agora. */
    public void touch() {
        this.updatedAt = LocalDateTime.now();
    }

    /** A mudança mais recente: criação, edição do trabalho ou dos grupos, ou geração. */
    public LocalDateTime lastChangeAt() {
        LocalDateTime last = createdAt;
        for (LocalDateTime moment : new LocalDateTime[]{updatedAt, generatedAt}) {
            if (moment != null && (last == null || moment.isAfter(last))) {
                last = moment;
            }
        }
        return last;
    }

    public LocalDateTime getFinishedAt() {
        return finishedAt;
    }

    public void setFinishedAt(LocalDateTime finishedAt) {
        this.finishedAt = finishedAt;
    }

    /**
     * A avaliação entre pares está aberta se o docente terminou o projeto
     * ou se a data de entrega já passou (Issue #26).
     */
    public boolean evaluationOpen(LocalDate today) {
        return finishedAt != null || (dueDate != null && dueDate.isBefore(today));
    }
}
