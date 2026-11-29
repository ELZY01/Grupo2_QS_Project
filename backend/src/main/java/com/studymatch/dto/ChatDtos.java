package com.studymatch.dto;

import com.studymatch.model.ChatChannel;
import com.studymatch.model.ChatMessageStatus;

import java.time.LocalDateTime;
import java.util.List;

/** Pedidos e respostas dos chats de grupo (Issue #138). */
public final class ChatDtos {

    private ChatDtos() {
    }

    /**
     * Resumo do chat de um grupo, visto por quem o abre.
     *
     * @param teacherChannel  {@code true} se o grupo tem chat com o docente (o projeto é de uma UC)
     * @param studentsChannel {@code true} se quem vê pode usar o chat só dos alunos (é aluno do grupo)
     * @param teacher         {@code true} se quem vê é o docente da UC
     * @param pendingRequests pedidos à espera do docente (para o docente: todos; para o aluno: os seus)
     */
    public record Overview(Long groupId, int groupNumber, Long contextId, String projectName, String courseUnitName,
                           boolean studentsCanWrite, boolean teacherChannel, boolean studentsChannel, boolean teacher,
                           List<String> members, long unreadTeacher, long unreadStudents, long pendingRequests) {
    }

    /** Um ficheiro de uma mensagem; {@code image} diz se se pode mostrar no chat (imagem ou GIF). */
    public record Attachment(String name, String type, long size, boolean image) {
    }

    /**
     * Uma mensagem.
     *
     * @param fromTeacher {@code true} se foi o docente que a escreveu
     * @param mine        {@code true} se foi quem está a ver que a escreveu
     * @param status      VISIBLE, ou PENDING/REJECTED para os pedidos
     * @param gifUrl      GIF do GIPHY, ou {@code null}
     */
    public record Message(Long id, ChatChannel channel, Long authorId, String authorName, boolean fromTeacher,
                          boolean mine, ChatMessageStatus status, String body, LocalDateTime createdAt,
                          Attachment attachment, String gifUrl) {
    }

    /** Um grupo na lista de chats do docente. */
    public record TeacherChat(Long groupId, int groupNumber, Long contextId, String projectName, List<String> members,
                              boolean studentsCanWrite, long unread, long pendingRequests) {
    }

    /** O docente abre ou fecha o chat aos alunos. */
    public record Settings(Boolean studentsCanWrite) {
    }

    /** Ficheiro para descarregar. */
    public record File(String name, String type, byte[] data) {
    }
}
