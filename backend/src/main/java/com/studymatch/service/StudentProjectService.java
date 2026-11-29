package com.studymatch.service;

import com.studymatch.dto.StudentProjectsResponse;
import com.studymatch.dto.StudentProjectsResponse.Group;
import com.studymatch.dto.StudentProjectsResponse.Member;
import com.studymatch.dto.StudentProjectsResponse.Project;
import com.studymatch.dto.StudentProjectsResponse.UnitProjects;
import com.studymatch.grouping.GroupCandidate;
import com.studymatch.grouping.GroupStatistics;
import com.studymatch.grouping.ProjectInsights;
import com.studymatch.model.AppUser;
import com.studymatch.model.ChatChannel;
import com.studymatch.model.Competency;
import com.studymatch.model.CourseUnit;
import com.studymatch.model.CourseUnitStudent;
import com.studymatch.model.GroupContext;
import com.studymatch.model.GroupContextStudent;
import com.studymatch.model.GroupMember;
import com.studymatch.model.Student;
import com.studymatch.model.StudentGroup;
import com.studymatch.model.StudentProjectView;
import com.studymatch.repository.AppUserRepository;
import com.studymatch.repository.CompetencyRepository;
import com.studymatch.repository.CourseUnitStudentRepository;
import com.studymatch.repository.GroupContextStudentRepository;
import com.studymatch.repository.GroupMemberRepository;
import com.studymatch.repository.ProjectGradeRepository;
import com.studymatch.model.ProjectGrade;
import com.studymatch.repository.StudentGroupRepository;
import com.studymatch.repository.StudentProjectViewRepository;
import com.studymatch.repository.StudentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Separador "Projetos" do aluno (Issue #137): projetos por UC inscrita, o grupo em cada um,
 * porque ficou nele, sugestões e a notificação dos projetos com novidades.
 */
@Service
public class StudentProjectService {

    /** Primeiro os que têm data de entrega (a mais próxima primeiro), depois os mais recentes. */
    static final Comparator<GroupContext> BY_DUE_DATE = Comparator
            .comparing(GroupContext::getDueDate, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
            .thenComparing(GroupContext::getCreatedAt, Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()))
            .thenComparing(GroupContext::getId, Comparator.nullsLast(Comparator.<Long>reverseOrder()));

    /** UCs por ano curricular, semestre e nome. */
    static final Comparator<CourseUnit> BY_PLAN = Comparator
            .comparing(CourseUnit::getAcademicYear, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
            .thenComparing(CourseUnit::getSemester, Comparator.nullsLast(Comparator.<Integer>naturalOrder()))
            .thenComparing(CourseUnit::getName, Comparator.nullsLast(Comparator.<String>naturalOrder()));

    private final StudentRepository students;
    private final CourseUnitStudentRepository enrolled;
    private final GroupContextStudentRepository contextStudents;
    private final StudentGroupRepository groups;
    private final GroupMemberRepository members;
    private final CompetencyRepository competencies;
    private final ProfileService profiles;
    private final StudentProjectViewRepository views;
    private final AppUserRepository users;
    private final ChatService chat;
    private final PeerEvaluationService peerEvaluations;
    private final ProjectGradeRepository grades;

    public StudentProjectService(StudentRepository students,
                                 CourseUnitStudentRepository enrolled,
                                 GroupContextStudentRepository contextStudents,
                                 StudentGroupRepository groups,
                                 GroupMemberRepository members,
                                 CompetencyRepository competencies,
                                 ProfileService profiles,
                                 StudentProjectViewRepository views,
                                 AppUserRepository users,
                                 ChatService chat,
                                 PeerEvaluationService peerEvaluations,
                                 ProjectGradeRepository grades) {
        this.students = students;
        this.enrolled = enrolled;
        this.contextStudents = contextStudents;
        this.groups = groups;
        this.members = members;
        this.competencies = competencies;
        this.profiles = profiles;
        this.views = views;
        this.users = users;
        this.chat = chat;
        this.peerEvaluations = peerEvaluations;
        this.grades = grades;
    }

    /**
     * Os projetos do aluno, por UC inscrita.
     *
     * @throws ResponseStatusException 404 se o aluno não existe
     */
    @Transactional(readOnly = true)
    public StudentProjectsResponse projectsOf(Long studentId) {
        if (!students.existsById(studentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Estudante não encontrado.");
        }
        List<CourseUnit> units = enrolled.findByStudentId(studentId).stream()
                .map(CourseUnitStudent::getCourseUnit)
                .filter(Objects::nonNull)
                .distinct()
                .sorted(BY_PLAN)
                .toList();
        Set<Long> unitIds = units.stream().map(CourseUnit::getId).collect(Collectors.toSet());

        Map<Long, LocalDateTime> seen = new HashMap<>();
        for (StudentProjectView view : views.findByStudentId(studentId)) {
            seen.put(view.getContextId(), view.getSeenAt());
        }

        Map<String, String> names = new LinkedHashMap<>();
        for (Competency competency : competencies.findAllByOrderByIdAsc()) {
            names.put(competency.getCode(), competency.getName());
        }
        List<String> codes = List.copyOf(names.keySet());

        // A conta do aluno, para contar as mensagens novas nos chats (Issue #138).
        Long userId = users.findByStudentId(studentId).map(AppUser::getId).orElse(null);

        Map<Long, List<Project>> byUnit = new HashMap<>();
        List<Project> others = new ArrayList<>();
        int unread = 0;
        long unreadMessages = 0;
        List<GroupContext> contexts = contextStudents.findByStudent_Id(studentId).stream()
                .map(GroupContextStudent::getContext)
                .filter(Objects::nonNull)
                .distinct()
                .sorted(BY_DUE_DATE)
                .toList();
        for (GroupContext context : contexts) {
            Project project = toProject(context, studentId, userId, seen.get(context.getId()), codes, names);
            if (project.unread()) {
                unread++;
            }
            if (project.group() != null) {
                unreadMessages += project.group().unreadMessages();
            }
            Long unitId = context.getCourseUnitId();
            if (unitId != null && unitIds.contains(unitId)) {
                byUnit.computeIfAbsent(unitId, id -> new ArrayList<>()).add(project);
            } else {
                others.add(project);
            }
        }

        List<UnitProjects> unitProjects = units.stream()
                .map(unit -> new UnitProjects(unit.getId(), unit.getCode(), unit.getName(), unit.getAcademicYear(),
                        unit.getSemester(), byUnit.getOrDefault(unit.getId(), List.of())))
                .toList();
        return new StudentProjectsResponse(unread, unreadMessages, unitProjects, others);
    }

    /**
     * O aluno abriu o projeto: deixa de aparecer como novo até o docente o mudar outra vez.
     *
     * @throws ResponseStatusException 404 se o aluno não está neste projeto
     */
    @Transactional
    public void markSeen(Long studentId, Long contextId) {
        if (!contextStudents.existsByContext_IdAndStudent_Id(contextId, studentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Projeto não encontrado.");
        }
        LocalDateTime now = LocalDateTime.now();
        StudentProjectView view = views.findByStudentIdAndContextId(studentId, contextId)
                .orElseGet(() -> new StudentProjectView(studentId, contextId, now));
        view.setSeenAt(now);
        views.save(view);
    }

    private Project toProject(GroupContext context, Long studentId, Long userId, LocalDateTime seenAt,
                              List<String> codes, Map<String, String> names) {
        LocalDateTime last = context.lastChangeAt();
        boolean unread = seenAt == null || (last != null && last.isAfter(seenAt));
        Group group = groupOf(context, studentId, userId, codes, names);
        boolean evaluationOpen = group != null && context.evaluationOpen(LocalDate.now());
        boolean evaluationDone = evaluationOpen
                && peerEvaluations.done(group.id(), studentId, group.members().size() - 1);
        // A nota só aparece depois de o aluno avaliar os colegas (Issue #26).
        Double grade = evaluationDone
                ? grades.findByGroupIdAndStudentId(group.id(), studentId).map(ProjectGrade::getGrade).orElse(null)
                : null;
        return new Project(context.getId(), context.getName(), context.getDescription(), context.getDueDate(),
                context.getGroupSize(), last, unread, group, evaluationOpen, evaluationDone, grade,
                grade == null ? null : ProjectGrade.passed(grade));
    }

    /** Grupo do aluno na geração mais recente, com a explicação, ou null se ainda não tem grupo. */
    private Group groupOf(GroupContext context, Long studentId, Long userId, List<String> codes,
                          Map<String, String> names) {
        List<StudentGroup> all = groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(context.getId());
        if (all.isEmpty()) {
            return null;
        }
        Integer latest = all.get(0).getGenerationNumber();

        List<List<GroupCandidate>> generation = new ArrayList<>();
        Map<Long, Student> studentsById = new HashMap<>();
        StudentGroup mine = null;
        int mineIndex = -1;
        for (StudentGroup group : all) {
            if (!group.getGenerationNumber().equals(latest)) {
                continue;
            }
            List<GroupCandidate> candidates = new ArrayList<>();
            for (GroupMember member : members.findByGroup_IdOrderByStudent_StudentNumberAsc(group.getId())) {
                Student student = member.getStudent();
                studentsById.put(student.getId(), student);
                candidates.add(GroupCandidate.fromProfile(student.getId(), student.getStudentNumber(),
                        student.getName(), profiles.getStudentProfile(student.getId())));
                if (student.getId().equals(studentId)) {
                    mine = group;
                    mineIndex = generation.size();
                }
            }
            if (!candidates.isEmpty()) {
                generation.add(candidates);
            }
        }
        if (mine == null || codes.isEmpty()) {
            return null;
        }

        List<GroupCandidate> myGroup = generation.get(mineIndex);
        GroupStatistics stats = GroupStatistics.ofAll(codes, generation).get(mineIndex);
        boolean generated = context.getGeneratedAt() != null;
        ProjectInsights.Result insights = ProjectInsights.of(codes, names, myGroup, studentId, stats,
                generation.size(), generated, context.getDueDate());

        List<Member> memberViews = myGroup.stream()
                .map(candidate -> {
                    Student student = studentsById.get(candidate.studentId());
                    return new Member(student.getId(), student.getStudentNumber(), student.getName(),
                            student.getEmail(), student.getId().equals(studentId),
                            ProjectInsights.bestArea(codes, candidate));
                })
                .toList();
        long unreadMessages = 0;
        if (userId != null) {
            unreadMessages = chat.unread(userId, mine.getId(), ChatChannel.STUDENTS);
            if (context.getCourseUnitId() != null) {
                unreadMessages += chat.unread(userId, mine.getId(), ChatChannel.TEACHER);
            }
        }
        return new Group(mine.getId(), mine.getGroupNumber(), unreadMessages, generated, stats.balanced(), memberViews,
                insights.areas(), insights.reasons(), insights.suggestions());
    }
}
