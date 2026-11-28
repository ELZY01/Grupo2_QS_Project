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
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Chats dos grupos com o backend completo (H2), Issue #138: chat do grupo (só alunos),
 * chat com o docente aberto ou fechado (pedidos aceites ou recusados), ficheiros e notificações.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class GroupChatFlowTest {

    /** Números de estudante próprios ("c…"), para não colidir com os outros testes na mesma H2. */
    private static final AtomicInteger SEQ = new AtomicInteger(700);

    /** GIF de 1×1 píxel. */
    private static final byte[] GIF = {
            'G', 'I', 'F', '8', '9', 'a', 1, 0, 1, 0, (byte) 0x80, 0, 0, 0, 0, 0, (byte) 0xff, (byte) 0xff,
            (byte) 0xff, '!', (byte) 0xf9, 4, 1, 0, 0, 0, 0, ',', 0, 0, 0, 0, 1, 0, 1, 0, 0, 2, 2, 'D', 1, 0, ';'};

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CompetencyRepository competencies;

    private String admin;
    private String teacher;
    private int unit;

    private record Registered(int id, String token) {
    }

    /** Um grupo de três alunos (Ana, Rui e Eva) e um aluno de outro grupo (Leo). */
    private record Scenario(int group, Registered ana, Registered rui, Registered eva, Registered leo) {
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
    void theStudentsChatIsOnlyForTheStudentsOfTheGroupAndAcceptsFiles() throws Exception {
        Scenario s = scenario();
        String chat = "/api/chat/groups/" + s.group();

        mvc.perform(send(chat + "/students/messages", s.ana().token(), "Olá a todos! 👋", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("VISIBLE"))
                .andExpect(jsonPath("$.mine").value(true))
                .andExpect(jsonPath("$.fromTeacher").value(false));
        MockMultipartFile gif = new MockMultipartFile("file", "festa.gif", "image/gif", GIF);
        String sent = mvc.perform(auth(multipart(chat + "/students/messages").file(gif), s.rui().token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attachment.name").value("festa.gif"))
                .andExpect(jsonPath("$.attachment.image").value(true))
                .andReturn().getResponse().getContentAsString();
        int gifMessage = JsonPath.read(sent, "$.id");

        // A Eva vê as duas mensagens, com o nome de quem escreveu, e o GIF.
        mvc.perform(auth(get(chat + "/students/messages"), s.eva().token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].body").value("Olá a todos! 👋"))
                .andExpect(jsonPath("$[1].mine").value(false));
        mvc.perform(auth(get(chat + "/messages/" + gifMessage + "/attachment"), s.eva().token()))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/gif"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(content().bytes(GIF));

        // Um ficheiro que não é imagem vai como download.
        MockMultipartFile pdf = new MockMultipartFile("file", "../../notas.pdf", "application/pdf",
                "%PDF".getBytes(StandardCharsets.UTF_8));
        String pdfSent = mvc.perform(auth(multipart(chat + "/students/messages").file(pdf).param("text", "Notas"),
                        s.ana().token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.attachment.name").value("notas.pdf"))
                .andExpect(jsonPath("$.attachment.image").value(false))
                .andReturn().getResponse().getContentAsString();
        int pdfMessage = JsonPath.read(pdfSent, "$.id");
        mvc.perform(auth(get(chat + "/messages/" + pdfMessage + "/attachment"), s.rui().token()))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_OCTET_STREAM))
                .andExpect(header().string("Content-Disposition", containsString("attachment")));

        // O docente e um aluno de outro grupo não entram no chat do grupo.
        mvc.perform(auth(get(chat + "/students/messages"), teacher)).andExpect(status().isForbidden());
        mvc.perform(auth(get(chat + "/students/messages"), s.leo().token())).andExpect(status().isForbidden());
        mvc.perform(auth(get(chat + "/messages/" + gifMessage + "/attachment"), s.leo().token()))
                .andExpect(status().isForbidden());
        mvc.perform(auth(get(chat), admin)).andExpect(status().isForbidden());

        // Mensagem vazia, longa demais ou chat desconhecido.
        mvc.perform(send(chat + "/students/messages", s.ana().token(), "   ", null))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("Escreve uma mensagem ou escolhe um ficheiro."));
        mvc.perform(send(chat + "/students/messages", s.ana().token(), "a".repeat(4001), null))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(get(chat + "/outro/messages"), s.ana().token()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("Chat desconhecido")));
        mvc.perform(auth(get("/api/chat/groups/999999"), s.ana().token())).andExpect(status().isNotFound());
    }

    @Test
    void whenTheTeacherClosesTheChatStudentMessagesAreRequestsUntilAccepted() throws Exception {
        Scenario s = scenario();
        String chat = "/api/chat/groups/" + s.group();

        // Por omissão o chat com o docente está fechado: a mensagem da Ana é um pedido.
        mvc.perform(auth(get(chat), s.ana().token()))
                .andExpect(jsonPath("$.studentsCanWrite").value(false))
                .andExpect(jsonPath("$.teacherChannel").value(true))
                .andExpect(jsonPath("$.studentsChannel").value(true));
        String asked = mvc.perform(send(chat + "/teacher/messages", s.ana().token(), "Podemos usar React?", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        int request = JsonPath.read(asked, "$.id");
        String refused = JsonPath.read(mvc.perform(send(chat + "/teacher/messages", s.rui().token(), "Spam", null))
                .andReturn().getResponse().getContentAsString(), "$.id").toString();

        // Só a Ana e o docente veem o pedido; o Rui vê só o seu.
        mvc.perform(auth(get(chat + "/teacher/messages"), s.eva().token())).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(auth(get(chat + "/teacher/messages"), s.ana().token())).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(auth(get(chat), teacher)).andExpect(jsonPath("$.pendingRequests").value(2));
        mvc.perform(auth(get(chat), s.ana().token())).andExpect(jsonPath("$.pendingRequests").value(1));

        // Os alunos não aceitam pedidos; o docente aceita o da Ana e recusa o do Rui.
        mvc.perform(auth(post(chat + "/requests/" + request + "/accept"), s.rui().token()))
                .andExpect(status().isForbidden());
        mvc.perform(auth(post(chat + "/requests/" + request + "/accept"), teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VISIBLE"));
        mvc.perform(auth(post(chat + "/requests/" + refused + "/reject"), teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));
        mvc.perform(auth(post(chat + "/requests/" + request + "/reject"), teacher))
                .andExpect(status().isConflict());
        mvc.perform(auth(post(chat + "/requests/999999/accept"), teacher)).andExpect(status().isNotFound());

        // Agora a Eva vê a mensagem aceite; o pedido recusado só o Rui o vê.
        mvc.perform(auth(get(chat + "/teacher/messages"), s.eva().token()))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].body").value("Podemos usar React?"));
        mvc.perform(auth(get(chat + "/teacher/messages"), s.rui().token()))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[1].status").value("REJECTED"));

        // O docente responde sempre diretamente.
        mvc.perform(send(chat + "/teacher/messages", teacher, "Sim, podem.", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("VISIBLE"))
                .andExpect(jsonPath("$.fromTeacher").value(true));
    }

    @Test
    void aStudentOnlyHasOneRequestWaitingAtATime() throws Exception {
        Scenario s = scenario();
        String chat = "/api/chat/groups/" + s.group();

        String first = mvc.perform(send(chat + "/teacher/messages", s.ana().token(), "Primeira dúvida", null))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();
        int request = JsonPath.read(first, "$.id");

        // Com um pedido à espera, a Ana não envia outro (o Rui pode enviar o seu).
        mvc.perform(send(chat + "/teacher/messages", s.ana().token(), "Segunda dúvida", null))
                .andExpect(status().isConflict())
                .andExpect(status().reason(
                        "Já tens um pedido à espera do docente. Só podes enviar outro quando ele o aceitar."));
        mvc.perform(send(chat + "/teacher/messages", s.rui().token(), "Dúvida do Rui", null))
                .andExpect(status().isCreated());

        // Depois de a docente aceitar, a Ana pode voltar a pedir.
        mvc.perform(auth(post(chat + "/requests/" + request + "/accept"), teacher)).andExpect(status().isOk());
        String second = mvc.perform(send(chat + "/teacher/messages", s.ana().token(), "Segunda dúvida", null))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        // Um pedido recusado também deixa de estar à espera.
        mvc.perform(auth(post(chat + "/requests/" + JsonPath.read(second, "$.id") + "/reject"), teacher));
        mvc.perform(send(chat + "/teacher/messages", s.ana().token(), "Terceira dúvida", null))
                .andExpect(status().isCreated());

        // No chat do grupo não há pedidos: pode escrever à vontade.
        mvc.perform(send(chat + "/students/messages", s.ana().token(), "Olá", null)).andExpect(status().isCreated());
        mvc.perform(send(chat + "/students/messages", s.ana().token(), "Outra vez", null)).andExpect(status().isCreated());
    }

    @Test
    void gifsFromGiphyAreSentByAddressAndOthersAreRefused() throws Exception {
        Scenario s = scenario();
        String chat = "/api/chat/groups/" + s.group();

        mvc.perform(auth(multipart(chat + "/students/messages")
                        .param("gifUrl", "https://media2.giphy.com/media/abc/200.gif"), s.ana().token()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.gifUrl").value("https://media2.giphy.com/media/abc/200.gif"))
                .andExpect(jsonPath("$.body").doesNotExist());
        mvc.perform(auth(get(chat + "/students/messages"), s.rui().token()))
                .andExpect(jsonPath("$[0].gifUrl").value("https://media2.giphy.com/media/abc/200.gif"));
        mvc.perform(auth(multipart(chat + "/students/messages")
                        .param("gifUrl", "https://evil.example.com/pixel.gif"), s.ana().token()))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("Só se podem enviar GIFs do GIPHY."));

        // Sem chave do GIPHY nos testes, a pesquisa diz que não está disponível.
        mvc.perform(auth(get("/api/gifs").param("q", "gato"), s.ana().token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.gifs", hasSize(0)));
        mvc.perform(get("/api/gifs")).andExpect(status().isUnauthorized());
    }

    @Test
    void whenTheTeacherOpensTheChatStudentsWriteDirectly() throws Exception {
        Scenario s = scenario();
        String chat = "/api/chat/groups/" + s.group();

        mvc.perform(json(auth(put(chat + "/settings"), s.ana().token()), "{\"studentsCanWrite\":true}"))
                .andExpect(status().isForbidden());
        mvc.perform(json(auth(put(chat + "/settings"), teacher), "{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(json(auth(put(chat + "/settings"), teacher), "{\"studentsCanWrite\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentsCanWrite").value(true))
                .andExpect(jsonPath("$.teacher").value(true));

        mvc.perform(send(chat + "/teacher/messages", s.ana().token(), "Bom dia, professora!", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("VISIBLE"));

        // Fechar outra vez: volta a ser pedido.
        mvc.perform(json(auth(put(chat + "/settings"), teacher), "{\"studentsCanWrite\":false}"))
                .andExpect(jsonPath("$.studentsCanWrite").value(false));
        mvc.perform(send(chat + "/teacher/messages", s.ana().token(), "Outra dúvida", null))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void newMessagesNotifyUntilTheChatIsOpened() throws Exception {
        Scenario s = scenario();
        String chat = "/api/chat/groups/" + s.group();
        String teacherChats = "/api/teacher/course-units/" + unit + "/chats";

        mvc.perform(send(chat + "/students/messages", s.ana().token(), "Reunião às 18h?", null));
        mvc.perform(send(chat + "/students/messages", s.rui().token(), "Combinado", null));
        mvc.perform(send(chat + "/teacher/messages", teacher, "Lembrem-se da entrega.", null));

        // A Eva tem 2 mensagens novas no chat do grupo e 1 no do docente; a Ana só não conta as suas.
        mvc.perform(auth(get(chat), s.eva().token()))
                .andExpect(jsonPath("$.unreadStudents").value(2))
                .andExpect(jsonPath("$.unreadTeacher").value(1));
        mvc.perform(auth(get(chat), s.ana().token())).andExpect(jsonPath("$.unreadStudents").value(1));
        String projects = mvc.perform(auth(get("/api/students/" + s.eva().id() + "/projects"), s.eva().token()))
                .andReturn().getResponse().getContentAsString();
        assertEquals(3, ((Number) JsonPath.read(projects, "$.unreadMessages")).intValue());

        // Abrir o chat do grupo apaga essas 2.
        mvc.perform(auth(get(chat + "/students/messages"), s.eva().token()));
        mvc.perform(auth(get(chat), s.eva().token()))
                .andExpect(jsonPath("$.unreadStudents").value(0))
                .andExpect(jsonPath("$.unreadTeacher").value(1));

        // O docente vê, por grupo, as mensagens novas e os pedidos.
        mvc.perform(send(chat + "/teacher/messages", s.ana().token(), "Pedido", null));
        String list = mvc.perform(auth(get(teacherChats), teacher))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String mine = "$[?(@.groupId == " + s.group() + ")]";
        assertEquals(List.of(1), JsonPath.read(list, mine + ".pendingRequests"));
        assertEquals(List.of(0), JsonPath.read(list, mine + ".unread"));
        mvc.perform(auth(get(teacherChats), s.ana().token())).andExpect(status().isForbidden());
        mvc.perform(auth(get("/api/teacher/course-units/999999/chats"), teacher)).andExpect(status().isNotFound());
    }

    // --- Ajudas -----------------------------------------------------------

    private Scenario scenario() throws Exception {
        List<Registered> students = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Registered student = register();
            mvc.perform(json(auth(post("/api/admin/course-units/" + unit + "/students"), admin),
                    "{\"id\":" + student.id() + "}")).andExpect(status().isOk());
            students.add(student);
        }
        String base = "/api/teacher/course-units/" + unit + "/group-contexts";
        List<Integer> ids = students.stream().map(Registered::id).toList();
        String created = mvc.perform(json(auth(post(base), teacher),
                        "{\"name\":\"Projeto com chat\",\"studentIds\":" + ids + ",\"groupSize\":3}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int context = JsonPath.read(created, "$.id");
        String groups = mvc.perform(json(auth(post(base + "/" + context + "/groups"), teacher),
                        "{\"studentIds\":" + ids.subList(0, 3) + "}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        int group = JsonPath.read(groups, "$.groups[0].id");
        mvc.perform(json(auth(post(base + "/" + context + "/groups"), teacher),
                "{\"studentIds\":" + ids.subList(3, 4) + "}")).andExpect(status().isCreated());
        return new Scenario(group, students.get(0), students.get(1), students.get(2), students.get(3));
    }

    private MockMultipartHttpServletRequestBuilder send(String url, String token, String text, MockMultipartFile file) {
        MockMultipartHttpServletRequestBuilder request = multipart(url);
        if (file != null) {
            request.file(file);
        }
        if (text != null) {
            request.param("text", text);
        }
        return auth(request, token);
    }

    private Registered register() throws Exception {
        int n = SEQ.incrementAndGet();
        String body = mvc.perform(json(post("/api/auth/register"), """
                        {"studentNumber":"c%d","name":"Aluno C%d","email":"chat%d@ulusofona.pt",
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

    private static <B extends AbstractMockHttpServletRequestBuilder<B>> B auth(B request, String token) {
        return request.header("Authorization", "Bearer " + token);
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
}
