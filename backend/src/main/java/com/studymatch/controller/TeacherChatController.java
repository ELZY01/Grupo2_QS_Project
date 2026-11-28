package com.studymatch.controller;

import com.studymatch.dto.ChatDtos;
import com.studymatch.security.AuthenticatedUser;
import com.studymatch.service.ChatService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Separador "Mensagens" do docente (Issue #138). Está em /api/teacher/** (só DOCENTE). */
@RestController
public class TeacherChatController {

    private final ChatService chat;

    public TeacherChatController(ChatService chat) {
        this.chat = chat;
    }

    /** GET /api/teacher/course-units/{id}/chats — os grupos da UC com mensagens novas e pedidos. */
    @GetMapping("/api/teacher/course-units/{courseUnitId}/chats")
    public List<ChatDtos.TeacherChat> chats(@AuthenticationPrincipal AuthenticatedUser user,
                                            @PathVariable Long courseUnitId) {
        return chat.teacherChats(user, courseUnitId);
    }
}
