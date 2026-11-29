package com.studymatch.controller;

import com.studymatch.dto.PeerEvaluationDtos;
import com.studymatch.security.AuthenticatedUser;
import com.studymatch.service.PeerEvaluationService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Avaliação entre pares (Issue #26): /api/evaluations/groups/{groupId}.
 * Basta ter sessão; o serviço confirma que é aluno do grupo.
 */
@RestController
@RequestMapping("/api/evaluations/groups/{groupId}")
public class PeerEvaluationController {

    private final PeerEvaluationService service;

    public PeerEvaluationController(PeerEvaluationService service) {
        this.service = service;
    }

    /** GET — o formulário: colegas, áreas, notas já dadas e se está aberto. */
    @GetMapping
    public PeerEvaluationDtos.Form form(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long groupId) {
        return service.form(user, groupId);
    }

    /** PUT {evaluations: [{studentId, scores: {ORG: 4, …}}]} — guarda (ou muda) as notas. */
    @PutMapping
    public PeerEvaluationDtos.Form submit(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long groupId,
                                          @RequestBody PeerEvaluationDtos.Submit request) {
        return service.submit(user, groupId, request);
    }
}
