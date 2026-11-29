package com.studymatch.service;

import com.studymatch.dto.SwapStudentsRequest;
import com.studymatch.dto.SwapStudentsResponse;
import com.studymatch.grouping.GroupFormation;
import com.studymatch.model.GroupContext;
import com.studymatch.model.GroupMember;
import com.studymatch.model.GroupSwapLog;
import com.studymatch.model.Student;
import com.studymatch.model.StudentGroup;
import com.studymatch.profile.StudentProfile;
import com.studymatch.repository.CompetencyRepository;
import com.studymatch.repository.GroupContextRepository;
import com.studymatch.repository.GroupContextStudentRepository;
import com.studymatch.repository.GroupMemberRepository;
import com.studymatch.repository.GroupSwapLogRepository;
import com.studymatch.repository.StudentGroupRepository;
import com.studymatch.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GroupGenerationServiceSwapTest {

    @Mock
    private GroupContextRepository contextRepository;

    @Mock
    private GroupContextStudentRepository contextStudentRepository;

    @Mock
    private StudentGroupRepository studentGroupRepository;

    @Mock
    private GroupMemberRepository groupMemberRepository;

    @Mock
    private GroupSwapLogRepository groupSwapLogRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private CompetencyRepository competencyRepository;

    @Mock
    private ProfileService profileService;

    @Mock
    private GroupFormation groupFormation;

    private GroupGenerationService service;
    private GroupContext context;
    private Student s1;
    private Student s2;
    private Student s3;
    private Student s4;
    private StudentGroup g1;
    private StudentGroup g2;
    private GroupMember m1;
    private GroupMember m2;
    private GroupMember m3;
    private GroupMember m4;

    @BeforeEach
    void setUp() {
        service = new GroupGenerationService(
                contextRepository,
                contextStudentRepository,
                studentGroupRepository,
                groupMemberRepository,
                groupSwapLogRepository,
                studentRepository,
                competencyRepository,
                profileService,
                groupFormation
        );

        context = new GroupContext("Projeto QS");
        ReflectionTestUtils.setField(context, "id", 10L);

        s1 = createMockStudent(1L, "A001", "Ana");
        s2 = createMockStudent(2L, "A002", "Bruno");
        s3 = createMockStudent(3L, "A003", "Carla");
        s4 = createMockStudent(4L, "A004", "Diogo");

        g1 = new StudentGroup(context, 1, 1, 4.0, 0.0);
        ReflectionTestUtils.setField(g1, "id", 101L);

        g2 = new StudentGroup(context, 1, 2, 4.0, 0.0);
        ReflectionTestUtils.setField(g2, "id", 102L);

        m1 = new GroupMember(g1, s1, 10L, 1);
        m2 = new GroupMember(g1, s2, 10L, 1);
        m3 = new GroupMember(g2, s3, 10L, 1);
        m4 = new GroupMember(g2, s4, 10L, 1);
    }

    private Student createMockStudent(Long id, String studentNumber, String name) {
        Student student = mock(Student.class);
        lenient().when(student.getId()).thenReturn(id);
        lenient().when(student.getStudentNumber()).thenReturn(studentNumber);
        lenient().when(student.getName()).thenReturn(name);
        return student;
    }

    private StudentProfile emptyProfile() {
        return new StudentProfile(0, 1.0, List.of());
    }

    @Test
    void swapStudents_validSwap_updatesMembersRecalculatesAndLogsAudit() {
        when(contextRepository.findById(10L)).thenReturn(Optional.of(context));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(s1));
        when(studentRepository.findById(3L)).thenReturn(Optional.of(s3));
        when(studentGroupRepository.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(10L))
                .thenReturn(List.of(g1, g2));
        when(groupMemberRepository.findByContextIdAndGenerationNumber(10L, 1))
                .thenReturn(List.of(m1, m2, m3, m4));
        when(studentGroupRepository.findByContext_IdAndGenerationNumberOrderByGroupNumberAsc(10L, 1))
                .thenReturn(List.of(g1, g2));

        when(competencyRepository.findAllByOrderByIdAsc()).thenReturn(List.of());

        when(groupMemberRepository.findByGroup_IdOrderByStudent_StudentNumberAsc(101L))
                .thenReturn(List.of(new GroupMember(g1, s2, 10L, 1), new GroupMember(g1, s3, 10L, 1)));
        when(groupMemberRepository.findByGroup_IdOrderByStudent_StudentNumberAsc(102L))
                .thenReturn(List.of(new GroupMember(g2, s1, 10L, 1), new GroupMember(g2, s4, 10L, 1)));

        lenient().when(profileService.getStudentProfile(any())).thenReturn(emptyProfile());

        when(groupSwapLogRepository.save(any(GroupSwapLog.class))).thenAnswer(invocation -> {
            GroupSwapLog log = invocation.getArgument(0);
            ReflectionTestUtils.setField(log, "id", 55L);
            ReflectionTestUtils.setField(log, "swappedAt", LocalDateTime.of(2026, 11, 29, 14, 0));
            return log;
        });

        SwapStudentsResponse response = service.swapStudents(
                10L,
                new SwapStudentsRequest(1L, 3L),
                "admin@upt.pt"
        );

        assertNotNull(response);
        assertEquals(10L, response.contextId());
        assertEquals(1, response.generationNumber());
        assertTrue(response.balanced());
        assertNull(response.warning());
        assertNotNull(response.swap());
        assertEquals(55L, response.swap().id());
        assertEquals("admin@upt.pt", response.swap().performedBy());
        assertEquals(1L, response.swap().firstStudentId());
        assertEquals(1, response.swap().firstPreviousGroupNumber());
        assertEquals(3L, response.swap().secondStudentId());
        assertEquals(2, response.swap().secondPreviousGroupNumber());

        ArgumentCaptor<GroupSwapLog> logCaptor = ArgumentCaptor.forClass(GroupSwapLog.class);
        verify(groupSwapLogRepository).save(logCaptor.capture());
        assertEquals("admin@upt.pt", logCaptor.getValue().getPerformedBy());
    }

    @Test
    void swapStudents_sameGroup_returnsBadRequest() {
        when(contextRepository.findById(10L)).thenReturn(Optional.of(context));
        when(studentRepository.findById(1L)).thenReturn(Optional.of(s1));
        when(studentRepository.findById(2L)).thenReturn(Optional.of(s2));
        when(studentGroupRepository.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(10L))
                .thenReturn(List.of(g1, g2));
        when(groupMemberRepository.findByContextIdAndGenerationNumber(10L, 1))
                .thenReturn(List.of(m1, m2, m3, m4));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.swapStudents(10L, new SwapStudentsRequest(1L, 2L), "ADMIN")
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void swapStudents_missingContext_returnsNotFound() {
        when(contextRepository.findById(99L)).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> service.swapStudents(99L, new SwapStudentsRequest(1L, 3L), "ADMIN")
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }
}