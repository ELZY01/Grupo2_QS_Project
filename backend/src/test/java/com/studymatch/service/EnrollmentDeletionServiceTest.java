package com.studymatch.service;

import com.studymatch.dto.EnrollmentRequest;
import com.studymatch.model.CourseUnit;
import com.studymatch.model.Enrollment;
import com.studymatch.model.Enrollment.EnrollmentStatus;
import com.studymatch.model.Student;
import com.studymatch.repository.CourseUnitRepository;
import com.studymatch.repository.EnrollmentRepository;
import com.studymatch.repository.StudentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Apagar uma inscrição do histórico e regra do semestre (EnrollmentService),
 * com os repositórios simulados.
 */
@ExtendWith(MockitoExtension.class)
class EnrollmentDeletionServiceTest {

    @Mock
    private EnrollmentRepository enrollments;

    @Mock
    private StudentRepository students;

    @Mock
    private CourseUnitRepository courseUnits;

    @InjectMocks
    private EnrollmentService service;

    private Student ana;
    private CourseUnit unit;

    @BeforeEach
    void setUp() {
        ana = mock(Student.class);
        unit = mock(CourseUnit.class);
    }

    @Test
    void deletingFlushesBeforeRenumberingTheAttemptsThatRemain() {
        when(ana.getId()).thenReturn(1L);
        when(unit.getId()).thenReturn(2L);
        Enrollment wrong = enrollment(2);
        Enrollment third = enrollment(3);
        Enrollment first = enrollment(1);
        when(enrollments.findById(20L)).thenReturn(Optional.of(wrong));
        // O repositório devolve da tentativa maior para a menor.
        when(enrollments.findByStudentIdAndCourseUnitIdOrderByAttemptNumberDesc(1L, 2L))
                .thenReturn(new ArrayList<>(List.of(third, first)));

        service.deleteEnrollment(1L, 20L);

        assertEquals(1, first.getAttemptNumber());
        assertEquals(2, third.getAttemptNumber());
        // Sem o flush, o Hibernate faria os updates antes do delete.
        InOrder order = inOrder(enrollments);
        order.verify(enrollments).delete(wrong);
        order.verify(enrollments).flush();
        order.verify(enrollments).saveAndFlush(third);
        // A 1.ª não muda de número, por isso não é gravada.
        verify(enrollments, never()).saveAndFlush(first);
    }

    @Test
    void anEnrollmentOfAnotherStudentIsNotFound() {
        Student rui = mock(Student.class);
        when(rui.getId()).thenReturn(9L);
        Enrollment ruis = new Enrollment(rui, unit, 2025, 1, 1, 12, EnrollmentStatus.APROVADO);
        when(enrollments.findById(30L)).thenReturn(Optional.of(ruis));

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.deleteEnrollment(1L, 30L));

        assertEquals(HttpStatus.NOT_FOUND, e.getStatusCode());
        verify(enrollments, never()).delete(any());
    }

    @Test
    void anUnknownEnrollmentIsNotFound() {
        when(enrollments.findById(99L)).thenReturn(Optional.empty());

        assertEquals(HttpStatus.NOT_FOUND,
                assertThrows(ResponseStatusException.class, () -> service.deleteEnrollment(1L, 99L)).getStatusCode());
    }

    @Test
    void aCourseUnitOfTheSecondSemesterRefusesTheFirst() {
        when(students.findById(1L)).thenReturn(Optional.of(ana));
        when(courseUnits.findById(2L)).thenReturn(Optional.of(unit));
        when(unit.getSemester()).thenReturn(2);
        when(unit.getName()).thenReturn("Bases de Dados");

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.createEnrollment(1L, new EnrollmentRequest(2L, 2025, 1, 14, EnrollmentStatus.APROVADO)));

        assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
        assertEquals("Bases de Dados é do 2.º semestre, não do 1.º.", e.getReason());
        verify(enrollments, never()).save(any());
    }

    @Test
    void aCourseUnitWithoutSemesterAcceptsBoth() {
        when(students.findById(1L)).thenReturn(Optional.of(ana));
        when(courseUnits.findById(2L)).thenReturn(Optional.of(unit));
        when(unit.getSemester()).thenReturn(null);
        when(enrollments.save(any(Enrollment.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals(2, service.createEnrollment(1L,
                new EnrollmentRequest(2L, 2025, 2, 14, EnrollmentStatus.APROVADO)).semester());
    }

    private Enrollment enrollment(int attempt) {
        return new Enrollment(ana, unit, 2020 + attempt, 1, attempt, 10, EnrollmentStatus.APROVADO);
    }
}
