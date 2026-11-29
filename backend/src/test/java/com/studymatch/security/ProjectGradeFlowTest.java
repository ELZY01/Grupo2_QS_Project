package com.studymatch.security;

import com.jayway.jsonpath.JsonPath;
import com.studymatch.model.Competency;
import com.studymatch.repository.CompetencyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Notas do trabalho de grupo com o backend completo (H2), Issue #26: o docente lança a nota de
 * cada aluno depois da data de entrega; a partir de 9,5 fica aprovado; o aluno vê-a depois de
 * avaliar os colegas.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProjectGradeFlowTest {

    /** Números de estudante próprios ("n…"), para não colidir com os outros testes na mesma H2. */
    private static final AtomicInteger SEQ = new AtomicInteger(900);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CompetencyRepository competencies;

    private String admin;
    private String teacher;
    private int unit;

    private record Registered(int id, String token) {
    }

    @BeforeEach
    void setUp() throws Exception {
        if (competencies.count() == 0) {
            competencies.saveAll(List.of(
                    new Competency("ORG", "Organização", "", true),
                    new Competency("TEMPO", "Gestão do tempo", "", true),
                    new Competency("PROG", "Programação", "", true),
                    new Competency("EQUIPA", "Trabalho em equipa", "", true)));
        }
        admin = login("admin", "studymatch");
        teacher = login("docente", "docente123");
        unit = testCourseUnitId();
    }

    @Test
    void theTeacherGradesEachStudentAfterTheDueDateAndTheStudentSeesItAfterEvaluating() throws Exception {
        List<Registered> s = enrolledStudents(2);
        Registered ana = s.get(0);
        Registered rui = s.get(1);
        String base = "/api/teacher/course-units/" + unit + "/group-contexts";
        String created = mvc.perform(json(auth(post(base), teacher),
                        "{\"name\":\"Projeto com nota\",\"studentIds\":" + ids(s) + ",\"groupSize\":2}"))
                .andReturn().getResponse().getContentAsString();
        int context = JsonPath.read(created, "$.id");
        mvc.perform(json(auth(put(base + "/" + context), teacher),
                "{\"name\":\"Projeto com nota\",\"dueDate\":\"2099-01-01\",\"groupSize\":2}"));
        String groups = mvc.perform(json(auth(post(base + "/" + context + "/groups"), teacher),
                        "{\"studentIds\":" + ids(s) + "}"))
                .andReturn().getResponse().getContentAsString();
        int group = JsonPath.read(groups, "$.groups[0].id");
        String grades = base + "/" + context + "/grades";
        String put = base + "/" + context + "/groups/" + group + "/grades";

        // Antes da data de entrega: ainda não se avalia.
        mvc.perform(auth(get(grades), teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].open").value(false))
                .andExpect(jsonPath("$[0].pending").value(true));
        mvc.perform(json(auth(put(put), teacher), grade(ana, 15.0))).andExpect(status().isConflict());

        // A docente termina o projeto: "Avaliação pendente" até lançar as notas.
        mvc.perform(auth(post(base + "/" + context + "/finish"), teacher)).andExpect(status().isOk());
        mvc.perform(auth(get(grades), teacher))
                .andExpect(jsonPath("$[0].open").value(true))
                .andExpect(jsonPath("$[0].students[0].grade").doesNotExist());

        // Notas erradas.
        mvc.perform(json(auth(put(put), teacher), grade(ana, 20.5))).andExpect(status().isBadRequest());
        mvc.perform(json(auth(put(put), teacher), "{\"grades\":[{\"studentId\":999999,\"grade\":10}]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(auth(put(put), teacher), "{\"grades\":[]}")).andExpect(status().isBadRequest());

        // Ana 15,46 → 15,5 (aprovada); Rui 9,4 (reprovado); 9,5 já aprova.
        mvc.perform(json(auth(put(put), teacher), "{\"grades\":[{\"studentId\":" + ana.id() + ",\"grade\":15.46},"
                        + "{\"studentId\":" + rui.id() + ",\"grade\":9.4}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pending").value(false))
                .andExpect(jsonPath("$.students[?(@.studentId == " + ana.id() + ")].grade").value(15.5))
                .andExpect(jsonPath("$.students[?(@.studentId == " + ana.id() + ")].passed").value(true))
                .andExpect(jsonPath("$.students[?(@.studentId == " + rui.id() + ")].passed").value(false));
        mvc.perform(json(auth(put(put), teacher), grade(rui, 9.5)))
                .andExpect(jsonPath("$.students[?(@.studentId == " + rui.id() + ")].passed").value(true));

        // A Ana ainda não avaliou o Rui: a nota não aparece.
        String project = "$.courseUnits[*].projects[?(@.contextId == " + context + ")]";
        String before = mvc.perform(auth(get("/api/students/" + ana.id() + "/projects"), ana.token()))
                .andReturn().getResponse().getContentAsString();
        assertEquals(Collections.singletonList(null), JsonPath.read(before, project + ".grade"));
        assertEquals(List.of(false), JsonPath.read(before, project + ".evaluationDone"));

        mvc.perform(json(auth(put("/api/evaluations/groups/" + group), ana.token()),
                        "{\"evaluations\":[{\"studentId\":" + rui.id()
                                + ",\"scores\":{\"ORG\":4,\"TEMPO\":4,\"PROG\":4,\"EQUIPA\":4}}]}"))
                .andExpect(status().isOk());
        String after = mvc.perform(auth(get("/api/students/" + ana.id() + "/projects"), ana.token()))
                .andReturn().getResponse().getContentAsString();
        assertEquals(List.of(15.5), JsonPath.read(after, project + ".grade"));
        assertEquals(List.of(true), JsonPath.read(after, project + ".passed"));
        mvc.perform(auth(get(grades), teacher))
                .andExpect(jsonPath("$[0].students[?(@.studentId == " + ana.id() + ")].evaluated").value(true))
                .andExpect(jsonPath("$[0].students[?(@.studentId == " + rui.id() + ")].evaluated").value(false));

        // Apagar a nota do Rui volta a deixar a avaliação pendente.
        mvc.perform(json(auth(put(put), teacher), "{\"grades\":[{\"studentId\":" + rui.id() + ",\"grade\":null}]}"))
                .andExpect(jsonPath("$.pending").value(true));

        // Só o docente da UC; trabalho e grupo que não existem.
        mvc.perform(auth(get(grades), ana.token())).andExpect(status().isForbidden());
        mvc.perform(auth(get(base + "/999999/grades"), teacher)).andExpect(status().isNotFound());
        mvc.perform(json(auth(put(base + "/" + context + "/groups/999999/grades"), teacher), grade(ana, 10.0)))
                .andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/teacher/course-units/999999/group-contexts/" + context + "/grades"), teacher))
                .andExpect(status().isNotFound());
    }

    // --- Ajudas -----------------------------------------------------------

    private static String grade(Registered student, double value) {
        return "{\"grades\":[{\"studentId\":" + student.id() + ",\"grade\":" + value + "}]}";
    }

    private static List<Integer> ids(List<Registered> students) {
        return students.stream().map(Registered::id).toList();
    }

    private List<Registered> enrolledStudents(int n) throws Exception {
        List<Registered> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Registered student = register();
            mvc.perform(json(auth(post("/api/admin/course-units/" + unit + "/students"), admin),
                    "{\"id\":" + student.id() + "}")).andExpect(status().isOk());
            list.add(student);
        }
        return list;
    }

    private Registered register() throws Exception {
        int n = SEQ.incrementAndGet();
        String body = mvc.perform(json(post("/api/auth/register"), """
                        {"studentNumber":"n%d","name":"Aluno N%d","email":"nota%d@ulusofona.pt",
                         "course":"LEI","academicYear":3,"password":"segredo123"}
                        """.formatted(n, n, n)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Registered(JsonPath.read(body, "$.studentId"), JsonPath.read(body, "$.token"));
    }

    private int testCourseUnitId() throws Exception {
        String body = mvc.perform(auth(get("/api/course-units"), admin))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(body, "$[?(@.code == 'QS-TESTE')].id");
        return ids.get(0);
    }

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(json(post("/api/auth/login"),
                        "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private static MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
