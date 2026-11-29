package com.studymatch.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Conteúdo de um ficheiro enviado no chat (V12, Issue #138). Está numa tabela à parte
 * para a lista de mensagens não carregar os bytes; o nome, o tipo e o tamanho estão na mensagem.
 */
@Entity
@Table(name = "chat_attachments")
public class ChatAttachment {

    /** 10 MB, o mesmo limite do upload (spring.servlet.multipart). */
    public static final int MAX_BYTES = 10 * 1024 * 1024;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "data", nullable = false, length = MAX_BYTES)
    private byte[] data;

    protected ChatAttachment() {
    }

    public ChatAttachment(byte[] data) {
        this.data = data;
    }

    public Long getId() {
        return id;
    }

    public byte[] getData() {
        return data;
    }
}
