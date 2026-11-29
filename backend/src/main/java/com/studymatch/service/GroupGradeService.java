package com.studymatch.service;

import com.studymatch.model.GroupContext;
import com.studymatch.model.GroupMember;
import com.studymatch.model.ProjectGrade;
import com.studymatch.model.Student;
import com.studymatch.model.StudentGroup;
import com.studymatch.repository.CourseUnitRepository;
import com.studymatch.repository.CourseUnitTeacherRepository;
import com.studymatch.repository.GroupContextRepository;
import com.studymatch.repository.GroupMemberRepository;
import com.studymatch.repository.ProjectGradeRepository;
import com.studymatch.repository.StudentGroupRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Notas do trabalho de grupo (Issue #26). Depois da data de entrega (ou de o docente terminar o
 * projeto), cada grupo mostra "Avaliação pendente" ao docente, que lança a nota de cada aluno (0 a 20).
 * A partir de 9,5 o aluno fica aprovado ({@link ProjectGrade#PASS}).
 */
@Service
public class GroupGradeService {

    private final CourseUnitRepository courseUnits;
    private final CourseUnitTeacherRepository teachers;
    private final GroupContextRepository contexts;
    private final StudentGroupRepository groups;
    private final GroupMemberRepository members;
    private final ProjectGradeRepository grades;
    private final PeerEvaluationService evaluations;

    public GroupGradeService(CourseUnitRepository courseUnits, CourseUnitTeacherRepository teachers,
                             GroupContextRepository contexts, StudentGroupRepository groups,
                             GroupMemberRepository members, ProjectGradeRepository grades,
                             PeerEvaluationService evaluations) {
        this.courseUnits = courseUnits;
        this.teachers = teachers;
        this.contexts = contexts;
        this.groups = groups;
        this.members = members;
        this.grades = grades;
        this.evaluations = evaluations;
    }

    /**
     * Um aluno na avaliação do docente.
     *
     * @param evaluated se já avaliou todos os colegas
     * @param grade     nota de 0 a 20, ou {@code null} se ainda não foi lançada
     * @param passed    aprovado (9,5 ou mais), ou {@code null} sem nota
     */
    public record StudentGrade(Long studentId, String studentNumber, String name, boolean evaluated, Double grade,
                               Boolean passed) {
    }

    /**
     * Um grupo na avaliação do docente.
     *
     * @param open    se já se pode avaliar (data de entrega passada ou projeto terminado)
     * @param pending se falta lançar a nota de algum aluno
     */
    public record GroupGrades(Long groupId, int number, boolean open, boolean pending, List<StudentGrade> students) {
    }

    /** Uma nota a lançar: {@code grade = null} apaga a nota desse aluno. */
    public record GradeInput(Long studentId, Double grade) {
    }

    /** Os grupos da geração mais recente do trabalho, com as notas de cada aluno. */
    @Transactional(readOnly = true)
    public List<GroupGrades> grades(Long teacherId, Long courseUnitId, Long contextId) {
        GroupContext context = findContext(teacherId, courseUnitId, contextId);
        boolean open = context.evaluationOpen(LocalDate.now());
        List<GroupGrades> result = new ArrayList<>();
        for (StudentGroup group : currentGroups(context.getId())) {
            result.add(view(group, open));
        }
        return result;
    }

    /**
     * Lança, muda ou apaga as notas dos alunos de um grupo.
     * Conta como novidade para os alunos (notificação em "Projetos").
     *
     * @throws ResponseStatusException 409 antes da data de entrega (e com o projeto por terminar);
     *                                 400 se a nota não está entre 0 e 20 ou o aluno não é do grupo
     */
    @Transactional
    public GroupGrades setGrades(Long teacherId, Long courseUnitId, Long contextId, Long groupId,
                                 List<GradeInput> inputs) {
        GroupContext context = findContext(teacherId, courseUnitId, contextId);
        StudentGroup group = currentGroups(contextId).stream()
                .filter(g -> g.getId().equals(groupId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Grupo não encontrado neste trabalho."));
        if (!context.evaluationOpen(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Só podes lançar as notas depois da data de entrega ou de terminar o projeto.");
        }
        if (inputs == null || inputs.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica as notas dos alunos.");
        }
        Set<Long> memberIds = new HashSet<>();
        for (GroupMember member : members.findByGroup_IdOrderByStudent_StudentNumberAsc(groupId)) {
            memberIds.add(member.getStudent().getId());
        }
        Map<Long, ProjectGrade> existing = new HashMap<>();
        for (ProjectGrade grade : grades.findByGroupId(groupId)) {
            existing.put(grade.getStudentId(), grade);
        }
        for (GradeInput input : inputs) {
            if (input == null || input.studentId() == null || !memberIds.contains(input.studentId())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Só podes dar nota aos alunos deste grupo.");
            }
            Double value = input.grade();
            if (value != null && (value.isNaN() || value < ProjectGrade.MIN || value > ProjectGrade.MAX)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A nota tem de estar entre 0 e 20.");
            }
        }
        for (GradeInput input : inputs) {
            ProjectGrade current = existing.get(input.studentId());
            if (input.grade() == null) {
                if (current != null) {
                    grades.delete(current);
                }
                continue;
            }
            double rounded = Math.round(input.grade() * 10) / 10.0;
            if (current == null) {
                grades.save(new ProjectGrade(groupId, input.studentId(), rounded));
            } else {
                current.setGrade(rounded);
                grades.save(current);
            }
        }
        grades.flush();
        context.touch();
        contexts.save(context);
        return view(group, true);
    }

    /** Nota de um aluno num grupo, ou {@code null}. */
    @Transactional(readOnly = true)
    public Double gradeOf(Long groupId, Long studentId) {
        return grades.findByGroupIdAndStudentId(groupId, studentId).map(ProjectGrade::getGrade).orElse(null);
    }

    private GroupGrades view(StudentGroup group, boolean open) {
        List<Student> students = members.findByGroup_IdOrderByStudent_StudentNumberAsc(group.getId()).stream()
                .map(GroupMember::getStudent)
                .toList();
        Map<Long, Double> byStudent = new HashMap<>();
        for (ProjectGrade grade : grades.findByGroupId(group.getId())) {
            byStudent.put(grade.getStudentId(), grade.getGrade());
        }
        int colleagues = students.size() - 1;
        List<StudentGrade> views = students.stream()
                .map(student -> {
                    Double grade = byStudent.get(student.getId());
                    return new StudentGrade(student.getId(), student.getStudentNumber(), student.getName(),
                            evaluations.done(group.getId(), student.getId(), colleagues), grade,
                            grade == null ? null : ProjectGrade.passed(grade));
                })
                .toList();
        boolean pending = views.stream().anyMatch(v -> v.grade() == null);
        return new GroupGrades(group.getId(), group.getGroupNumber(), open, pending, views);
    }

    private List<StudentGroup> currentGroups(Long contextId) {
        List<StudentGroup> all = groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(contextId);
        if (all.isEmpty()) {
            return List.of();
        }
        Integer latest = all.get(0).getGenerationNumber();
        return all.stream().filter(g -> g.getGenerationNumber().equals(latest)).toList();
    }

    private GroupContext findContext(Long teacherId, Long courseUnitId, Long contextId) {
        if (!courseUnits.existsById(courseUnitId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unidade curricular não encontrada.");
        }
        if (!teachers.existsByCourseUnitIdAndTeacherId(courseUnitId, teacherId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Só podes lançar notas nas tuas unidades curriculares.");
        }
        return contexts.findByIdAndCourseUnitId(contextId, courseUnitId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Trabalho não encontrado nesta UC."));
    }
}
