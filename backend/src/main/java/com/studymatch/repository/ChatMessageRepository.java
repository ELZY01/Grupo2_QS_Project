package com.studymatch.repository;

import com.studymatch.model.ChatChannel;
import com.studymatch.model.ChatMessage;
import com.studymatch.model.ChatMessageStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Mensagens dos chats de grupo (Issue #138). */
public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    /** As últimas 200 mensagens de um chat, da mais recente para a mais antiga. */
    List<ChatMessage> findTop200ByGroupIdAndChannelOrderByIdDesc(Long groupId, ChatChannel channel);

    /** Mensagens visíveis de outros, depois da última lida: o nº da notificação. */
    long countByGroupIdAndChannelAndStatusAndIdGreaterThanAndAuthorIdNot(
            Long groupId, ChatChannel channel, ChatMessageStatus status, Long afterId, Long authorId);

    /** Se um aluno já tem um pedido à espera do docente (só pode ter um de cada vez). */
    boolean existsByGroupIdAndChannelAndAuthorIdAndStatus(Long groupId, ChatChannel channel, Long authorId,
                                                         ChatMessageStatus status);

    /** Pedidos à espera do docente. */
    long countByGroupIdAndChannelAndStatus(Long groupId, ChatChannel channel, ChatMessageStatus status);
}
