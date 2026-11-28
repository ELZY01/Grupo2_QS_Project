package com.studymatch.repository;

import com.studymatch.model.ChatAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

/** Conteúdo dos ficheiros enviados nos chats (Issue #138). */
public interface ChatAttachmentRepository extends JpaRepository<ChatAttachment, Long> {
}
