package com.studymatch.repository;

import com.studymatch.model.ChatChannel;
import com.studymatch.model.ChatRead;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Até onde cada utilizador leu cada chat (Issue #138). */
public interface ChatReadRepository extends JpaRepository<ChatRead, Long> {

    Optional<ChatRead> findByUserIdAndGroupIdAndChannel(Long userId, Long groupId, ChatChannel channel);
}
