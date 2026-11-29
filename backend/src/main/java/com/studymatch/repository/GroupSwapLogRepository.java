package com.studymatch.repository;

import com.studymatch.model.GroupSwapLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repositório para gerir os registos de trocas de alunos entre grupos (Issue #112, RN25).
 */
@Repository
public interface GroupSwapLogRepository extends JpaRepository<GroupSwapLog, Long> {

    List<GroupSwapLog> findByContext_IdAndGenerationNumberOrderBySwappedAtDescIdDesc(
            Long contextId,
            Integer generationNumber
    );
}