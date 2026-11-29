package com.studymatch.repository;

import com.studymatch.model.StudentProjectView;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/** Projetos já abertos por cada aluno (V11, Issue #137). */
public interface StudentProjectViewRepository extends JpaRepository<StudentProjectView, Long> {

    List<StudentProjectView> findByStudentId(Long studentId);

    Optional<StudentProjectView> findByStudentIdAndContextId(Long studentId, Long contextId);
}
