package com.studymatch.model;

/** Estado de uma mensagem (Issue #138). */
public enum ChatMessageStatus {

    /** Todos os participantes do chat a veem. */
    VISIBLE,

    /** Pedido de um aluno quando o docente fechou o chat: só o autor e o docente a veem. */
    PENDING,

    /** Pedido recusado pelo docente: só o autor a vê. */
    REJECTED
}
