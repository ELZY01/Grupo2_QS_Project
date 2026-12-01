package com.studymatch.security;

import com.jayway.jsonpath.JsonPath;
import com.studymatch.model.Competency;
import com.studymatch.repository.CompetencyRepository;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Desempenho do separador "Projetos" (o ecrã do aluno pede-o a cada 20 s): conta as consultas SQL
 * de um pedido com o backend completo (H2), para não voltar a fazer uma série de consultas por colega.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StudentProjectsQueryCountTest {

    /** Números de estudante próprios ("q…"), para não colidir com os outros testes na mesma H2. */
    private static final AtomicInteger SEQ = new AtomicInteger(900);

    /**
     * Limites de consultas para 2 projetos com 3 grupos de 4 alunos (12 colegas).
     * Antes da correção eram 158 em cada pedido, também na verificação a cada 20 s.
     */
    private static final long MAX_QUERIES = 110;
    private static final long MAX_UNREAD_QUERIES = 25;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CompetencyRepository competencies;

    @Autowired
    private EntityManagerFactory emf;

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
    void theProjectsOfAStudentTakeAFixedNumberOfQueriesPerProject() throws Exception {
        List<Registered> s = enrolledStudents(12);
        for (String name : List.of("Projeto A", "Projeto B")) {
            String base = "/api/teacher/course-units/" + unit + "/group-contexts";
            String created = mvc.perform(json(auth(post(base), teacher),
                            "{\"name\":\"" + name + "\",\"studentIds\":" + ids(s) + ",\"groupSize\":4}"))
                    .andReturn().getResponse().getContentAsString();
            int context = JsonPath.read(created, "$.id");
            for (int g = 0; g < 3; g++) {
                mvc.perform(json(auth(post(base + "/" + context + "/groups"), teacher),
                        "{\"studentIds\":" + ids(s.subList(4 * g, 4 * g + 4)) + "}")).andExpect(status().isCreated());
            }
        }
        Registered ana = s.get(0);
        String url = "/api/students/" + ana.id() + "/projects";

        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.setStatisticsEnabled(true);
        try {
            stats.clear();
            String full = mvc.perform(auth(get(url), ana.token()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.courseUnits[*].projects[*].group.members[*]", hasSize(8)))
                    .andReturn().getResponse().getContentAsString();
            long fullQueries = stats.getPrepareStatementCount();

            // A verificação a cada 20 s: só os contadores, os mesmos da lista completa.
            stats.clear();
            mvc.perform(auth(get(url + "/unread"), ana.token()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.unreadCount").value((Integer) JsonPath.read(full, "$.unreadCount")))
                    .andExpect(jsonPath("$.unreadMessages").value((Integer) JsonPath.read(full, "$.unreadMessages")));
            long unreadQueries = stats.getPrepareStatementCount();

            System.out.printf("Projetos: %d consultas (lista) e %d (contadores)%n", fullQueries, unreadQueries);
            assertTrue(fullQueries <= MAX_QUERIES, "A lista de projetos fez " + fullQueries + " consultas SQL");
            assertTrue(unreadQueries <= MAX_UNREAD_QUERIES, "Os contadores fizeram " + unreadQueries + " consultas SQL");
        } finally {
            stats.setStatisticsEnabled(false);
        }
        // Outro aluno não vê os contadores da Ana.
        mvc.perform(auth(get(url + "/unread"), s.get(1).token())).andExpect(status().isForbidden());
    }

    // --- Ajudas -----------------------------------------------------------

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
                        {"studentNumber":"q%d","name":"Aluno Q%d","email":"projetos%d@ulusofona.pt",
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
