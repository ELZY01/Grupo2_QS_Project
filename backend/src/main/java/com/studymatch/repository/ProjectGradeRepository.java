package com.studymatch.repository;

import com.studymatch.model.ProjectGrade;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Notas dos alunos nos trabalhos de grupo (V14, Issue #26). */
public interface ProjectGradeRepository extends JpaRepository<ProjectGrade, Long> {

    List<ProjectGrade> findByGroupId(Long groupId);

    Optional<ProjectGrade> findByGroupIdAndStudentId(Long groupId, Long studentId);
}
