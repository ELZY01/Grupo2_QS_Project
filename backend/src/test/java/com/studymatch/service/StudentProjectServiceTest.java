package com.studymatch.service;

import com.studymatch.dto.StudentProjectsResponse;
import com.studymatch.dto.StudentProjectsResponse.Project;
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
import com.studymatch.profile.StudentProfile;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Separador "Projetos" (Issue #137, StudentProjectService), com os repositórios simulados.
 */
@ExtendWith(MockitoExtension.class)
class StudentProjectServiceTest {

    private static final long ANA = 1L;
    private static final LocalDateTime MONDAY = LocalDateTime.of(2026, 11, 23, 10, 0);

    @Mock
    private StudentRepository students;
    @Mock
    private CourseUnitStudentRepository enrolled;
    @Mock
    private GroupContextStudentRepository contextStudents;
    @Mock
    private StudentGroupRepository groups;
    @Mock
    private GroupMemberRepository members;
    @Mock
    private CompetencyRepository competencies;
    @Mock
    private ProfileService profiles;
    @Mock
    private StudentProjectViewRepository views;
    @Mock
    private AppUserRepository users;
    @Mock
    private ChatService chat;
    @Mock
    private PeerEvaluationService peerEvaluations;
    @Mock
    private ProjectGradeRepository grades;

    @InjectMocks
    private StudentProjectService service;

    @BeforeEach
    void setUp() {
        lenient().when(students.existsById(ANA)).thenReturn(true);
        lenient().when(competencies.findAllByOrderByIdAsc()).thenReturn(List.of(
                new Competency("ORG", "Organização", "", true),
                new Competency("PROG", "Programação", "", true)));
        lenient().when(profiles.getStudentProfile(anyLong())).thenReturn(new StudentProfile(0, 1.0, List.of()));
        lenient().when(views.findByStudentId(ANA)).thenReturn(List.of());
    }

    @Test
    void projectsAreGroupedByTheEnrolledUnitsInPlanOrder() {
        CourseUnit qs = unit(31L, "QS", "Qualidade de Software", 3, 1);
        CourseUnit poo = unit(7L, "POO", "Programação Orientada a Objetos", 1, 2);
        CourseUnit bd = unit(17L, "BD", "Bases de Dados", 2, 2);
        enrolledIn(qs, poo, bd);
        GroupContext qsWork = context(20L, "Projeto final", 31L, LocalDate.of(2026, 12, 18));
        GroupContext adminWork = context(21L, "Ficha do admin", null, null);
        GroupContext oldUnit = context(22L, "Trabalho de ES", 99L, null);
        eligibleIn(qsWork, adminWork, oldUnit);

        StudentProjectsResponse response = service.projectsOf(ANA);

        assertEquals(List.of("POO", "BD", "QS"), response.courseUnits().stream()
                .map(StudentProjectsResponse.UnitProjects::code).toList());
        assertEquals(List.of(), response.courseUnits().get(0).projects());
        assertEquals(List.of("Projeto final"), response.courseUnits().get(2).projects().stream()
                .map(Project::name).toList());
        // Sem UC, ou de uma UC em que já não está inscrito: "Outros projetos" (o mais recente primeiro).
        assertEquals(List.of("Trabalho de ES", "Ficha do admin"), response.otherProjects().stream()
                .map(Project::name).toList());
        assertEquals(3, response.unreadCount());
    }

    @Test
    void aProjectIsNewUntilSeenAndAgainAfterAChange() {
        enrolledIn();
        GroupContext neverSeen = context(20L, "Nunca aberto", null, null);
        GroupContext seenAfter = context(21L, "Aberto depois", null, null);
        GroupContext changedAfter = context(22L, "Mudou depois", null, null);
        eligibleIn(neverSeen, seenAfter, changedAfter);
        when(views.findByStudentId(ANA)).thenReturn(List.of(
                new StudentProjectView(ANA, 21L, MONDAY.plusHours(1)),
                new StudentProjectView(ANA, 22L, MONDAY.minusHours(1))));

        StudentProjectsResponse response = service.projectsOf(ANA);

        assertEquals(List.of(true, false, true), response.otherProjects().stream()
                .sorted((a, b) -> Long.compare(a.contextId(), b.contextId()))
                .map(Project::unread).toList());
        assertEquals(2, response.unreadCount());
    }

    @Test
    void projectsWithADueDateComeFirstTheClosestOneFirst() {
        enrolledIn();
        GroupContext later = context(10L, "Relatório", null, LocalDate.of(2027, 1, 20));
        GroupContext sooner = context(11L, "Protótipo", null, LocalDate.of(2026, 12, 5));
        GroupContext oldNoDate = context(12L, "Ficha 1", null, null);
        GroupContext newNoDate = context(13L, "Ficha 2", null, null);
        when(oldNoDate.getCreatedAt()).thenReturn(MONDAY.minusDays(30));
        when(newNoDate.getCreatedAt()).thenReturn(MONDAY);
        eligibleIn(later, oldNoDate, sooner, newNoDate);

        assertEquals(List.of("Protótipo", "Relatório", "Ficha 2", "Ficha 1"),
                service.projectsOf(ANA).otherProjects().stream().map(Project::name).toList());
    }

    @Test
    void theGroupComesFromTheLatestGenerationWithTheExplanationAndOnlyTheStrongestAreaOfEachMember() {
        enrolledIn();
        GroupContext work = context(20L, "Projeto", null, LocalDate.of(2026, 12, 18));
        when(work.getGeneratedAt()).thenReturn(MONDAY);
        eligibleIn(work);
        Student ana = student(ANA, "a1", "Ana");
        Student rui = student(2L, "a2", "Rui");
        Student eva = student(3L, "a3", "Eva");
        StudentGroup newer = group(200L, 2, 3);
        StudentGroup other = group(201L, 2, 4);
        StudentGroup older = group(100L, 1, 1);
        when(groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(20L)).thenReturn(List.of(newer, other, older));
        GroupMember anaIn = member(ana);
        GroupMember ruiIn = member(rui);
        GroupMember evaIn = member(eva);
        when(members.findByGroup_IdOrderByStudent_StudentNumberAsc(200L)).thenReturn(List.of(anaIn, ruiIn));
        when(members.findByGroup_IdOrderByStudent_StudentNumberAsc(201L)).thenReturn(List.of(evaIn));

        StudentProjectsResponse.Group group = service.projectsOf(ANA).otherProjects().get(0).group();

        assertEquals(3, group.number());
        assertTrue(group.generated());
        assertEquals(List.of("Ana", "Rui"), group.members().stream().map(StudentProjectsResponse.Member::name).toList());
        assertTrue(group.members().get(0).me());
        assertFalse(group.members().get(1).me());
        assertEquals("a2@ulusofona.pt", group.members().get(1).email());
        // Sem perfil, não há área mais forte; a explicação diz que contou a média neutra.
        assertNull(group.members().get(0).strongestArea());
        assertEquals(2, group.areas().size());
        assertTrue(group.reasons().stream().anyMatch(r -> r.contains("média neutra")));
        // A geração antiga (grupo 1) não é lida.
        verify(members, never()).findByGroup_IdOrderByStudent_StudentNumberAsc(100L);
    }

    @Test
    void theGroupBringsTheNewChatMessagesAndTheEvaluationState() {
        enrolledIn();
        AppUser account = mock(AppUser.class);
        when(account.getId()).thenReturn(50L);
        when(users.findByStudentId(ANA)).thenReturn(Optional.of(account));
        GroupContext finished = context(20L, "Terminado", 31L, LocalDate.of(2026, 11, 1));
        when(finished.evaluationOpen(any())).thenReturn(true);
        eligibleIn(finished);
        StudentGroup group = group(200L, 1, 2);
        GroupMember anaIn = member(student(ANA, "a1", "Ana"));
        GroupMember ruiIn = member(student(2L, "a2", "Rui"));
        when(groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(20L)).thenReturn(List.of(group));
        when(members.findByGroup_IdOrderByStudent_StudentNumberAsc(200L)).thenReturn(List.of(anaIn, ruiIn));
        when(chat.unread(50L, 200L, ChatChannel.STUDENTS)).thenReturn(3L);
        when(chat.unread(50L, 200L, ChatChannel.TEACHER)).thenReturn(2L);
        when(peerEvaluations.done(200L, ANA, 1)).thenReturn(false);

        StudentProjectsResponse response = service.projectsOf(ANA);

        Project project = response.otherProjects().get(0);
        assertEquals(200L, project.group().id());
        assertEquals(5, project.group().unreadMessages());
        assertEquals(5, response.unreadMessages());
        assertTrue(project.evaluationOpen());
        assertFalse(project.evaluationDone());
        // Sem avaliar os colegas, a nota não aparece (nem se procura).
        assertNull(project.grade());
        assertNull(project.passed());
        org.mockito.Mockito.verifyNoInteractions(grades);
    }

    @Test
    void afterEvaluatingTheColleaguesTheStudentSeesTheGrade() {
        enrolledIn();
        GroupContext finished = context(20L, "Terminado", 31L, LocalDate.of(2026, 11, 1));
        when(finished.evaluationOpen(any())).thenReturn(true);
        eligibleIn(finished);
        StudentGroup group = group(200L, 1, 2);
        GroupMember anaIn = member(student(ANA, "a1", "Ana"));
        GroupMember ruiIn = member(student(2L, "a2", "Rui"));
        when(groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(20L)).thenReturn(List.of(group));
        when(members.findByGroup_IdOrderByStudent_StudentNumberAsc(200L)).thenReturn(List.of(anaIn, ruiIn));
        when(peerEvaluations.done(200L, ANA, 1)).thenReturn(true);
        when(grades.findByGroupIdAndStudentId(200L, ANA)).thenReturn(Optional.of(new ProjectGrade(200L, ANA, 9.0)));

        Project project = service.projectsOf(ANA).otherProjects().get(0);

        assertTrue(project.evaluationDone());
        assertEquals(9.0, project.grade());
        assertFalse(project.passed());
    }

    @Test
    void withoutGroupsOrOutsideTheLatestGenerationThereIsNoGroupYet() {
        enrolledIn();
        GroupContext noGroups = context(20L, "Sem grupos", null, null);
        GroupContext leftOut = context(21L, "Ficou de fora", null, null);
        eligibleIn(noGroups, leftOut);
        StudentGroup group = group(300L, 1, 1);
        GroupMember other = member(student(7L, "a7", "Outro"));
        when(groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(21L)).thenReturn(List.of(group));
        when(members.findByGroup_IdOrderByStudent_StudentNumberAsc(300L)).thenReturn(List.of(other));

        List<Project> projects = service.projectsOf(ANA).otherProjects();

        assertTrue(projects.stream().allMatch(p -> p.group() == null));
    }

    @Test
    void withoutCompetenciesTheGroupCannotBeExplained() {
        enrolledIn();
        when(competencies.findAllByOrderByIdAsc()).thenReturn(List.of());
        GroupContext work = context(20L, "Projeto", null, null);
        eligibleIn(work);
        StudentGroup group = group(200L, 1, 1);
        GroupMember anaIn = member(student(ANA, "a1", "Ana"));
        when(groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(20L)).thenReturn(List.of(group));
        when(members.findByGroup_IdOrderByStudent_StudentNumberAsc(200L)).thenReturn(List.of(anaIn));

        assertNull(service.projectsOf(ANA).otherProjects().get(0).group());
    }

    @Test
    void theCountersCountTheUnreadProjectsAndMessagesWithoutCalculatingProfiles() {
        AppUser account = mock(AppUser.class);
        when(account.getId()).thenReturn(50L);
        when(users.findByStudentId(ANA)).thenReturn(Optional.of(account));
        GroupContext unitWork = context(20L, "Da UC", 31L, null);
        GroupContext adminWork = context(21L, "Do admin", null, null);
        GroupContext noGroups = context(22L, "Sem grupos", null, null);
        eligibleIn(unitWork, adminWork, noGroups);
        // O 21 foi aberto depois da última mudança; o 20 e o 22 nunca foram abertos.
        when(views.findByStudentId(ANA)).thenReturn(List.of(new StudentProjectView(ANA, 21L, MONDAY.plusHours(1))));
        StudentGroup mine = group(200L, 2, 1);
        StudentGroup older = group(100L, 1, 1);
        StudentGroup adminGroup = group(300L, 1, 1);
        GroupMember otherIn = member(student(7L, "a7", "Outro"), mine);
        GroupMember anaIn = member(student(ANA, "a1", "Ana"), mine);
        GroupMember anaInAdmin = member(student(ANA, "a1", "Ana"), adminGroup);
        when(groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(20L)).thenReturn(List.of(mine, older));
        when(groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(21L)).thenReturn(List.of(adminGroup));
        when(groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(22L)).thenReturn(List.of());
        when(members.findByContextIdAndGenerationNumber(20L, 2)).thenReturn(List.of(otherIn, anaIn));
        when(members.findByContextIdAndGenerationNumber(21L, 1)).thenReturn(List.of(anaInAdmin));
        when(chat.unread(50L, 200L, ChatChannel.STUDENTS)).thenReturn(3L);
        when(chat.unread(50L, 200L, ChatChannel.TEACHER)).thenReturn(2L);
        when(chat.unread(50L, 300L, ChatChannel.STUDENTS)).thenReturn(1L);

        StudentProjectsResponse.Unread unread = service.unreadOf(ANA);

        assertEquals(2, unread.unreadCount());
        // 3 + 2 no projeto da UC; o do admin não tem chat com o docente.
        assertEquals(6, unread.unreadMessages());
        verify(chat, never()).unread(50L, 300L, ChatChannel.TEACHER);
        org.mockito.Mockito.verifyNoInteractions(profiles);
    }

    @Test
    void withoutAnAccountTheCountersHaveNoMessagesAndAnUnknownStudentGives404() {
        eligibleIn(context(20L, "Projeto", null, null));

        assertEquals(new StudentProjectsResponse.Unread(1, 0), service.unreadOf(ANA));
        org.mockito.Mockito.verifyNoInteractions(chat, members);

        when(students.existsById(99L)).thenReturn(false);
        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class, () -> service.unreadOf(99L)).getStatusCode());
    }

    @Test
    void anUnknownStudentGives404() {
        when(students.existsById(99L)).thenReturn(false);

        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class, () -> service.projectsOf(99L)).getStatusCode());
    }

    @Test
    void openingAProjectForTheFirstTimeSavesWhenItWasSeen() {
        when(contextStudents.existsByContext_IdAndStudent_Id(20L, ANA)).thenReturn(true);
        when(views.findByStudentIdAndContextId(ANA, 20L)).thenReturn(Optional.empty());

        service.markSeen(ANA, 20L);

        ArgumentCaptor<StudentProjectView> saved = ArgumentCaptor.forClass(StudentProjectView.class);
        verify(views).save(saved.capture());
        assertEquals(ANA, saved.getValue().getStudentId());
        assertEquals(20L, saved.getValue().getContextId());
        assertTrue(saved.getValue().getSeenAt().isAfter(MONDAY));
    }

    @Test
    void openingItAgainUpdatesTheSameRow() {
        StudentProjectView old = new StudentProjectView(ANA, 20L, MONDAY);
        when(contextStudents.existsByContext_IdAndStudent_Id(20L, ANA)).thenReturn(true);
        when(views.findByStudentIdAndContextId(ANA, 20L)).thenReturn(Optional.of(old));

        service.markSeen(ANA, 20L);

        verify(views).save(old);
        assertTrue(old.getSeenAt().isAfter(MONDAY));
    }

    @Test
    void aProjectTheStudentIsNotInGives404() {
        when(contextStudents.existsByContext_IdAndStudent_Id(20L, ANA)).thenReturn(false);

        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class, () -> service.markSeen(ANA, 20L)).getStatusCode());
        verify(views, never()).save(any());
    }

    // --- Ajudas -----------------------------------------------------------

    private void enrolledIn(CourseUnit... units) {
        // As inscrições são criadas antes do when(...): não se pode simular dentro de outra simulação.
        List<CourseUnitStudent> enrollments = Arrays.stream(units)
                .map(unit -> {
                    CourseUnitStudent enrollment = mock(CourseUnitStudent.class);
                    when(enrollment.getCourseUnit()).thenReturn(unit);
                    return enrollment;
                })
                .toList();
        when(enrolled.findByStudentId(ANA)).thenReturn(enrollments);
    }

    private void eligibleIn(GroupContext... contexts) {
        when(contextStudents.findByStudent_Id(ANA)).thenReturn(Arrays.stream(contexts)
                .map(context -> new GroupContextStudent(context, null))
                .toList());
    }

    private static CourseUnit unit(long id, String code, String name, int year, int semester) {
        CourseUnit unit = mock(CourseUnit.class);
        lenient().when(unit.getId()).thenReturn(id);
        lenient().when(unit.getCode()).thenReturn(code);
        lenient().when(unit.getName()).thenReturn(name);
        lenient().when(unit.getAcademicYear()).thenReturn(year);
        lenient().when(unit.getSemester()).thenReturn(semester);
        return unit;
    }

    private static GroupContext context(long id, String name, Long unitId, LocalDate dueDate) {
        GroupContext context = mock(GroupContext.class);
        lenient().when(context.getId()).thenReturn(id);
        lenient().when(context.getName()).thenReturn(name);
        lenient().when(context.getCourseUnitId()).thenReturn(unitId);
        lenient().when(context.getDueDate()).thenReturn(dueDate);
        lenient().when(context.getCreatedAt()).thenReturn(MONDAY.minusDays(1));
        lenient().when(context.lastChangeAt()).thenReturn(MONDAY);
        return context;
    }

    private static Student student(long id, String number, String name) {
        Student student = mock(Student.class);
        lenient().when(student.getId()).thenReturn(id);
        lenient().when(student.getStudentNumber()).thenReturn(number);
        lenient().when(student.getName()).thenReturn(name);
        lenient().when(student.getEmail()).thenReturn(number + "@ulusofona.pt");
        return student;
    }

    private static StudentGroup group(long id, int generation, int number) {
        StudentGroup group = mock(StudentGroup.class);
        lenient().when(group.getId()).thenReturn(id);
        lenient().when(group.getGenerationNumber()).thenReturn(generation);
        lenient().when(group.getGroupNumber()).thenReturn(number);
        return group;
    }

    private static GroupMember member(Student student) {
        GroupMember member = mock(GroupMember.class);
        lenient().when(member.getStudent()).thenReturn(student);
        return member;
    }

    private static GroupMember member(Student student, StudentGroup group) {
        GroupMember member = member(student);
        lenient().when(member.getGroup()).thenReturn(group);
        return member;
    }
}
