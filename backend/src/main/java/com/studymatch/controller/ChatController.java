package com.studymatch.controller;

import com.studymatch.dto.ChatDtos;
import com.studymatch.model.ChatChannel;
import com.studymatch.security.AuthenticatedUser;
import com.studymatch.service.ChatService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Chats de um grupo (Issue #138): /api/chat/groups/{groupId}.
 * Basta ter sessão (SecurityConfig); o ChatService confirma que é aluno do grupo ou docente da UC.
 * {channel} é "teacher" (o grupo e o docente) ou "students" (só os alunos).
 */
@RestController
@RequestMapping("/api/chat/groups/{groupId}")
public class ChatController {

    private final ChatService chat;

    public ChatController(ChatService chat) {
        this.chat = chat;
    }

    /** GET — resumo: projeto, membros, se os alunos podem escrever, mensagens novas e pedidos. */
    @GetMapping
    public ChatDtos.Overview overview(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long groupId) {
        return chat.overview(user, groupId);
    }

    /** GET {channel}/messages — as últimas mensagens; também marca o chat como lido. */
    @GetMapping("/{channel}/messages")
    public List<ChatDtos.Message> messages(@AuthenticationPrincipal AuthenticatedUser user,
                                           @PathVariable Long groupId, @PathVariable String channel) {
        return chat.messages(user, groupId, ChatChannel.fromPath(channel));
    }

    /** POST {channel}/messages (multipart: text, file e/ou gifUrl do GIPHY) — envia uma mensagem ou um pedido (201). */
    @PostMapping(value = "/{channel}/messages", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ChatDtos.Message> send(@AuthenticationPrincipal AuthenticatedUser user,
                                                 @PathVariable Long groupId, @PathVariable String channel,
                                                 @RequestParam(value = "text", required = false) String text,
                                                 @RequestParam(value = "file", required = false) MultipartFile file,
                                                 @RequestParam(value = "gifUrl", required = false) String gifUrl)
            throws IOException {
        boolean hasFile = file != null && !file.isEmpty();
        return ResponseEntity.status(HttpStatus.CREATED).body(chat.send(user, groupId, ChatChannel.fromPath(channel),
                text, hasFile ? file.getOriginalFilename() : null, hasFile ? file.getContentType() : null,
                hasFile ? file.getBytes() : null, gifUrl));
    }

    /** PUT settings {studentsCanWrite} — o docente abre ou fecha o chat aos alunos. */
    @PutMapping("/settings")
    public ChatDtos.Overview settings(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long groupId,
                                      @RequestBody ChatDtos.Settings request) {
        return chat.updateSettings(user, groupId, request);
    }

    /** POST requests/{messageId}/accept — o docente aceita um pedido. */
    @PostMapping("/requests/{messageId}/accept")
    public ChatDtos.Message accept(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long groupId,
                                   @PathVariable Long messageId) {
        return chat.review(user, groupId, messageId, true);
    }

    /** POST requests/{messageId}/reject — o docente recusa um pedido. */
    @PostMapping("/requests/{messageId}/reject")
    public ChatDtos.Message reject(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long groupId,
                                   @PathVariable Long messageId) {
        return chat.review(user, groupId, messageId, false);
    }

    /**
     * GET messages/{messageId}/attachment — o ficheiro de uma mensagem.
     * Só as imagens vão com o seu tipo (para aparecerem no chat); o resto vai como download,
     * e nunca se deixa o browser adivinhar o tipo (nosniff).
     */
    @GetMapping("/messages/{messageId}/attachment")
    public ResponseEntity<byte[]> attachment(@AuthenticationPrincipal AuthenticatedUser user,
                                             @PathVariable Long groupId, @PathVariable Long messageId) {
        ChatDtos.File file = chat.attachment(user, groupId, messageId);
        boolean image = ChatService.isImage(file.type());
        ContentDisposition disposition = (image ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(file.name(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(image ? MediaType.parseMediaType(file.type()) : MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(file.data());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, Object>> badChannel(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("status", 400, "message", e.getMessage()));
    }
}
