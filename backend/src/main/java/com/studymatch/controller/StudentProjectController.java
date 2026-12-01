package com.studymatch.controller;

import com.studymatch.dto.StudentProjectsResponse;
import com.studymatch.service.StudentProjectService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Separador "Projetos" do aluno (Issue #137).
 * Ver: o próprio aluno, o admin ou um docente de uma UC do aluno (GET /api/students/{id}/**).
 * Marcar como visto: só o próprio aluno (SecurityConfig).
 */
@RestController
@RequestMapping("/api/students/{studentId}/projects")
public class StudentProjectController {

    private final StudentProjectService service;

    public StudentProjectController(StudentProjectService service) {
        this.service = service;
    }

    /** GET /api/students/{studentId}/projects — projetos por UC inscrita, com o grupo e a notificação. */
    @GetMapping
    public StudentProjectsResponse projects(@PathVariable Long studentId) {
        return service.projectsOf(studentId);
    }

    /** GET /api/students/{studentId}/projects/unread — só os contadores, para a verificação a cada 20 s. */
    @GetMapping("/unread")
    public StudentProjectsResponse.Unread unread(@PathVariable Long studentId) {
        return service.unreadOf(studentId);
    }

    /** POST /api/students/{studentId}/projects/{contextId}/seen — o aluno abriu o projeto (204). */
    @PostMapping("/{contextId}/seen")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void seen(@PathVariable Long studentId, @PathVariable Long contextId) {
        service.markSeen(studentId, contextId);
    }
}
