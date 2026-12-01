package com.studymatch.security;

import com.jayway.jsonpath.JsonPath;
import com.studymatch.model.Competency;
import com.studymatch.model.CourseUnit;
import com.studymatch.model.CourseUnitCompetency;
import com.studymatch.repository.CompetencyRepository;
import com.studymatch.repository.CourseUnitCompetencyRepository;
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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Avaliação entre pares com o backend completo (H2), Issue #26: abre quando o docente termina
 * o projeto, cada aluno avalia os colegas em cada área e a média sobe ou desce o nível do perfil.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PeerEvaluationFlowTest {

    /** Números de estudante próprios ("p…"), para não colidir com os outros testes na mesma H2. */
    private static final AtomicInteger SEQ = new AtomicInteger(600);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CompetencyRepository competencies;

    @Autowired
    private CourseUnitRepository courseUnits;

    @Autowired
    private CourseUnitCompetencyRepository weights;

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
    void theEvaluationOpensWhenTheTeacherFinishesAndChangesTheLevelsOfTheProfile() throws Exception {
        List<Registered> s = enrolledStudents(3);
        Registered ana = s.get(0);
        Registered rui = s.get(1);
        Registered eva = s.get(2);
        giveAProfile(ana);
        String base = "/api/teacher/course-units/" + unit + "/group-contexts";
        String created = mvc.perform(json(auth(post(base), teacher),
                        "{\"name\":\"Projeto avaliado\",\"studentIds\":" + ids(s) + "}"))
                .andReturn().getResponse().getContentAsString();
        int context = JsonPath.read(created, "$.id");
        mvc.perform(json(auth(put(base + "/" + context), teacher),
                "{\"name\":\"Projeto avaliado\",\"dueDate\":\"2099-01-01\",\"groupSize\":3}"));
        String groups = mvc.perform(json(auth(post(base + "/" + context + "/groups"), teacher),
                        "{\"studentIds\":" + ids(s) + "}"))
                .andReturn().getResponse().getContentAsString();
        int group = JsonPath.read(groups, "$.groups[0].id");
        String url = "/api/evaluations/groups/" + group;

        // Antes de terminar (e com a entrega em 2099): fechada.
        mvc.perform(auth(get(url), ana.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(false))
                .andExpect(jsonPath("$.colleagues", hasSize(2)))
                .andExpect(jsonPath("$.areas", hasSize(4)));
        mvc.perform(json(auth(put(url), ana.token()), all(rui, eva, 3)))
                .andExpect(status().isConflict());

        // A docente termina o projeto: a avaliação abre e o projeto fica com novidades.
        mvc.perform(auth(post(base + "/" + context + "/finish"), teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.finishedAt").isNotEmpty());
        mvc.perform(auth(get(url), ana.token())).andExpect(jsonPath("$.open").value(true));
        String projects = mvc.perform(auth(get("/api/students/" + ana.id() + "/projects"), ana.token()))
                .andReturn().getResponse().getContentAsString();
        String project = "$.courseUnits[*].projects[?(@.contextId == " + context + ")]";
        assertEquals(List.of(true), JsonPath.read(projects, project + ".evaluationOpen"));
        assertEquals(List.of(false), JsonPath.read(projects, project + ".evaluationDone"));

        // Validações: falta um colega, nota 6, alguém de fora, a própria Ana.
        mvc.perform(json(auth(put(url), rui.token()), "{\"evaluations\":[" + scores(ana, 3) + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("Avalia todos os colegas do grupo."));
        mvc.perform(json(auth(put(url), rui.token()), all(ana, eva, 6)))
                .andExpect(status().isBadRequest());
        mvc.perform(json(auth(put(url), rui.token()), all(ana, rui, 3)))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("Só podes avaliar os colegas do teu grupo."));
        mvc.perform(json(auth(put(url), rui.token()), "{}")).andExpect(status().isBadRequest());

        // O Rui e a Eva dão à Ana 5 em Programação e 1 em Organização.
        String anaGets = "{\"studentId\":" + ana.id() + ",\"scores\":{\"ORG\":1,\"TEMPO\":3,\"PROG\":5,\"EQUIPA\":3}}";
        mvc.perform(json(auth(put(url), rui.token()), "{\"evaluations\":[" + anaGets + "," + scores(eva, 4) + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.done").value(true));
        mvc.perform(json(auth(put(url), eva.token()), "{\"evaluations\":[" + anaGets + "," + scores(rui, 4) + "]}"))
                .andExpect(status().isOk());
        // Pode mudar enquanto está aberta (atualiza, não duplica).
        mvc.perform(json(auth(put(url), eva.token()), "{\"evaluations\":[" + anaGets + "," + scores(rui, 2) + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.colleagues[?(@.id == " + rui.id() + ")].scores.ORG").value(2));
        mvc.perform(auth(get(url), ana.token())).andExpect(jsonPath("$.evaluatorsOfMe").value(2));

        // O perfil da Ana: Programação sobe e Organização desce, com a média e o nº de colegas.
        String profile = mvc.perform(auth(get("/api/students/" + ana.id() + "/profile"), ana.token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        double progBefore = number(profile, "PROG", "levelBeforePeers");
        double progAfter = number(profile, "PROG", "level");
        double orgBefore = number(profile, "ORG", "levelBeforePeers");
        double orgAfter = number(profile, "ORG", "level");
        assertEquals(5.0, number(profile, "PROG", "peerLevel"));
        assertEquals(2.0, number(profile, "PROG", "peerEvaluators"));
        assertEquals(0.8 * progBefore + 0.2 * 5, progAfter, 1e-9);
        assertTrue(progAfter > progBefore);
        assertEquals(0.8 * orgBefore + 0.2 * 1, orgAfter, 1e-9);
        assertTrue(orgAfter < orgBefore);

        // A docente volta a abrir o projeto: a avaliação fecha.
        mvc.perform(auth(delete(base + "/" + context + "/finish"), teacher))
                .andExpect(jsonPath("$.finishedAt").doesNotExist());
        mvc.perform(auth(get(url), ana.token())).andExpect(jsonPath("$.open").value(false));
    }

    @Test
    void onlyStudentsOfTheGroupCanEvaluate() throws Exception {
        List<Registered> s = enrolledStudents(3);
        Registered outsider = register();
        String base = "/api/teacher/course-units/" + unit + "/group-contexts";
        String created = mvc.perform(json(auth(post(base), teacher),
                        "{\"name\":\"Projeto fechado\",\"studentIds\":" + ids(s) + ",\"groupSize\":3}"))
                .andReturn().getResponse().getContentAsString();
        int context = JsonPath.read(created, "$.id");
        String groups = mvc.perform(json(auth(post(base + "/" + context + "/groups"), teacher),
                        "{\"studentIds\":" + ids(s) + "}"))
                .andReturn().getResponse().getContentAsString();
        int group = JsonPath.read(groups, "$.groups[0].id");

        mvc.perform(auth(get("/api/evaluations/groups/" + group), outsider.token())).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/evaluations/groups/" + group), teacher)).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/evaluations/groups/999999"), outsider.token())).andExpect(status().isNotFound());
        mvc.perform(auth(post(base + "/" + context + "/finish"), outsider.token())).andExpect(status().isForbidden());
    }

    @Test
    void onlyTheGroupOfTheLatestGenerationCanBeEvaluated() throws Exception {
        List<Registered> s = enrolledStudents(3);
        Registered ana = s.get(0);
        String base = "/api/teacher/course-units/" + unit + "/group-contexts";
        String created = mvc.perform(json(auth(post(base), teacher),
                        "{\"name\":\"Projeto refeito\",\"studentIds\":" + ids(s) + ",\"groupSize\":3}"))
                .andReturn().getResponse().getContentAsString();
        int context = JsonPath.read(created, "$.id");
        String manual = mvc.perform(json(auth(post(base + "/" + context + "/groups"), teacher),
                        "{\"studentIds\":" + ids(s) + "}"))
                .andReturn().getResponse().getContentAsString();
        int oldGroup = JsonPath.read(manual, "$.groups[0].id");

        // A docente gera os grupos outra vez (nova geração) e termina o projeto.
        String generated = mvc.perform(auth(post(base + "/" + context + "/generate"), teacher))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        int newGroup = JsonPath.read(generated, "$.groups[0].id");
        mvc.perform(auth(post(base + "/" + context + "/finish"), teacher)).andExpect(status().isOk());

        String old = "/api/evaluations/groups/" + oldGroup;
        mvc.perform(auth(get(old), ana.token()))
                .andExpect(status().isConflict())
                .andExpect(status().reason("O docente refez os grupos deste projeto: avalia os colegas do teu grupo atual."));
        mvc.perform(json(auth(put(old), ana.token()), all(s.get(1), s.get(2), 3)))
                .andExpect(status().isConflict());
        mvc.perform(auth(get("/api/evaluations/groups/" + newGroup), ana.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.open").value(true));
    }

    // --- Ajudas -----------------------------------------------------------

    /** Uma nota em cada área para a Ana, para o perfil ter dados (uma UC com peso em todas as áreas). */
    private void giveAProfile(Registered student) throws Exception {
        CourseUnit uc = courseUnits.findByCode("PEER-UC")
                .orElseGet(() -> {
                    CourseUnit saved = courseUnits.save(new CourseUnit("PEER-UC", "UC da avaliação", 6, 1, 1));
                    for (Competency competency : competencies.findAllByOrderByIdAsc()) {
                        weights.save(new CourseUnitCompetency(saved, competency, 1.0));
                    }
                    return saved;
                });
        mvc.perform(json(auth(post("/api/students/" + student.id() + "/enrollments"), admin),
                        "{\"courseUnitId\":" + uc.getId() + ",\"schoolYear\":2025,\"semester\":1,"
                                + "\"status\":\"APROVADO\",\"grade\":14}"))
                .andExpect(status().isCreated());
    }

    private static double number(String profile, String code, String field) {
        List<Number> values = JsonPath.read(profile, "$.competencies[?(@.code == '" + code + "')]." + field);
        return values.get(0).doubleValue();
    }

    private static String scores(Registered student, int score) {
        return "{\"studentId\":" + student.id() + ",\"scores\":{\"ORG\":" + score + ",\"TEMPO\":" + score
                + ",\"PROG\":" + score + ",\"EQUIPA\":" + score + "}}";
    }

    private static String all(Registered a, Registered b, int score) {
        return "{\"evaluations\":[" + scores(a, score) + "," + scores(b, score) + "]}";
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
                        {"studentNumber":"p%d","name":"Aluno P%d","email":"pares%d@ulusofona.pt",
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
