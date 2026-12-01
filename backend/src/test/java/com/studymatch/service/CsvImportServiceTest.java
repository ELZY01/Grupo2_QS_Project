
package com.studymatch.service;

import com.studymatch.dto.CsvImportResponse;
import com.studymatch.model.CourseUnit;
import com.studymatch.model.Student;
import com.studymatch.repository.CourseUnitRepository;
import com.studymatch.repository.CourseUnitTeacherRepository;
import com.studymatch.repository.StudentRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class CsvImportServiceTest {

    private StudentRepository students;
    private CourseUnitRepository courseUnits;
    private CourseUnitTeacherRepository teachers;
    private StudentService studentService;
    private EnrollmentService enrollmentService;
    private CsvImportService service;

    private CourseUnit courseUnit;

    @BeforeEach
    void setUp() {
        students = mock(StudentRepository.class);
        courseUnits = mock(CourseUnitRepository.class);
        teachers = mock(CourseUnitTeacherRepository.class);
        studentService = mock(StudentService.class);
        enrollmentService = mock(EnrollmentService.class);

        service = new CsvImportService(
                students,
                courseUnits,
                teachers,
                studentService,
                enrollmentService
        );

        courseUnit = new CourseUnit();
        ReflectionTestUtils.setField(courseUnit, "id", 10L);

        when(courseUnits.findById(10L))
                .thenReturn(Optional.of(courseUnit));

        when(teachers.existsByCourseUnitIdAndTeacherId(10L, 3L))
                .thenReturn(true);
    }

    private MockMultipartFile criarCsv(String conteudo) {
        return new MockMultipartFile(
                "file",
                "alunos.csv",
                "text/csv",
                conteudo.getBytes(StandardCharsets.UTF_8)
        );
    }

    @Test
    void deveImportarEstudanteNovo() {
        String csv = """
                studentNumber,name,email,course,academicYear,schoolYear,semester,grade
                20260001,Ana,ana@email.com,LEI,1,2026,1,15
                """;

        Student student = new Student(
                "20260001", "Ana", "ana@email.com", "LEI", 1
        );
        ReflectionTestUtils.setField(student, "id", 1L);

        when(students.findByStudentNumberIgnoreCase("20260001"))
                .thenReturn(Optional.empty());
        when(students.findByEmailIgnoreCase("ana@email.com"))
                .thenReturn(Optional.empty());
        when(studentService.createStudent(any(Student.class)))
                .thenReturn(student);

        CsvImportResponse response = service.importCsv(
                3L, 10L, criarCsv(csv)
        );

        assertEquals(1, response.totalRows());
        assertEquals(1, response.studentsCreated());
        assertEquals(1, response.enrollmentsImported());
        assertTrue(response.errors().isEmpty());

        verify(studentService).createStudent(any(Student.class));
        verify(enrollmentService).createEnrollment(eq(1L), any());
    }

    @Test
    void naoDeveDuplicarEstudanteExistente() {
        String csv = """
                studentNumber,name,email,course,academicYear,schoolYear,semester,grade
                20260001,Ana,ana@email.com,LEI,1,2026,1,15
                """;

        Student student = new Student(
                "20260001", "Ana", "ana@email.com", "LEI", 1
        );
        ReflectionTestUtils.setField(student, "id", 1L);

        when(students.findByStudentNumberIgnoreCase("20260001"))
                .thenReturn(Optional.of(student));
        when(students.findByEmailIgnoreCase("ana@email.com"))
                .thenReturn(Optional.of(student));

        CsvImportResponse response = service.importCsv(
                3L, 10L, criarCsv(csv)
        );

        assertEquals(1, response.studentsAlreadyExisted());
        assertEquals(0, response.studentsCreated());
        assertEquals(1, response.enrollmentsImported());

        verify(studentService, never()).createStudent(any());
        verify(enrollmentService).createEnrollment(eq(1L), any());
    }

    @Test
    void deveIdentificarLinhaComDadosInvalidos() {
        String csv = """
                studentNumber,name,email,course,academicYear,schoolYear,semester,grade
                20260001,Ana,email-invalido,LEI,1,2026,1,15
                """;

        CsvImportResponse response = service.importCsv(
                3L, 10L, criarCsv(csv)
        );

        assertEquals(1, response.totalRows());
        assertEquals(1, response.errors().size());
        assertEquals(2, response.errors().get(0).line());

        verify(studentService, never()).createStudent(any());
        verify(enrollmentService, never()).createEnrollment(any(), any());
    }

    @Test
    void deveRejeitarDocenteSemAcessoAUnidadeCurricular() {
        when(teachers.existsByCourseUnitIdAndTeacherId(10L, 3L))
                .thenReturn(false);

        ResponseStatusException erro = assertThrows(
                ResponseStatusException.class,
                () -> service.importCsv(
                        3L, 10L, criarCsv("dados")
                )
        );

        assertEquals(HttpStatus.FORBIDDEN, erro.getStatusCode());
    }

    @Test
    void deveRejeitarFicheiroVazio() {
        MockMultipartFile file = criarCsv("");

        assertThrows(
                ResponseStatusException.class,
                () -> service.importCsv(3L, 10L, file)
        );
    }

    @Test
    void deveRejeitarNumeroEEmailDeEstudantesDiferentes() {
        String csv = """
                studentNumber,name,email,course,academicYear,schoolYear,semester,grade
                20260001,Ana,bruno@email.com,LEI,1,2026,1,15
                """;

        Student ana = new Student(
                "20260001", "Ana", "ana@email.com", "LEI", 1
        );
        Student bruno = new Student(
                "20260002", "Bruno", "bruno@email.com", "LEI", 1
        );

        ReflectionTestUtils.setField(ana, "id", 1L);
        ReflectionTestUtils.setField(bruno, "id", 2L);

        when(students.findByStudentNumberIgnoreCase("20260001"))
                .thenReturn(Optional.of(ana));
        when(students.findByEmailIgnoreCase("bruno@email.com"))
                .thenReturn(Optional.of(bruno));

        CsvImportResponse response = service.importCsv(
                3L, 10L, criarCsv(csv)
        );

        assertEquals(1, response.errors().size());
        assertEquals(0, response.enrollmentsImported());
        verify(studentService, never()).createStudent(any());
    }

    @Test
    void deveRejeitarNumeroExistenteComEmailDiferente() {
        String csv = """
                studentNumber,name,email,course,academicYear,schoolYear,semester,grade
                20260001,Ana,novo@email.com,LEI,1,2026,1,15
                """;

        Student ana = new Student(
                "20260001", "Ana", "ana@email.com", "LEI", 1
        );
        ReflectionTestUtils.setField(ana, "id", 1L);

        when(students.findByStudentNumberIgnoreCase("20260001"))
                .thenReturn(Optional.of(ana));
        when(students.findByEmailIgnoreCase("novo@email.com"))
                .thenReturn(Optional.empty());

        CsvImportResponse response = service.importCsv(
                3L, 10L, criarCsv(csv)
        );

        assertEquals(1, response.errors().size());
        assertEquals(0, response.enrollmentsImported());
        verify(studentService, never()).createStudent(any());
    }
}
