
package com.studymatch.service;

import com.studymatch.dto.CsvImportError;
import com.studymatch.dto.CsvImportResponse;
import com.studymatch.dto.EnrollmentRequest;
import com.studymatch.model.CourseUnit;
import com.studymatch.model.Enrollment.EnrollmentStatus;
import com.studymatch.model.Student;
import com.studymatch.repository.CourseUnitRepository;
import com.studymatch.repository.CourseUnitTeacherRepository;
import com.studymatch.repository.StudentRepository;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class CsvImportService {

    private final StudentRepository studentRepository;
    private final CourseUnitRepository courseUnitRepository;
    private final CourseUnitTeacherRepository teacherRepository;
    private final StudentService studentService;
    private final EnrollmentService enrollmentService;

    public CsvImportService(
            StudentRepository studentRepository,
            CourseUnitRepository courseUnitRepository,
            CourseUnitTeacherRepository teacherRepository,
            StudentService studentService,
            EnrollmentService enrollmentService) {

        this.studentRepository = studentRepository;
        this.courseUnitRepository = courseUnitRepository;
        this.teacherRepository = teacherRepository;
        this.studentService = studentService;
        this.enrollmentService = enrollmentService;
    }

    /**
     * Importa estudantes e respetivas notas a partir de um CSV.
     */
    public CsvImportResponse importCsv(
            Long teacherId,
            Long courseUnitId,
            MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "O ficheiro CSV é obrigatório."
            );
        }

        // Confirma que a unidade curricular existe.
        CourseUnit courseUnit = courseUnitRepository.findById(courseUnitId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Unidade curricular não encontrada."
                ));

        // Confirma que a UC pertence ao docente autenticado.
        if (!teacherRepository.existsByCourseUnitIdAndTeacherId(
                courseUnitId, teacherId)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Esta UC não te está atribuída."
            );
        }

        int totalRows = 0;
        int studentsCreated = 0;
        int studentsAlreadyExisted = 0;
        int enrollmentsImported = 0;

        List<CsvImportError> errors = new ArrayList<>();

        try (
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(
                                file.getInputStream(),
                                StandardCharsets.UTF_8
                        )
                );

                CSVParser parser = CSVFormat.DEFAULT.builder()
                        .setHeader()
                        .setSkipHeaderRecord(true)
                        .setIgnoreEmptyLines(true)
                        .setTrim(true)
                        .get()
                        .parse(reader)
        ) {

            // Verifica os cabeçalhos obrigatórios.
            List<String> requiredHeaders = List.of(
                    "studentNumber",
                    "name",
                    "email",
                    "course",
                    "academicYear",
                    "schoolYear",
                    "semester",
                    "grade"
            );

            if (!parser.getHeaderNames().containsAll(requiredHeaders)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "O CSV deve conter os cabeçalhos: "
                                + String.join(", ", requiredHeaders)
                );
            }

            for (CSVRecord record : parser) {

                totalRows++;

                int line = (int) record.getRecordNumber() + 1;

                try {

                    String studentNumber = record.get("studentNumber");
                    String name = record.get("name");
                    String email = record.get("email");
                    String course = record.get("course");

                    if (studentNumber.isBlank()
                            || name.isBlank()
                            || email.isBlank()
                            || course.isBlank()) {

                        throw new IllegalArgumentException(
                                "Existem campos obrigatórios vazios."
                        );
                    }

                    if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                        throw new IllegalArgumentException(
                                "O formato do email é inválido."
                        );
                    }

                    int academicYear = Integer.parseInt(
                            record.get("academicYear")
                    );

                    int schoolYear = Integer.parseInt(
                            record.get("schoolYear")
                    );

                    int semester = Integer.parseInt(
                            record.get("semester")
                    );

                    String gradeValue = record.get("grade");

                    Integer grade = gradeValue.isBlank()
                            ? null
                            : Integer.parseInt(gradeValue);

                    // Valida os dados académicos.
                    if (academicYear < 1) {
                        throw new IllegalArgumentException(
                                "O ano académico deve ser superior a zero."
                        );
                    }

                    if (schoolYear < 2000) {
                        throw new IllegalArgumentException(
                                "O ano letivo é inválido."
                        );
                    }

                    if (semester < 1 || semester > 2) {
                        throw new IllegalArgumentException(
                                "O semestre deve ser 1 ou 2."
                        );
                    }

                    if (grade != null && (grade < 0 || grade > 20)) {
                        throw new IllegalArgumentException(
                                "A nota deve estar entre 0 e 20."
                        );
                    }

                    // Procura o estudante pelos dois identificadores.
                    Optional<Student> byNumber =
                            studentRepository.findByStudentNumberIgnoreCase(
                                    studentNumber
                            );

                    Optional<Student> byEmail =
                            studentRepository.findByEmailIgnoreCase(email);

                    Student student;

                    // Os dois identificadores têm de pertencer
                    // ao mesmo estudante.
                    if (byNumber.isPresent() && byEmail.isPresent()) {

                        if (!byNumber.get().getId().equals(
                                byEmail.get().getId())) {

                            throw new IllegalArgumentException(
                                    "O número e o email pertencem a estudantes diferentes."
                            );
                        }

                        student = byNumber.get();
                        studentsAlreadyExisted++;

                    } else if (byNumber.isPresent() || byEmail.isPresent()) {

                        throw new IllegalArgumentException(
                                "O número de estudante e o email não correspondem ao mesmo registo."
                        );

                    } else {

                        // Cria um novo estudante se não existir nenhum
                        // dos dois identificadores.
                        student = studentService.createStudent(
                                new Student(
                                        studentNumber,
                                        name,
                                        email,
                                        course,
                                        academicYear
                                )
                        );

                        studentsCreated++;
                    }

                    // Determina o estado através da nota.
                    EnrollmentStatus status;

                    if (grade == null) {
                        status = EnrollmentStatus.EM_CURSO;
                    } else if (grade >= 10) {
                        status = EnrollmentStatus.APROVADO;
                    } else {
                        status = EnrollmentStatus.REPROVADO;
                    }

                    // Reutiliza a lógica existente de inscrições.
                    enrollmentService.createEnrollment(
                            student.getId(),
                            new EnrollmentRequest(
                                    courseUnit.getId(),
                                    schoolYear,
                                    semester,
                                    grade,
                                    status
                            )
                    );

                    enrollmentsImported++;

                } catch (NumberFormatException e) {

                    errors.add(new CsvImportError(
                            line,
                            "Um dos campos numéricos contém um valor inválido."
                    ));

                } catch (IllegalArgumentException e) {

                    errors.add(new CsvImportError(
                            line,
                            e.getMessage()
                    ));

                } catch (ResponseStatusException e) {

                    errors.add(new CsvImportError(
                            line,
                            e.getReason() != null
                                    ? e.getReason()
                                    : "Não foi possível importar esta linha."
                    ));
                }
            }

        } catch (IOException e) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Não foi possível ler o ficheiro CSV."
            );
        }

        return new CsvImportResponse(
                totalRows,
                studentsCreated,
                studentsAlreadyExisted,
                enrollmentsImported,
                errors
        );
    }
}
