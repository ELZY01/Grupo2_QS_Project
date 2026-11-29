package com.studymatch.service;

import com.studymatch.model.ChatChannel;
import com.studymatch.model.ChatMessage;
import com.studymatch.model.ChatMessageStatus;
import com.studymatch.model.GroupContext;
import com.studymatch.model.Role;
import com.studymatch.security.AuthenticatedUser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regras pequenas dos chats (Issue #138): quem vê cada mensagem, quem usa cada chat
 * e como se limpam o nome e o tipo dos ficheiros.
 */
class ChatRulesTest {

    private static final AuthenticatedUser ANA = new AuthenticatedUser(10L, "a1", Role.ALUNO, 1L, "Ana");
    private static final AuthenticatedUser RUI = new AuthenticatedUser(11L, "a2", Role.ALUNO, 2L, "Rui");
    private static final AuthenticatedUser TEACHER = new AuthenticatedUser(20L, "docente", Role.DOCENTE, null, "Docente");

    @Test
    void aPendingRequestIsSeenByItsAuthorAndTheTeacherAndARejectedOneOnlyByTheAuthor() {
        GroupContext context = new GroupContext("Projeto", 31L);
        ChatService.Access asStudent = new ChatService.Access(null, context, false, true);
        ChatService.Access asTeacher = new ChatService.Access(null, context, true, false);
        ChatMessage pending = new ChatMessage(1L, ChatChannel.TEACHER, ANA.id(), ChatMessageStatus.PENDING, "Pedido");
        ChatMessage rejected = new ChatMessage(1L, ChatChannel.TEACHER, ANA.id(), ChatMessageStatus.REJECTED, "Não");
        ChatMessage visible = new ChatMessage(1L, ChatChannel.TEACHER, ANA.id(), ChatMessageStatus.VISIBLE, "Olá");

        assertTrue(ChatService.canSee(pending, ANA, asStudent));
        assertFalse(ChatService.canSee(pending, RUI, asStudent));
        assertTrue(ChatService.canSee(pending, TEACHER, asTeacher));
        assertTrue(ChatService.canSee(rejected, ANA, asStudent));
        assertFalse(ChatService.canSee(rejected, TEACHER, asTeacher));
        assertTrue(ChatService.canSee(visible, RUI, asStudent));
    }

    @Test
    void theStudentsChatIsOnlyForMembersAndTheTeacherChatNeedsAUnit() {
        GroupContext withUnit = new GroupContext("Projeto", 31L);
        GroupContext withoutUnit = new GroupContext("Ficha do admin");

        assertTrue(new ChatService.Access(null, withUnit, false, true).canUse(ChatChannel.STUDENTS));
        assertFalse(new ChatService.Access(null, withUnit, true, false).canUse(ChatChannel.STUDENTS));
        assertTrue(new ChatService.Access(null, withUnit, true, false).canUse(ChatChannel.TEACHER));
        assertFalse(new ChatService.Access(null, withoutUnit, false, true).canUse(ChatChannel.TEACHER));
    }

    @Test
    void fileNamesLoseTheirFoldersAndUnknownTypesBecomeDownloads() {
        assertEquals("notas.pdf", ChatService.cleanName("../../notas.pdf"));
        assertEquals("foto.png", ChatService.cleanName("C:\\Users\\ana\\foto.png"));
        assertEquals("ficheiro", ChatService.cleanName(null));
        assertEquals("ficheiro", ChatService.cleanName("pasta/"));
        assertEquals(255, ChatService.cleanName("a".repeat(300) + ".txt").length());
        assertEquals("application/octet-stream", ChatService.cleanType(null));
        assertEquals("application/octet-stream", ChatService.cleanType("x".repeat(256)));
        assertEquals("image/gif", ChatService.cleanType(" IMAGE/GIF "));
    }

    @Test
    void onlyPngJpegGifAndWebpAreShownInTheChat() {
        assertTrue(ChatService.isImage("image/gif"));
        assertTrue(ChatService.isImage("image/webp"));
        assertFalse(ChatService.isImage("image/svg+xml"));
        assertFalse(ChatService.isImage("text/html"));
        assertFalse(ChatService.isImage(null));
    }

    @Test
    void channelsComeFromTheUrl() {
        assertEquals(ChatChannel.TEACHER, ChatChannel.fromPath("teacher"));
        assertEquals(ChatChannel.STUDENTS, ChatChannel.fromPath("STUDENTS"));
        assertThrows(IllegalArgumentException.class, () -> ChatChannel.fromPath("outro"));
        assertThrows(IllegalArgumentException.class, () -> ChatChannel.fromPath(null));
    }
}
