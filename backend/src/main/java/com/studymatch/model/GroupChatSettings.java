package com.studymatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Se os alunos de um grupo podem escrever no chat com o docente (V12, Issue #138). */
@Entity
@Table(name = "group_chat_settings")
public class GroupChatSettings {

    @Id
    @Column(name = "group_id")
    private Long groupId;

    @Column(name = "students_can_write", nullable = false)
    private boolean studentsCanWrite;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    protected GroupChatSettings() {
    }

    public GroupChatSettings(Long groupId, boolean studentsCanWrite) {
        this.groupId = groupId;
        this.studentsCanWrite = studentsCanWrite;
        this.updatedAt = LocalDateTime.now();
    }

    public Long getGroupId() {
        return groupId;
    }

    public boolean isStudentsCanWrite() {
        return studentsCanWrite;
    }

    public void setStudentsCanWrite(boolean studentsCanWrite) {
        this.studentsCanWrite = studentsCanWrite;
        this.updatedAt = LocalDateTime.now();
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
