package com.studymatch.controller;

import com.studymatch.security.AuthenticatedUser;
import com.studymatch.service.GroupGradeService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Notas do trabalho de grupo, por aluno (Issue #26). Está em /api/teacher/** (só DOCENTE).
 */
@RestController
@RequestMapping("/api/teacher/course-units/{courseUnitId}/group-contexts/{contextId}")
public class TeacherGradeController {

    private final GroupGradeService service;

    public TeacherGradeController(GroupGradeService service) {
        this.service = service;
    }

    /** Pedido com as notas dos alunos de um grupo. */
    public record GradesRequest(List<GroupGradeService.GradeInput> grades) {
    }

    /** GET grades — os grupos do trabalho, com a nota de cada aluno e se já avaliou os colegas. */
    @GetMapping("/grades")
    public List<GroupGradeService.GroupGrades> grades(@AuthenticationPrincipal AuthenticatedUser user,
                                                      @PathVariable Long courseUnitId,
                                                      @PathVariable Long contextId) {
        return service.grades(user.id(), courseUnitId, contextId);
    }

    /** PUT groups/{groupId}/grades {grades: [{studentId, grade}]} — lança ou muda as notas (0 a 20). */
    @PutMapping("/groups/{groupId}/grades")
    public GroupGradeService.GroupGrades setGrades(@AuthenticationPrincipal AuthenticatedUser user,
                                                   @PathVariable Long courseUnitId, @PathVariable Long contextId,
                                                   @PathVariable Long groupId, @RequestBody GradesRequest request) {
        return service.setGrades(user.id(), courseUnitId, contextId, groupId, request == null ? null : request.grades());
    }
}
