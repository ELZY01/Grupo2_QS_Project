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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Separador "Trabalho" (#106, R5) e "O meu grupo" (#137) com o backend completo (H2):
 * o docente guarda a informação do trabalho e escolhe quantos alunos quer por grupo,
 * e cada aluno vê o seu grupo e o enunciado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkAndStudentGroupFlowTest {

    /** Números de estudante próprios ("w…"), para não colidir com os outros testes na mesma H2. */
    private static final AtomicInteger SEQ = new AtomicInteger(500);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CompetencyRepository competencies;

    private String admin;
    private String teacher;
    private int unit;
    private String base;

    /** Aluno registado: o ID e o token da sessão. */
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
        base = "/api/teacher/course-units/" + unit + "/group-contexts";
    }

    @Test
    void theChosenGroupSizeIsUsedWhenGeneratingAndCanBeChangedInTheWorkTab() throws Exception {
        List<Registered> students = enrolledStudents(7);

        // Criar com "até 3 por grupo": 7 alunos → ⌈7/3⌉ = 3 grupos (3 + 2 + 2).
        int context = createContext("Trabalho prático", ids(students), 3);
        mvc.perform(auth(post(base + "/" + context + "/generate"), teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groups", hasSize(3)))
                .andExpect(jsonPath("$.groups[*].memberCount", everyItem(lessThanOrEqualTo(3))))
                .andExpect(jsonPath("$.unassigned", hasSize(0)));

        // Separador "Trabalho": nome, enunciado, data de entrega e "até 2 por grupo".
        mvc.perform(json(auth(put(base + "/" + context), teacher), """
                        {"name":"  Trabalho prático 1  ","description":"Fazer uma app.\\nEntregar o relatório.",
                         "dueDate":"2026-12-18","groupSize":2}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Trabalho prático 1"))
                .andExpect(jsonPath("$.description").value("Fazer uma app.\nEntregar o relatório."))
                .andExpect(jsonPath("$.dueDate").value("2026-12-18"))
                .andExpect(jsonPath("$.groupSize").value(2))
                .andExpect(jsonPath("$.studentCount").value(7));

        // A lista devolve a informação guardada.
        mvc.perform(auth(get(base), teacher))
                .andExpect(jsonPath("$[?(@.id == " + context + ")].groupSize").value(2));

        // A geração seguinte usa o novo máximo: ⌈7/2⌉ = 4 grupos.
        mvc.perform(auth(post(base + "/" + context + "/generate"), teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generationNumber").value(2))
                .andExpect(jsonPath("$.groups", hasSize(4)))
                .andExpect(jsonPath("$.groups[*].memberCount", everyItem(lessThanOrEqualTo(2))));

        // Voltar a "equilibrado" (groupSize vazio): 7 alunos não dão grupos de 4 ou 5.
        mvc.perform(json(auth(put(base + "/" + context), teacher),
                        "{\"name\":\"Trabalho prático 1\",\"groupSize\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.groupSize", nullValue()))
                .andExpect(jsonPath("$.description", nullValue()));
        mvc.perform(auth(post(base + "/" + context + "/generate"), teacher))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("4 ou 5")));
    }

    @Test
    void theManualAdjustmentRespectsTheChosenMaximum() throws Exception {
        List<Registered> students = enrolledStudents(4);
        int context = createContext("Grupos de 3", ids(students), 3);

        // Um grupo de 4 passa do máximo escolhido (3) → 409.
        mvc.perform(json(auth(post(base + "/" + context + "/groups"), teacher),
                        "{\"studentIds\":" + ids(students) + "}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("entre 1 e 3")));

        // Com o máximo escolhido, um grupo pode ter menos de 4.
        mvc.perform(json(auth(post(base + "/" + context + "/groups"), teacher),
                        "{\"studentIds\":" + ids(students.subList(0, 2)) + "}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.groups[0].memberCount").value(2));
    }

    @Test
    void invalidWorkInformationGives400() throws Exception {
        int context = createContext("Validações", ids(enrolledStudents(4)), null);
        String url = base + "/" + context;

        mvc.perform(json(auth(put(url), teacher), "{\"name\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("O nome do trabalho é obrigatório."));
        mvc.perform(json(auth(put(url), teacher), "{\"name\":\"X\",\"groupSize\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason(containsString("entre 2 e 10")));
        mvc.perform(json(auth(put(url), teacher), "{\"name\":\"X\",\"groupSize\":11}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(auth(put(url), teacher),
                        "{\"name\":\"X\",\"description\":\"" + "a".repeat(50_001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason(containsString("50000")));
        mvc.perform(json(auth(put(url), teacher), "{\"name\":\"" + "n".repeat(256) + "\"}"))
                .andExpect(status().isBadRequest());

        // Ao criar, o máximo também é validado.
        mvc.perform(json(auth(post(base), teacher),
                        "{\"name\":\"Grande\",\"studentIds\":" + ids(enrolledStudents(1)) + ",\"groupSize\":20}"))
                .andExpect(status().isBadRequest());

        // Só o docente da UC pode editar; um aluno nem chega à área do docente.
        Registered student = register();
        mvc.perform(json(auth(put(url), student.token()), "{\"name\":\"X\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(json(auth(put(base + "/999999"), teacher), "{\"name\":\"X\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void eachStudentSeesTheProjectsOfTheirUnitsWithTheGroupAndWhy() throws Exception {
        List<Registered> students = enrolledStudents(4);
        int context = createContext("Projeto de QS", ids(students), null);
        mvc.perform(json(auth(put(base + "/" + context), teacher), """
                        {"name":"Projeto de QS","description":"Testar tudo.","dueDate":"2027-01-10"}
                        """))
                .andExpect(status().isOk());

        Registered ana = students.get(0);
        String mine = "/api/students/" + ana.id() + "/projects";
        String unitPath = "$.courseUnits[?(@.code == 'QS-TESTE')]";
        String project = unitPath + ".projects[?(@.contextId == " + context + ")]";

        // Antes de haver grupos: a UC aparece com o projeto, ainda sem grupo.
        String before = mvc.perform(auth(get(mine), ana.token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals(List.of("Qualidade de Software (teste)"), JsonPath.read(before, unitPath + ".name"));
        assertEquals(java.util.Collections.singletonList(null), JsonPath.read(before, project + ".group"));

        mvc.perform(auth(post(base + "/" + context + "/generate"), teacher)).andExpect(status().isOk());

        String body = mvc.perform(auth(get(mine), ana.token()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals(List.of("Testar tudo."), JsonPath.read(body, project + ".description"));
        assertEquals(List.of("2027-01-10"), JsonPath.read(body, project + ".dueDate"));
        assertEquals(List.of(1), JsonPath.read(body, project + ".group.number"));
        assertEquals(List.of(true), JsonPath.read(body, project + ".group.generated"));
        List<Integer> memberIds = JsonPath.read(body, project + ".group.members[*].id");
        assertEquals(4, memberIds.size());
        assertTrue(memberIds.contains(ana.id()));
        assertEquals(List.of(ana.id()), JsonPath.read(body, project + ".group.members[?(@.me == true)].id"));
        // RN26: de cada colega só vem a área mais forte, nunca os níveis.
        List<java.util.Map<String, Object>> members = JsonPath.read(body, project + ".group.members[*]");
        assertEquals(java.util.Set.of("id", "studentNumber", "name", "email", "me", "strongestArea"),
                members.get(0).keySet());
        assertEquals(4, ((List<?>) JsonPath.read(body, project + ".group.areas[*]")).size());
        List<String> reasons = JsonPath.read(body, project + ".group.reasons[*]");
        assertTrue(reasons.stream().anyMatch(r -> r.contains("serpentina")));
        // Alunos sem quiz nem notas contam com a média neutra.
        assertTrue(reasons.stream().anyMatch(r -> r.contains("média neutra de 3,0")));
        assertEquals(4, ((List<?>) JsonPath.read(body, project + ".group.suggestions[*]")).size());

        // Um aluno sem UCs não tem projetos, e ninguém vê os projetos de outro aluno.
        Registered outsider = register();
        mvc.perform(auth(get("/api/students/" + outsider.id() + "/projects"), outsider.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courseUnits", hasSize(0)))
                .andExpect(jsonPath("$.otherProjects", hasSize(0)))
                .andExpect(jsonPath("$.unreadCount").value(0));
        mvc.perform(auth(get(mine), outsider.token())).andExpect(status().isForbidden());

        // O admin vê; um aluno que não existe dá 404.
        mvc.perform(auth(get(mine), admin)).andExpect(status().isOk());
        mvc.perform(auth(get("/api/students/999999/projects"), admin)).andExpect(status().isNotFound());
    }

    @Test
    void aProjectIsNewUntilTheStudentOpensItAndAgainWhenTheTeacherChangesIt() throws Exception {
        List<Registered> students = enrolledStudents(4);
        int context = createContext("Relatório", ids(students), null);
        Registered ana = students.get(0);
        String mine = "/api/students/" + ana.id() + "/projects";
        String unread = "$.courseUnits[*].projects[?(@.contextId == " + context + ")].unread";

        // Ainda não o abriu: é novo e conta para a notificação.
        String first = mvc.perform(auth(get(mine), ana.token())).andReturn().getResponse().getContentAsString();
        assertEquals(List.of(true), JsonPath.read(first, unread));
        int count = JsonPath.read(first, "$.unreadCount");
        assertTrue(count >= 1);

        mvc.perform(auth(post(mine + "/" + context + "/seen"), ana.token())).andExpect(status().isNoContent());
        String opened = mvc.perform(auth(get(mine), ana.token())).andReturn().getResponse().getContentAsString();
        assertEquals(List.of(false), JsonPath.read(opened, unread));
        assertEquals(count - 1, (int) JsonPath.read(opened, "$.unreadCount"));

        // A docente muda o trabalho: volta a ser novo.
        mvc.perform(json(auth(put(base + "/" + context), teacher), "{\"name\":\"Relatório final\"}"))
                .andExpect(status().isOk());
        String changed = mvc.perform(auth(get(mine), ana.token())).andReturn().getResponse().getContentAsString();
        assertEquals(List.of(true), JsonPath.read(changed, unread));

        // Abrir outra vez também funciona (atualiza a mesma linha).
        mvc.perform(auth(post(mine + "/" + context + "/seen"), ana.token())).andExpect(status().isNoContent());
        String again = mvc.perform(auth(get(mine), ana.token())).andReturn().getResponse().getContentAsString();
        assertEquals(List.of(false), JsonPath.read(again, unread));

        // Só o próprio aluno marca como visto, e só projetos em que está.
        Registered rui = students.get(1);
        mvc.perform(auth(post(mine + "/" + context + "/seen"), rui.token())).andExpect(status().isForbidden());
        mvc.perform(auth(post(mine + "/" + context + "/seen"), teacher)).andExpect(status().isForbidden());
        Registered outsider = register();
        mvc.perform(auth(post("/api/students/" + outsider.id() + "/projects/" + context + "/seen"), outsider.token()))
                .andExpect(status().isNotFound());
    }

    @Test
    void aTeacherImportsTheTextOfADocumentAndOthersCannot() throws Exception {
        MockMultipartFile txt = new MockMultipartFile("file", "enunciado.txt", "text/plain",
                "Objetivo: criar uma app.\r\n\r\n\r\nEntrega: dezembro.".getBytes(StandardCharsets.UTF_8));
        mvc.perform(auth(multipart("/api/teacher/documents/text").file(txt), teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fileName").value("enunciado.txt"))
                .andExpect(jsonPath("$.text").value("Objetivo: criar uma app.\n\nEntrega: dezembro."))
                .andExpect(jsonPath("$.truncated").value(false));

        MockMultipartFile exe = new MockMultipartFile("file", "virus.exe", "application/octet-stream", new byte[]{1});
        mvc.perform(auth(multipart("/api/teacher/documents/text").file(exe), teacher))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason(containsString("Formato não suportado")));

        Registered student = register();
        mvc.perform(auth(multipart("/api/teacher/documents/text").file(txt), student.token()))
                .andExpect(status().isForbidden());
        mvc.perform(multipart("/api/teacher/documents/text").file(txt)).andExpect(status().isUnauthorized());
    }

    // --- Ajudas -----------------------------------------------------------

    private int createContext(String name, List<Integer> studentIds, Integer groupSize) throws Exception {
        String size = groupSize == null ? "" : ",\"groupSize\":" + groupSize;
        String created = mvc.perform(json(auth(post(base), teacher),
                        "{\"name\":\"" + name + "\",\"studentIds\":" + studentIds + size + "}"))
                .andExpect(status().isCreated())
                .andExpect(groupSize == null
                        ? jsonPath("$.groupSize", nullValue())
                        : jsonPath("$.groupSize").value(groupSize))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(created, "$.id");
    }

    private static List<Integer> ids(List<Registered> students) {
        return students.stream().map(Registered::id).toList();
    }

    /** Regista {@code n} alunos e inscreve-os na UC de teste (como o admin faz). */
    private List<Registered> enrolledStudents(int n) throws Exception {
        List<Registered> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Registered student = register();
            mvc.perform(json(auth(post("/api/admin/course-units/" + unit + "/students"), admin),
                            "{\"id\":" + student.id() + "}"))
                    .andExpect(status().isOk());
            list.add(student);
        }
        return list;
    }

    private Registered register() throws Exception {
        int n = SEQ.incrementAndGet();
        String body = mvc.perform(json(post("/api/auth/register"), """
                        {"studentNumber":"w%d","name":"Aluno W%d","email":"trabalho%d@ulusofona.pt",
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

    /** Serve para os pedidos JSON e para os multipart (no Spring 7 não têm a mesma classe). */
    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B auth(B request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
