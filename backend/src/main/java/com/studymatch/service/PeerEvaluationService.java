package com.studymatch.service;

import com.studymatch.dto.PeerEvaluationDtos;
import com.studymatch.model.Competency;
import com.studymatch.model.GroupContext;
import com.studymatch.model.GroupMember;
import com.studymatch.model.PeerEvaluation;
import com.studymatch.model.Role;
import com.studymatch.model.Student;
import com.studymatch.model.StudentGroup;
import com.studymatch.repository.CompetencyRepository;
import com.studymatch.repository.GroupMemberRepository;
import com.studymatch.repository.PeerEvaluationRepository;
import com.studymatch.repository.StudentGroupRepository;
import com.studymatch.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Avaliação entre pares no fim do trabalho (Issue #26, US15).
 *
 * <p>Quando o projeto termina (o docente terminou-o ou a data de entrega passou), cada aluno dá a cada
 * colega do grupo uma nota de 1 a 5 em cada área. É anónima e pode ser mudada enquanto estiver aberta.
 * As médias recebidas entram no perfil com {@link com.studymatch.profile.PeerAdjustment}.
 */
@Service
public class PeerEvaluationService {

    private final StudentGroupRepository groups;
    private final GroupMemberRepository members;
    private final CompetencyRepository competencies;
    private final PeerEvaluationRepository evaluations;
    private final Clock clock;

    @Autowired
    public PeerEvaluationService(StudentGroupRepository groups, GroupMemberRepository members,
                                 CompetencyRepository competencies, PeerEvaluationRepository evaluations) {
        this(groups, members, competencies, evaluations, Clock.systemDefaultZone());
    }

    PeerEvaluationService(StudentGroupRepository groups, GroupMemberRepository members,
                          CompetencyRepository competencies, PeerEvaluationRepository evaluations, Clock clock) {
        this.groups = groups;
        this.members = members;
        this.competencies = competencies;
        this.evaluations = evaluations;
        this.clock = clock;
    }

    /** O formulário de um grupo: colegas, áreas, notas já dadas e se está aberto. */
    @Transactional(readOnly = true)
    public PeerEvaluationDtos.Form form(AuthenticatedUser user, Long groupId) {
        Membership membership = membership(user, groupId);
        return toForm(membership, user.studentId());
    }

    /**
     * Guarda as notas do aluno para todos os colegas (substitui as anteriores).
     *
     * @throws ResponseStatusException 409 se a avaliação ainda não abriu;
     *                                 400 se falta um colega ou uma área, ou uma nota não está entre 1 e 5
     */
    @Transactional
    public PeerEvaluationDtos.Form submit(AuthenticatedUser user, Long groupId, PeerEvaluationDtos.Submit request) {
        Membership membership = membership(user, groupId);
        if (!membership.context().evaluationOpen(LocalDate.now(clock))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A avaliação abre quando o docente terminar o projeto ou depois da data de entrega.");
        }
        if (request == null || request.evaluations() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica as notas dos colegas.");
        }
        Long me = user.studentId();
        List<String> codes = areas().stream().map(PeerEvaluationDtos.Area::code).toList();
        Set<Long> colleagues = new HashSet<>();
        for (Student student : membership.students()) {
            if (!student.getId().equals(me)) {
                colleagues.add(student.getId());
            }
        }

        Map<Long, Map<String, Integer>> byColleague = new HashMap<>();
        for (PeerEvaluationDtos.Scores scores : request.evaluations()) {
            if (scores == null || scores.studentId() == null || !colleagues.contains(scores.studentId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Só podes avaliar os colegas do teu grupo.");
            }
            if (byColleague.put(scores.studentId(), scores.scores()) != null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cada colega só pode aparecer uma vez.");
            }
        }
        for (Long colleague : colleagues) {
            Map<String, Integer> scores = byColleague.get(colleague);
            if (scores == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Avalia todos os colegas do grupo.");
            }
            for (String code : codes) {
                Integer score = scores.get(code);
                if (score == null || score < PeerEvaluation.MIN_SCORE || score > PeerEvaluation.MAX_SCORE) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Dá uma nota de 1 a 5 em todas as áreas a cada colega.");
                }
            }
        }

        Map<String, PeerEvaluation> existing = new HashMap<>();
        for (PeerEvaluation evaluation : evaluations.findByGroupIdAndEvaluatorId(groupId, me)) {
            existing.put(key(evaluation.getEvaluatedId(), evaluation.getCompetencyCode()), evaluation);
        }
        List<PeerEvaluation> toSave = new ArrayList<>();
        for (Long colleague : colleagues) {
            for (String code : codes) {
                int score = byColleague.get(colleague).get(code);
                PeerEvaluation evaluation = existing.get(key(colleague, code));
                if (evaluation == null) {
                    evaluation = new PeerEvaluation(groupId, me, colleague, code, score);
                } else {
                    evaluation.setScore(score);
                }
                toSave.add(evaluation);
            }
        }
        evaluations.saveAll(toSave);
        return toForm(membership, me);
    }

    /** {@code true} se o aluno já avaliou todos os colegas em todas as áreas. */
    @Transactional(readOnly = true)
    public boolean done(Long groupId, Long studentId, int colleagues) {
        int areas = areas().size();
        return colleagues == 0 || evaluations.findByGroupIdAndEvaluatorId(groupId, studentId).size()
                >= (long) colleagues * areas;
    }

    // ---------------------------------------------------------------------

    private record Membership(StudentGroup group, GroupContext context, List<Student> students) {
    }

    private Membership membership(AuthenticatedUser user, Long groupId) {
        StudentGroup group = groups.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Grupo não encontrado."));
        List<Student> students = members.findByGroup_IdOrderByStudent_StudentNumberAsc(groupId).stream()
                .map(GroupMember::getStudent)
                .toList();
        boolean member = user.is(Role.ALUNO) && user.studentId() != null
                && students.stream().anyMatch(s -> s.getId().equals(user.studentId()));
        if (!member) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Só os alunos do grupo fazem esta avaliação.");
        }
        // Só se avalia o grupo da geração mais recente: os grupos antigos já não são os do projeto.
        Integer latest = groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(group.getContext().getId())
                .get(0).getGenerationNumber();
        if (!group.getGenerationNumber().equals(latest)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O docente refez os grupos deste projeto: avalia os colegas do teu grupo atual.");
        }
        return new Membership(group, group.getContext(), students);
    }

    private PeerEvaluationDtos.Form toForm(Membership membership, Long me) {
        Long groupId = membership.group().getId();
        List<PeerEvaluationDtos.Area> areas = areas();
        Map<Long, Map<String, Integer>> given = new HashMap<>();
        for (PeerEvaluation evaluation : evaluations.findByGroupIdAndEvaluatorId(groupId, me)) {
            given.computeIfAbsent(evaluation.getEvaluatedId(), id -> new LinkedHashMap<>())
                    .put(evaluation.getCompetencyCode(), evaluation.getScore());
        }
        List<PeerEvaluationDtos.Colleague> colleagues = membership.students().stream()
                .filter(student -> !student.getId().equals(me))
                .map(student -> new PeerEvaluationDtos.Colleague(student.getId(), student.getName(),
                        given.getOrDefault(student.getId(), Map.of())))
                .toList();
        boolean done = colleagues.stream()
                .allMatch(c -> areas.stream().allMatch(a -> c.scores().containsKey(a.code())));
        return new PeerEvaluationDtos.Form(groupId, membership.context().getName(),
                membership.context().evaluationOpen(LocalDate.now(clock)), done, areas, colleagues,
                evaluations.countEvaluators(groupId, me));
    }

    private List<PeerEvaluationDtos.Area> areas() {
        return competencies.findAllByOrderByIdAsc().stream()
                .map((Competency c) -> new PeerEvaluationDtos.Area(c.getCode(), c.getName()))
                .toList();
    }

    private static String key(Long studentId, String code) {
        return studentId + ":" + code;
    }
}
