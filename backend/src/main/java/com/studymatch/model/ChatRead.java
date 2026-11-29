package com.studymatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Última mensagem que um utilizador leu num chat (V12, Issue #138): serve para as notificações. */
@Entity
@Table(name = "chat_reads",
        uniqueConstraints = @UniqueConstraint(name = "uq_cr_user_group_channel",
                columnNames = {"user_id", "group_id", "channel"}))
public class ChatRead {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private ChatChannel channel;

    @Column(name = "last_read_id", nullable = false)
    private Long lastReadId;

    protected ChatRead() {
    }

    public ChatRead(Long userId, Long groupId, ChatChannel channel, Long lastReadId) {
        this.userId = userId;
        this.groupId = groupId;
        this.channel = channel;
        this.lastReadId = lastReadId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getGroupId() {
        return groupId;
    }

    public ChatChannel getChannel() {
        return channel;
    }

    public Long getLastReadId() {
        return lastReadId;
    }

    public void setLastReadId(Long lastReadId) {
        this.lastReadId = lastReadId;
    }
}
