package com.studymatch.repository;

import com.studymatch.model.GroupChatSettings;
import org.springframework.data.jpa.repository.JpaRepository;

/** Se os alunos de cada grupo podem escrever no chat com o docente (Issue #138). */
public interface GroupChatSettingsRepository extends JpaRepository<GroupChatSettings, Long> {
}
