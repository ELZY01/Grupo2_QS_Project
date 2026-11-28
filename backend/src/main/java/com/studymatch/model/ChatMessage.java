package com.studymatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * Uma mensagem num chat de grupo (V12, Issue #138).
 * O grupo e o autor ficam como IDs: as chaves estrangeiras (com ON DELETE CASCADE) estão no V12.
 */
@Entity
@Table(name = "chat_messages")
public class ChatMessage {

    /** Texto máximo de uma mensagem. */
    public static final int MAX_TEXT = 4000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "group_id", nullable = false)
    private Long groupId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private ChatChannel channel;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private ChatMessageStatus status;

    @Column(name = "body", columnDefinition = "TEXT")
    private String body;

    @Column(name = "attachment_id")
    private Long attachmentId;

    @Column(name = "attachment_name", length = 255)
    private String attachmentName;

    @Column(name = "attachment_type", length = 255)
    private String attachmentType;

    @Column(name = "attachment_size")
    private Long attachmentSize;

    /** GIF do GIPHY (só o endereço da imagem, V14). */
    @Column(name = "gif_url", length = 500)
    private String gifUrl;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected ChatMessage() {
    }

    public ChatMessage(Long groupId, ChatChannel channel, Long authorId, ChatMessageStatus status, String body) {
        this.groupId = groupId;
        this.channel = channel;
        this.authorId = authorId;
        this.status = status;
        this.body = body;
    }

    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    /** Junta um ficheiro (o conteúdo fica em {@link ChatAttachment}). */
    public void attach(Long attachmentId, String name, String type, long size) {
        this.attachmentId = attachmentId;
        this.attachmentName = name;
        this.attachmentType = type;
        this.attachmentSize = size;
    }

    public Long getId() {
        return id;
    }

    public Long getGroupId() {
        return groupId;
    }

    public ChatChannel getChannel() {
        return channel;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public ChatMessageStatus getStatus() {
        return status;
    }

    public void setStatus(ChatMessageStatus status) {
        this.status = status;
    }

    public String getBody() {
        return body;
    }

    public Long getAttachmentId() {
        return attachmentId;
    }

    public String getAttachmentName() {
        return attachmentName;
    }

    public String getAttachmentType() {
        return attachmentType;
    }

    public Long getAttachmentSize() {
        return attachmentSize;
    }

    public String getGifUrl() {
        return gifUrl;
    }

    public void setGifUrl(String gifUrl) {
        this.gifUrl = gifUrl;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
