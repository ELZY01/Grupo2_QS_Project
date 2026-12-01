package com.studymatch.security;

import com.jayway.jsonpath.JsonPath;
import com.studymatch.model.CourseUnit;
import com.studymatch.repository.CourseUnitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Histórico académico com o backend completo (H2): o admin apaga uma inscrição registada
 * por engano, e cada UC só aceita inscrições no semestre do plano de estudos.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class EnrollmentDeletionFlowTest {

    /** Números de estudante próprios ("h…"), para não colidir com os outros testes na mesma H2. */
    private static final AtomicInteger SEQ = new AtomicInteger(300);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CourseUnitRepository courseUnits;

    private String admin;
    private long firstSemesterUnit;
    private long secondSemesterUnit;

    private record Registered(int id, String token) {
    }

    @BeforeEach
    void setUp() throws Exception {
        admin = login("admin", "studymatch");
        firstSemesterUnit = unit("HIST-S1", "Algoritmia (teste)", 1);
        secondSemesterUnit = unit("HIST-S2", "Bases de Dados (teste)", 2);
    }

    @Test
    void theAdminDeletesAnAttemptAndTheOtherAttemptsAreRenumbered() throws Exception {
        Registered ana = register();
        String url = "/api/students/" + ana.id() + "/enrollments";
        int first = enroll(ana.id(), 2023, "REPROVADO", 6);
        int second = enroll(ana.id(), 2024, "REPROVADO", 8);
        int third = enroll(ana.id(), 2025, "APROVADO", 14);

        // A 2.ª tentativa foi registada por engano.
        mvc.perform(auth(delete(url + "/" + second), admin)).andExpect(status().isNoContent());

        String body = mvc.perform(auth(get(url), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andReturn().getResponse().getContentAsString();
        assertEquals(List.of(first, third), JsonPath.read(body, "$[*].id"));
        // A de 2025 passa de 3.ª para 2.ª tentativa.
        assertEquals(List.of(1, 2), JsonPath.read(body, "$[*].attemptNumber"));

        // Apagar outra vez a mesma inscrição já não encontra nada.
        mvc.perform(auth(delete(url + "/" + second), admin))
                .andExpect(status().isNotFound())
                .andExpect(status().reason("Inscrição não encontrada neste estudante."));
    }

    @Test
    void deletingTheFirstOfThreeAttemptsRenumbersTheOthersWithoutBreakingTheUniqueKey() throws Exception {
        Registered ana = register();
        String url = "/api/students/" + ana.id() + "/enrollments";
        int first = enroll(ana.id(), 2023, "REPROVADO", 6);
        int second = enroll(ana.id(), 2024, "REPROVADO", 8);
        int third = enroll(ana.id(), 2025, "APROVADO", 14);

        // As duas que ficam mudam de número (2 → 1 e 3 → 2): a UK (aluno, UC, tentativa) não pode falhar.
        mvc.perform(auth(delete(url + "/" + first), admin)).andExpect(status().isNoContent());

        String body = mvc.perform(auth(get(url), admin))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals(List.of(second, third), JsonPath.read(body, "$[*].id"));
        assertEquals(List.of(1, 2), JsonPath.read(body, "$[*].attemptNumber"));
    }

    @Test
    void anEnrollmentOfAnotherStudentCannotBeDeletedThroughThisStudent() throws Exception {
        Registered ana = register();
        Registered rui = register();
        int ruiEnrollment = enroll(rui.id(), 2025, "APROVADO", 15);

        mvc.perform(auth(delete("/api/students/" + ana.id() + "/enrollments/" + ruiEnrollment), admin))
                .andExpect(status().isNotFound());
        mvc.perform(auth(get("/api/students/" + rui.id() + "/enrollments"), admin))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void onlyTheAdminCanDeleteEnrollments() throws Exception {
        Registered ana = register();
        int enrollment = enroll(ana.id(), 2025, "APROVADO", 12);
        String url = "/api/students/" + ana.id() + "/enrollments/" + enrollment;

        // Nem o próprio aluno nem o docente apagam notas.
        mvc.perform(auth(delete(url), ana.token())).andExpect(status().isForbidden());
        mvc.perform(auth(delete(url), login("docente", "docente123"))).andExpect(status().isForbidden());
        mvc.perform(delete(url)).andExpect(status().isUnauthorized());

        mvc.perform(auth(get("/api/students/" + ana.id() + "/enrollments"), ana.token()))
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void aCourseUnitOnlyAcceptsEnrollmentsInItsSemester() throws Exception {
        Registered ana = register();
        String url = "/api/students/" + ana.id() + "/enrollments";

        mvc.perform(json(auth(post(url), admin), body(firstSemesterUnit, 2025, 2, "APROVADO", 12)))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("Algoritmia (teste) é do 1.º semestre, não do 2.º."));
        mvc.perform(json(auth(post(url), admin), body(secondSemesterUnit, 2025, 1, "APROVADO", 12)))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("Bases de Dados (teste) é do 2.º semestre, não do 1.º."));

        mvc.perform(json(auth(post(url), admin), body(secondSemesterUnit, 2025, 2, "APROVADO", 12)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.semester").value(2));
    }

    // --- Ajudas -----------------------------------------------------------

    private long unit(String code, String name, int semester) {
        return courseUnits.findByCode(code)
                .orElseGet(() -> courseUnits.save(new CourseUnit(code, name, 6, 1, semester)))
                .getId();
    }

    private int enroll(int studentId, int schoolYear, String status, int grade) throws Exception {
        String created = mvc.perform(json(auth(post("/api/students/" + studentId + "/enrollments"), admin),
                        body(firstSemesterUnit, schoolYear, 1, status, grade)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(created, "$.id");
    }

    private static String body(long courseUnitId, int schoolYear, int semester, String status, int grade) {
        return """
                {"courseUnitId":%d,"schoolYear":%d,"semester":%d,"status":"%s","grade":%d}
                """.formatted(courseUnitId, schoolYear, semester, status, grade);
    }

    private Registered register() throws Exception {
        int n = SEQ.incrementAndGet();
        String body = mvc.perform(json(post("/api/auth/register"), """
                        {"studentNumber":"h%d","name":"Aluno H%d","email":"historico%d@ulusofona.pt",
                         "course":"LEI","academicYear":1,"password":"segredo123"}
                        """.formatted(n, n, n)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return new Registered(JsonPath.read(body, "$.studentId"), JsonPath.read(body, "$.token"));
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
