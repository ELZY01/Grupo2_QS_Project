# StudyMatch

> Projeto de grupo de **Qualidade de Software** — Grupo 2 · Universidade Portucalense

O StudyMatch é uma aplicação web que forma grupos de trabalho equilibrados a partir das competências dos estudantes. As competências são calculadas com base no percurso académico de cada aluno: UCs, inscrições e notas.

## Contexto do produto

Nos trabalhos de grupo, os grupos costumam formar-se por afinidade ou ao acaso. Isso cria grupos desequilibrados: uns concentram os alunos mais fortes e outros ficam sem ninguém que domine as áreas críticas. O StudyMatch resolve este problema em quatro passos:

1. **Representa o percurso académico** de cada estudante: as UCs, as tentativas e as notas.
2. **Converte notas em competências.** Cada UC contribui, com um peso, para uma ou mais competências, numa escala de 1 a 5.
3. **Constrói um perfil de competências** do estudante, com os pontos fortes e fracos.
4. **Gera grupos equilibrados** num contexto definido pelo docente (UC, atividade e tamanho do grupo).

### Problemas que resolvemos

| Problema | Solução |
|---|---|
| **Arranque a frio:** um aluno novo ainda não tem notas | Quiz inicial de 20 perguntas em 4 áreas (organização, gestão de tempo, programação, trabalho em grupo) que dá um perfil de 1 a 5 desde o primeiro dia. O peso do quiz diminui à medida que o aluno conclui UCs. |
| **Equilíbrio dos grupos** | Os alunos são ordenados pela média do perfil e distribuídos em serpentina (G1, G2, G2, G1, …), o que dá grupos com médias praticamente iguais. O docente pode ajustar os grupos manualmente. |

### Funcionalidades propostas pela equipa

- **Explicação da formação do grupo:** o aluno vê porque ficou num grupo, sem ver as notas dos colegas.
- **Importação por CSV:** o docente importa alunos e notas de um ficheiro.
- **Avaliação entre pares:** no fim do trabalho, os colegas avaliam-se de forma anónima, e essa avaliação atualiza a competência "trabalho em grupo".

### Atores

- **Estudante:** regista o percurso, responde ao quiz, consulta o perfil e participa em grupos.
- **Docente:** define competências, cria contextos de agrupamento, gera e ajusta grupos.

## Stack tecnológica

| Camada | Tecnologia |
|---|---|
| Frontend | React + Vite (npm) |
| Backend / API | Java 21 + Spring Boot (API REST), Maven |
| Persistência | PostgreSQL (Supabase) via Spring Data JPA |
| Testes | JUnit 5 + Spring Boot Test · Vitest + React Testing Library |
| Gestão | Git + GitHub (Issues, Projects, Pull Requests) |

A justificação das escolhas está no [ADR-001](docs/decisions/ADR-001-stack-tecnologica.md).

## Estrutura do repositório

```
Grupo2_QS_Project/
├── backend/            # API Spring Boot (Maven)
├── frontend/           # Aplicação React (Vite)
├── docs/
│   ├── casos-de-uso.md
│   ├── modelo-dominio.md
│   ├── arquitetura.md
│   └── decisions/      # Decisões de arquitetura (ADR)
├── CONTRIBUTING.md     # Workflow, convenções e Definition of Done
└── README.md
```

## Como correr o projeto

### Requisitos

- **Java 21** (o Maven Wrapper vem incluído no projeto, não é preciso instalar o Maven)
- **Node.js 20+** (inclui o npm)
- **Credenciais da base de dados Supabase** (pedir à equipa). Nunca entram no repositório.

### 1. Backend

O endereço da base de dados já está em `backend/src/main/resources/application.properties`. O utilizador e a palavra-passe são lidos de variáveis de ambiente, que têm de ser definidas **no mesmo terminal** antes de arrancar:

| Variável | Valor |
|---|---|
| `DB_USERNAME` | utilizador da base de dados Supabase |
| `DB_PASSWORD` | palavra-passe da base de dados Supabase |

```bash
# Linux / macOS / Git Bash
export DB_USERNAME=...
export DB_PASSWORD=...
cd backend
./mvnw spring-boot:run
```

```bat
:: Windows (cmd)
set DB_USERNAME=...
set DB_PASSWORD=...
cd backend
mvnw.cmd spring-boot:run
```

A API arranca em http://localhost:8080. Para verificar, abrir http://localhost:8080/api/health, que deve devolver:

```json
{"status":"UP","service":"studymatch-backend"}
```

### Contas e autenticação

O backend usa Spring Security: todos os pedidos (exceto `GET /api/health`, login e registo) precisam de sessão, e cada perfil só acede ao que lhe pertence (403 caso contrário).

| Perfil | Como entra | O que pode fazer |
|---|---|---|
| Admin | utilizador `admin` | estudantes, notas, docentes e inscrições nas UCs |
| Docente | utilizador dado pelo admin | as suas UCs, os alunos inscritos e as estatísticas de cada aluno |
| Aluno | número de estudante ou email | só os seus dados (perfil, quiz, histórico) |

No arranque, o backend cria (se não existirem) as contas de demonstração e a UC `QS-TESTE` associada ao docente. As palavras-passe por omissão são só para desenvolvimento; em produção definir as variáveis de ambiente:

| Variável | Por omissão |
|---|---|
| `ADMIN_USER` / `ADMIN_PASSWORD` | `admin` / `studymatch` |
| `DOCENTE_USER` / `DOCENTE_PASSWORD` | `docente` / `docente123` |

**Antes de arrancar esta versão contra o Supabase**, correr no SQL editor, por esta ordem, `backend/src/main/resources/db/migration/V5__create_app_users.sql` e `V6__create_course_unit_assignments.sql` (com `ddl-auto=validate`, o backend não arranca sem as tabelas). Para reverter: `U6__…` e depois `U5__…`. Os alunos que já existiam não têm conta: o admin define-lhes a palavra-passe em *Estudantes → Editar*.

### 2. Frontend

Num segundo terminal:

```bash
cd frontend
cp .env.example .env          # Windows (cmd): copy .env.example .env
npm install
npm run dev
```

O ficheiro `.env` define `VITE_API_URL=http://localhost:8080`, o endereço do backend. A aplicação abre em http://localhost:5173 e mostra o estado do backend (UP).

#### Avanço automático do quiz do aluno (Issue #126)

No quiz, ao escolher uma resposta, o ecrã passa sozinho para a pergunta seguinte ao fim de 220 ms. Esse avanço não era cancelado, o que dava dois problemas: duas respostas seguidas muito rápidas saltavam uma pergunta, e o avanço corria mesmo depois de o quiz sair do ecrã. Era isto que fazia o `npm test` mostrar o erro `window is not defined` no fim dos testes. Agora o avanço pendente é cancelado quando há uma nova escolha, quando o aluno usa "Anterior" ou "Seguinte" e quando o quiz fecha.

Os três testes novos estão em `frontend/src/student/StudentQuiz.test.jsx` e usam timers simulados (`vi.useFakeTimers`). Sem a correção, os três falham.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| does not skip a question when the student changes the answer quickly | Duas respostas à 1.ª pergunta antes dos 220 ms | O quiz avança só para a 2.ª pergunta |
| stays on the previous question when the student goes back right after answering | Responder à 2.ª pergunta e carregar logo em "Anterior" | O quiz fica na 1.ª pergunta |
| cancels the pending move when the quiz is closed | Responder e fechar o quiz antes dos 220 ms | Não fica nenhum timer pendente |

### Testes

```bash
cd backend && ./mvnw clean test   # backend (Windows: mvnw.cmd clean test)
cd frontend && npm test           # frontend (Vitest)
```

Os testes do backend **não precisam das credenciais da base de dados**: usam uma base H2 em memória (perfil `test`). O `clean test` compila o projeto e corre todos os testes unitários, incluindo as regras do perfil de competências (`ProfileCalculatorTest`).

#### O que cada teste verifica

Há 506 testes no backend e 206 no frontend. No backend há 438 métodos de teste (`@Test` e `@ParameterizedTest`). A diferença vem dos testes parametrizados, que correm uma vez por cada valor da lista.

Usamos quatro tipos de teste:

- **Unitário** (JUnit 5 + Mockito): testa uma classe sozinha, com os repositórios simulados. Não arranca o Spring nem usa base de dados.
- **Web** (`@WebMvcTest`): arranca só o controller e as regras do Spring Security. O serviço é simulado, por isso o que se testa é o HTTP: estado da resposta, JSON e permissões.
- **Backend completo** (`@SpringBootTest` + H2): arranca a aplicação toda com a base H2 em memória e faz pedidos reais à API, com login e token.
- **Frontend** (Vitest + React Testing Library): mostra o componente como o utilizador o vê e simula a API.

Cada classe está num bloco fechado. Clica no nome para abrir.

##### Backend: perfil e formação de grupos

<details>
<summary><code>ProfileCalculatorTest</code> · unitário · 15 métodos, 33 execuções</summary>

Regras do perfil de competências (Issue #44, ADR-002). Os pesos usados são os mesmos da migração `V3`.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `convertePelaFormula` | Conversão de nota em nível para 10, 15, 20 e 12 | Níveis 1,0; 3,0; 5,0 e 1,8 |
| `rejeitaNotasNaoAprovadasOuForaDoIntervalo` | Notas 9, 0 e 21 | Erro: só notas de 10 a 20 têm nível |
| `mediaPonderadaPelosPesos` | PROG com PROG1 = 20 (peso 1,0) e BD = 10 (peso 0,8) | Nível (1,0 × 5 + 0,8 × 1) / 1,8 ≈ 3,22, origem "histórico", contributos que somam 100% |
| `contaAMelhorTentativa` | Três tentativas a PROG1 (8, 12 e 16) | Conta só o 16 e a UC conta uma vez como concluída |
| `reprovacoesEEmCursoNaoContam` | Uma reprovação (9) e uma inscrição em curso | 0 UCs concluídas e PROG fica sem dados |
| `novaNotaAtualizaOPerfil` | Acrescentar POO = 20 a quem só tinha PROG1 = 12 | O nível de PROG passa de 1,8 para 3,4 |
| `semNotasEhSoQuiz` | Aluno sem notas, só com o quiz | Peso do quiz 100% e cada nível igual ao do quiz |
| `exemploDoUc09` | Exemplo do caso de uso UC09: 3 UCs com 15, quiz 4 | Peso do quiz 0,5 e nível 3,5, origem "misto" |
| `limitesDoPesoDoQuiz` | Peso do quiz com 0, 1, 3, 5, 6, 7 e 20 UCs concluídas | 1,0 → 0,83 → 0,5 → 0,17 → 0 a partir de 6, nunca negativo |
| `comNUcsEhSoHistorico` | Aluno com 6 UCs concluídas | O quiz deixa de contar e o nível vem só das notas |
| `competenciaSemHistoricoUsaQuiz` | EQUIPA sem nenhuma UC que a alimente | Usa só o quiz (nível 2,0, peso 1,0) |
| `semDadosNenhuns` | Aluno sem quiz e sem notas | As 4 competências ficam "sem dados", sem nível |
| `notaForaDoIntervalo` | Notas -1, 21 e 25 | Erro ao criar o resultado académico |
| `pesoForaDoIntervalo` | Pesos 0,0; -0,5 e 1,5 | Erro: o peso tem de estar entre 0 e 1 |
| `quizForaDoIntervalo` | Resultados do quiz 0,0; 0,99; 5,01 e 6,0 | Erro: o quiz vai de 1 a 5 |

</details>

<details>
<summary><code>GroupCandidateTest</code> · unitário · 8 testes</summary>

O aluno como o algoritmo de grupos o vê (Issue #73, ADR-003).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `averageOfAllLevels` | Média de um aluno com as 4 competências | 3,5, e o aluno tem dados |
| `missingLevelIsIgnored` | Aluno sem nível em TEMPO | A competência em falta não entra na média como 0 |
| `noDataUsesNeutralAverageForSorting` | Aluno sem dados nenhuns | Média vazia; para ordenar usa o valor neutro 3,0 |
| `boundaryLevelsAreAccepted` | Níveis 1 e 5 | Aceites |
| `levelOutOfRangeIsRejected` | Níveis 0,9 e 5,1 | Erro |
| `requiredFields` | ID, número, nome ou níveis em falta | Erro em cada um dos quatro casos |
| `levelsAreCopied` | Mudar o mapa original depois de criar o aluno | Os níveis do aluno não mudam e não se podem alterar |
| `fromProfile` | Converter um perfil do `ProfileCalculator` | ORG = 4,0 passa e PROG continua "sem dados" |

</details>

<details>
<summary><code>GroupFormationTest</code> · unitário · 12 métodos, 26 execuções</summary>

Distribuição dos alunos em grupos de 4 a 5 (Issues #70 e #72).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `shouldReturnEmptyListWhenThereAreNoStudents` | Lista de alunos vazia | Nenhum grupo |
| `shouldRejectNullStudentList` | Lista nula | Erro |
| `shouldRejectNullStudents` | Lista com um aluno nulo | Erro |
| `shouldRejectStudentsWithoutProfile` | Aluno sem perfil | Erro |
| `shouldRejectStudentsWithoutStudentNumber` | Aluno sem número de estudante | Erro |
| `shouldCreateTwoGroupsOfFourStudents` | 8 alunos | 2 grupos de 4 |
| `shouldCreateTwoGroupsOfFiveStudents` | 10 alunos | 2 grupos de 5 |
| `shouldRejectImpossibleNumberOfStudents` | 6 alunos (não dá grupos de 4 a 5) | Erro |
| `shouldCreateGroupsWithValidSizes` | 4, 5, 8, 9, 10 e de 12 a 21 alunos | Todos os grupos com 4 ou 5 e ninguém fica de fora |
| `shouldDistributeEveryStudentExactlyOnce` | 13 alunos | Cada aluno aparece uma única vez |
| `shouldDistributeStudentsDeterministically` | Os mesmos alunos duas vezes | Os mesmos grupos das duas vezes |
| `shouldAcceptStudentsWithoutCompetencyData` | Alunos sem dados de competências | Formam-se os grupos na mesma (8 alunos, 2 grupos) |

</details>

##### Backend: serviços

<details>
<summary><code>StudentServiceTest</code> · unitário · 4 testes</summary>

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `deveCriarEstudanteValido` | Criar um estudante com dados válidos | É guardado uma vez, com o nome certo |
| `deveRejeitarEmailDuplicado` | Email que já existe | 409 e nada é guardado |
| `deveRejeitarNomeVazio` | Nome em branco | 400 |
| `deveRejeitarEstudanteInexistente` | Procurar um estudante que não existe | 404 |

</details>

<details>
<summary><code>EnrollmentServiceTest</code> · unitário · 9 testes</summary>

Inscrições e notas no histórico académico.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `shouldAcceptGradeZero` | Nota 0 | Aceite, 1.ª tentativa, estado "reprovado" |
| `shouldAcceptGradeTwenty` | Nota 20 | Aceite, estado "aprovado" |
| `shouldRejectNegativeGrade` | Nota negativa | 400 e nada é guardado |
| `shouldRejectGradeAboveTwenty` | Nota acima de 20 | 400 |
| `shouldAcceptEnrollmentInProgress` | Inscrição sem nota | Aceite, estado "em curso" |
| `shouldRejectGradeWhenInProgress` | Inscrição "em curso" com nota | 400 |
| `shouldIncrementAttemptNumber` | Nova inscrição numa UC com 2 tentativas | Fica como 3.ª tentativa |
| `shouldRejectUnknownStudent` | Inscrever um aluno que não existe | 404 |
| `shouldReturnStudentHistory` | Pedir o histórico de um aluno | Devolve a inscrição com nota 16, "aprovado" |

</details>

<details>
<summary><code>ProfileServiceTest</code> · unitário · 4 testes</summary>

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `estudanteInexistenteDevolve404` | Perfil de um aluno que não existe | 404 |
| `perfilComHistoricoUsaAMelhorNotaDeCadaUc` | Aluno com notas e sem quiz | Conta a melhor nota de cada UC: 2 UCs concluídas e Programação = (5 + 1) / 2, com 2 contributos |
| `alunoSoComQuizTemPerfilPelasMediasDeCadaArea` | Aluno só com o quiz | Peso do quiz 100%; PROG = 4,0 e EQUIPA = 2,0 |
| `alunoSemQuizNemNotasFicaSemDados` | Aluno só com uma UC em curso | 0 UCs concluídas e todas as competências "sem dados" |

</details>

<details>
<summary><code>QuizServiceTest</code> · unitário · 4 testes</summary>

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `testSubmitQuiz_NormalSubmission` | Submeter as 20 respostas com valor 4 | Guarda 1 submissão e 20 respostas |
| `testSubmitQuiz_InvalidAnswerCount_ThrowsException` | Submeter só 19 respostas | 400 "O quiz de arranque a frio deve conter exatamente 20 respostas." |
| `testSubmitQuiz_BoundaryValues_AllOnes` | Todas as respostas com 1, o mínimo | Aceite, 20 respostas guardadas |
| `testSubmitQuiz_BoundaryValues_AllFives` | Todas as respostas com 5, o máximo | Aceite, 20 respostas guardadas |

</details>

<details>
<summary><code>CourseUnitServiceTest</code> · unitário · 2 testes</summary>

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `returnsCourseUnitsOrderedByYearSemesterAndCode` | Listar as UCs | Ordenadas por ano, semestre e código, com nome e ECTS |
| `returnsEmptyListWhenThereAreNoCourseUnits` | Não há UCs | Lista vazia |

</details>

<details>
<summary><code>TeacherServiceTest</code> · unitário · 4 testes</summary>

Área do docente (R3, R7).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `listsOnlyTheUnitsAssignedToTheTeacherWithTheStudentCount` | UCs da docente | Só a UC dela (QS), com 24 alunos inscritos |
| `listsTheStudentsOfAnAssignedUnit` | Alunos de uma UC da docente | Devolve a Ana |
| `forbidsTheStudentsOfAUnitFromAnotherTeacher` | Alunos de uma UC de outro docente | 403 |
| `returns404ForAnUnknownUnit` | UC que não existe | 404 |

</details>

<details>
<summary><code>AuthServiceTest</code> · unitário · 9 testes</summary>

Login, registo e palavras-passe.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `logsInWithTheRightPasswordAndReturnsAWorkingToken` | Login do admin com espaços à volta do nome | Entra como ADMIN e o token devolvido é válido |
| `rejectsAWrongPasswordAndAnUnknownUserWithTheSameMessage` | Palavra-passe errada e utilizador que não existe | 401 com a mesma mensagem nos dois casos, para não revelar que contas existem |
| `blocksTheUserAfter5FailedAttemptsEvenWithTheRightPassword` | 5 falhas seguidas e depois a palavra-passe certa | 429: a conta fica bloqueada durante um tempo |
| `aSuccessfulLoginResetsTheFailures` | Falhas, um login certo e mais falhas | O contador volta a zero e o login seguinte entra |
| `aStudentCanLogInWithTheEmail` | Aluno a entrar com o email | Entra como ALUNO com o ID de estudante certo |
| `registersTheStudentWithAHashedPasswordAndStartsTheSession` | Registo de um aluno | Conta ALUNO criada, palavra-passe guardada só como hash e sessão iniciada |
| `rejectsAShortPasswordBeforeCreatingTheStudent` | Registo com palavra-passe curta | 400 antes de criar o aluno |
| `adminCreatesTheAccountOfAnOldStudentWithoutOne` | Admin define a palavra-passe de um aluno sem conta | A conta é criada com o número de estudante |
| `adminResetsTheExistingPassword` | Admin muda a palavra-passe de um aluno com conta | A nova palavra-passe passa a funcionar |

</details>

<details>
<summary><code>CourseUnitAssignmentServiceTest</code> · unitário · 9 testes</summary>

Atribuições feitas pelo admin (R1, R2).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `enrollsAStudentInTheCourseUnit` | Inscrever a Ana em QS | A inscrição é guardada com a UC e o aluno certos |
| `rejectsAStudentAlreadyEnrolledInTheSameCourseUnit` | Inscrever a Ana outra vez | 409 "Este aluno já está inscrito nesta UC." |
| `returns404ForUnknownCourseUnitOrStudent` | UC ou aluno que não existem | 404 |
| `removesAnEnrolledStudentAndFailsIfNotEnrolled` | Remover um aluno inscrito e um que não está | O primeiro sai; o segundo dá 404 |
| `assignsATeacherToTheCourseUnit` | Associar uma docente a QS | A associação é guardada |
| `onlyTeacherAccountsCanBeAssigned` | Associar uma conta de aluno como docente | 400 |
| `rejectsAssigningTheSameTeacherTwice` | Associar a mesma docente duas vezes | 409 |
| `createsATeacherAccountWithAHashedPassword` | Criar uma conta de docente com espaços nos campos | Nome e utilizador sem espaços, role DOCENTE e palavra-passe em hash |
| `rejectsADuplicateUsernameOrAShortPassword` | Utilizador repetido ou palavra-passe curta | 409 e 400 |

</details>

##### Backend: segurança

<details>
<summary><code>TokenServiceTest</code> · unitário · 3 testes</summary>

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `issuesARandomTokenThatResolvesToTheUser` | Emitir dois tokens | São diferentes, têm pelo menos 40 caracteres e levam ao utilizador certo |
| `rejectsUnknownBlankAndRevokedTokens` | Token revogado, inventado, vazio ou nulo | Nenhum é aceite |
| `expiresAfterTheTtl` | Um token depois do tempo de validade | Válido antes, inválido depois |

</details>

<details>
<summary><code>LoginThrottleTest</code> · unitário · 3 testes</summary>

Limite de tentativas de login (Issue #82).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `blocksAfterTheMaximumFailuresIgnoringCase` | Falhas com "admin" e " ADMIN " | Contam para a mesma conta e bloqueiam-na; outra conta não é afetada |
| `unblocksWhenTheFailuresLeaveTheWindow` | 3 falhas e 15 minutos e 1 segundo depois | A conta já não está bloqueada |
| `successClearsTheFailures` | 2 falhas, um sucesso e mais 1 falha | Não bloqueia: o sucesso apagou as falhas anteriores |

</details>

<details>
<summary><code>SecurityAccessTest</code> · backend completo · 15 testes</summary>

Quem pode chamar o quê, com pedidos reais à API (R1, R7, RN05, RN16).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `healthIsPublic` | `GET /api/health` sem sessão | 200 |
| `protectedEndpointsNeedASession` | Alunos, UCs e quiz sem sessão | 401 "Tens de iniciar sessão." |
| `anInvalidTokenIsTreatedAsNoSession` | Token inventado | 401 |
| `wrongPasswordIsRejected` | Login com a palavra-passe errada | 401 "Utilizador ou palavra-passe errados." |
| `adminManagesStudents` | Admin a listar alunos e a ver a própria sessão | 200 e role ADMIN |
| `logoutInvalidatesTheToken` | Usar o token depois do logout | 401 |
| `aStudentOnlySeesTheirOwnData` | Ana a ver os seus dados e os do Rui | Os dela dão 200; os do Rui e a lista de alunos dão 403 |
| `aStudentCannotChangeEnrollmentsOrOtherStudents` | Ana a criar inscrições, alterar o Rui, submeter o quiz dele ou mudar palavras-passe | 403 em todos |
| `aStudentCanLogInWithTheEmail` | Login com o email | 200, role ALUNO e o ID certo |
| `registrationNeedsAPasswordWithAtLeast8Characters` | Registo com "curta" | 400 "A palavra-passe tem de ter pelo menos 8 caracteres." |
| `adminResetsAStudentPassword` | Admin muda a palavra-passe de um aluno | 204, e a palavra-passe antiga deixa de entrar |
| `aTeacherCannotUseTheAdminAreaNorSeeStudentsOutsideTheirUnits` | Docente na área do admin e num aluno fora das suas UCs | 403 |
| `studentsCannotUseTheTeacherArea` | Aluno na área do docente | 403 |
| `onlyTheAdminEnrollsStudentsInCourseUnits` | Docente, aluno e admin a inscrever um aluno numa UC | 403, 403 e 200; repetir dá 409 |
| `onlyTheAdminAssignsTeachers` | Docente a listar docentes; admin a ver as atribuições | 403 para o docente; o admin vê a docente associada |

</details>

<details>
<summary><code>TeacherAccessTest</code> · backend completo · 5 testes</summary>

Área do docente com pedidos reais à API (R3, R6, R7).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `theTeacherSeesTheirUnitTheEnrolledStudentsAndTheirStats` | Docente na sua UC | Vê a UC, os alunos inscritos e o perfil, o histórico e os dados de cada um |
| `theTeacherCannotSeeStudentsOutsideTheirUnits` | Perfil e histórico de um aluno fora das suas UCs | 403 |
| `theTeacherCannotOpenAnotherTeachersUnit` | UC de outro docente e UC que não existe | 403 "Esta UC não te está atribuída." e 404 |
| `aTeacherWithoutUnitsSeesNothing` | Docente acabado de criar | Lista vazia e 403 em UCs e alunos |
| `studentsAndAdminsCannotUseTheTeacherArea` | Admin e pedido sem sessão na área do docente | 403 e 401 |

</details>

##### Backend: controllers (camada web)

<details>
<summary><code>HealthControllerTest</code> · web · 3 testes</summary>

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `health_returnsOkAndServiceStatus_evenWithoutAuth` | `GET /api/health` sem sessão | 200 com `status: UP` e `service: studymatch-backend` |
| `unknownEndpoint_withoutAuth_returns401` | Rota que não existe, sem sessão | 401 |
| `postOnHealth_withoutAuth_returns401` | `POST /api/health` sem sessão | 401: só o `GET` é público |

</details>

<details>
<summary><code>CourseUnitControllerTest</code> · web · 4 testes</summary>

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `getAllCourseUnits_withoutAuth_returns401` | Lista de UCs sem sessão | 401 e o serviço nem é chamado |
| `getAllCourseUnits_whenAuthenticatedAsStudent_returns200AndList` | Lista de UCs com sessão de aluno | 200 com as 2 UCs e todos os campos no JSON |
| `getAllCourseUnits_whenEmpty_returns200AndEmptyArray` | Não há UCs | 200 com `[]` |
| `unknownSubRoute_whenAuthenticated_returns404` | `GET /api/course-units/999` | 404 |

</details>

<details>
<summary><code>QuizControllerTest</code> · web · 13 testes</summary>

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `getQuiz_withoutAuth_returns401` | Perguntas do quiz sem sessão | 401 |
| `getQuiz_whenQuestionsExist_returns200AndQuestions` | Perguntas do quiz com sessão | 200 com a pergunta, o ID e o texto |
| `getQuiz_whenNoQuestionsFound_returns404` | Quiz sem perguntas | 404 |
| `submitQuiz_withoutAuth_returns401` | Submeter sem sessão | 401 |
| `submitQuiz_whenNotSelf_returns403` | Submeter o quiz de outro aluno | 403 |
| `submitQuiz_whenValidRequestAndDefaultQuizId_returns200` | Submissão válida do próprio aluno | 200 com o ID da submissão; usa o quiz 1 por omissão |
| `submitQuiz_whenCustomQuizIdParam_passesQuizIdToService` | Submeter com `?quizId=2` | O serviço recebe o quiz 2 |
| `submitQuiz_whenInvalidPayloadOrServiceBadRequest_returns400` | O serviço rejeita as respostas | 400 |
| `submitQuiz_whenMissingRequestBody_returns400` | Pedido sem corpo | 400 |
| `getLatestQuizResults_withoutAuth_returns401` | Resultados sem sessão | 401 |
| `getLatestQuizResults_whenCannotView_returns403` | Resultados de um aluno que não se pode ver | 403 |
| `getLatestQuizResults_whenAuthorized_returns200AndCompetencyMap` | Resultados com permissão | 200 com a média por área (Liderança 4,2; Comunicação 3,8) |
| `getLatestQuizResults_whenStudentOrSubmissionNotFound_returns404` | Aluno ou submissão que não existem | 404 |

</details>

<details>
<summary><code>TeacherControllerTest</code> · web · 8 testes</summary>

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `myCourseUnits_withoutAuth_returns401` | UCs do docente sem sessão | 401 |
| `myCourseUnits_whenAuthenticatedAsStudent_returns403` | UCs do docente com sessão de aluno | 403 |
| `myCourseUnits_whenAuthenticatedAsTeacher_returns200AndList` | UCs do docente com sessão de docente | 200 com a UC e 15 alunos |
| `students_withoutAuth_returns401` | Alunos de uma UC sem sessão | 401 |
| `students_whenAuthenticatedAsStudent_returns403` | Alunos de uma UC com sessão de aluno | 403 |
| `students_whenTeacherNotAssignedToCourseUnit_returns403` | UC que não é do docente | 403 |
| `students_whenCourseUnitNotFound_returns404` | UC que não existe | 404 |
| `students_whenValidAssignment_returns200AndStudentSummaryList` | UC do docente | 200 com a lista de alunos |

</details>

<details>
<summary><code>BackendApplicationTests</code> · backend completo · 1 teste</summary>

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `contextLoads` | Arrancar a aplicação toda com o perfil `test` | Arranca sem erros, o que confirma que a configuração e os beans batem certo |

</details>

##### Frontend

Os testes do frontend correm com `npm test`. A API é sempre simulada, por isso não precisam do backend ligado.

<details>
<summary><code>api/http.test.js</code> · 4 testes</summary>

| Teste | O que verifica |
|---|---|
| sends the session token in the Authorization header | Com sessão, cada pedido leva o token no cabeçalho `Authorization` |
| does not add a header without a session | Sem sessão, o pedido vai sem cabeçalho |
| warns the app when the session expired (401 with a token) | Um 401 com token avisa a aplicação de que a sessão expirou |
| accepts 204 responses without a body | Uma resposta 204 sem corpo não dá erro |

</details>

<details>
<summary><code>api/quizApi.test.js</code> · 4 testes</summary>

| Teste | O que verifica |
|---|---|
| uses the same API address as the other files | O quiz usa o mesmo endereço da API que o resto da aplicação |
| sends the answers of the student | As respostas vão no pedido para o aluno certo |
| shows the message sent by the API | Quando a API falha, aparece a mensagem que ela enviou |
| uses a clear message when the API does not send one | Sem mensagem da API, aparece um texto claro em vez de um erro técnico |

</details>

<details>
<summary><code>api/groupApi.test.js</code> · 11 testes</summary>

Pedidos dos grupos (#106): o formato do backend do admin (#69) e as rotas da área do docente.

| Teste | O que verifica |
|---|---|
| shows the latest generation by default, with the groups in order | A lista de grupos de todas as gerações do #69 passa a uma geração (a mais recente), com os grupos por número |
| opens an older generation | Pedir a geração 1 mostra só os grupos dela |
| handles a context without groups | Um contexto sem grupos dá uma geração vazia, sem erro |
| converts the groups of a context into one generation | `GET /api/group-contexts/7/groups` devolve a geração pedida |
| converts the new generation | A resposta de `/generate` também é convertida |
| reloads the groups after a swap to show the new averages | Depois da troca (#112) volta a pedir os grupos, por isso as médias novas vêm sempre do backend |
| explains that the swap is not available yet when the endpoint does not exist | Enquanto o endpoint da troca não existir (404), aparece "A troca de alunos ainda não está disponível." |
| uses the routes of the unit | Contextos, criar, gerar e consultar usam `/api/teacher/course-units/10/group-contexts` |
| creates, edits and deletes groups with the chosen students | Criar (`POST`), editar (`PUT`) e apagar (`DELETE`) um grupo mandam os alunos escolhidos |
| shows the message of the backend when a rule fails | Um 409 mostra a mensagem do backend (ex.: aluno já noutro grupo) |
| uses a clear message for a unit of another teacher | Um 403 sem mensagem dá "Só podes gerir grupos das tuas unidades curriculares." |

</details>

<details>
<summary><code>components/AcademicHistory.test.jsx</code> · 5 testes</summary>

| Teste | O que verifica |
|---|---|
| shows every attempt with UC name, grade and status, ordered by school year | Todas as tentativas aparecem, com UC, nota e estado, por ano letivo |
| registers an enrollment with POST and notifies the parent | Registar uma inscrição faz `POST` e avisa o ecrã que contém o histórico |
| shows the validation error returned by the API | O erro de validação da API aparece no formulário |
| sends no grade for an enrollment in progress | Uma inscrição "em curso" vai sem nota |
| shows an error when the history cannot be loaded | Se o histórico não carrega, aparece um erro |

</details>

<details>
<summary><code>components/CompetencyProfile.test.jsx</code> · 9 testes</summary>

| Teste | O que verifica |
|---|---|
| shows each competency with its level, origin and the quiz weight | Cada competência mostra nível, origem e peso do quiz |
| explains a level with the UCs, grades, weights and shares | A explicação de um nível lista as UCs, notas, pesos e percentagens |
| shows "Sem dados" with a suggested action | Competência sem dados mostra "Sem dados" e o que fazer a seguir |
| asks for the initial quiz when it is missing | Sem quiz, o perfil pede para o fazer |
| reloads the profile when refreshKey changes | O perfil volta a carregar quando há dados novos |
| shows the API error when the student does not exist | Aluno que não existe mostra o erro da API |
| talks about "this student" when a teacher is viewing the profile | Para o docente o texto fala "deste aluno" em vez de "tu" |
| says there is no quiz when the student never did it | Perfil só com notas diz que o aluno não fez o quiz (#89) |
| says the quiz no longer counts after 6+ UCs when the quiz was done | Com 6 ou mais UCs, diz que o quiz já não conta (#89) |

</details>

<details>
<summary><code>components/CourseUnitAssignments.test.jsx</code> · 6 testes</summary>

| Teste | O que verifica |
|---|---|
| shows the teachers and the enrolled students of the chosen unit | Mostra os docentes e os alunos da UC escolhida |
| assigns a teacher to the unit (R2) | O admin associa um docente à UC |
| only offers students that are not enrolled yet and enrolls them (R1) | Só aparecem para inscrever alunos que ainda não estão na UC |
| removes an enrolled student | Remover um aluno inscrito |
| shows the backend error, e.g. a duplicate enrollment | Erros do backend, como uma inscrição repetida, aparecem no ecrã |
| creates a teacher account | Criar uma conta de docente |

</details>

<details>
<summary><code>components/HealthStatus.test.jsx</code> · 2 testes</summary>

| Teste | O que verifica |
|---|---|
| shows UP when the backend answers | Com o backend ligado, aparece UP |
| shows an error when the backend is down | Com o backend em baixo, aparece um erro |

</details>

<details>
<summary><code>components/StudentManager.test.jsx</code> · 8 testes</summary>

| Teste | O que verifica |
|---|---|
| lists the students returned by the API | Lista os alunos que a API devolve |
| creates a student and adds it to the list | Criar um aluno junta-o à lista |
| shows the validation error returned by the API | O erro de validação da API aparece |
| shows a clear message for duplicates when the API sends no text | Num duplicado sem mensagem da API, aparece um texto claro |
| asks for an initial password of 8+ characters before creating | Só cria com uma palavra-passe de 8 ou mais caracteres |
| sets a new password when editing only if one is typed | Ao editar, a palavra-passe só muda se for escrita uma nova |
| edits a student with PUT | Editar um aluno faz `PUT` |
| shows an error when the list cannot be loaded | Se a lista não carrega, aparece um erro |

</details>

<details>
<summary><code>components/ThemeToggle.test.jsx</code> · 4 testes</summary>

| Teste | O que verifica |
|---|---|
| starts from the system theme when nothing was chosen | Sem escolha guardada, segue o tema do sistema |
| switches to night mode and remembers the choice | Muda para o modo noturno e guarda a escolha |
| applies the stored choice before the app renders | A escolha guardada é aplicada antes de a página aparecer |
| ignores invalid stored values | Um valor guardado inválido é ignorado |

</details>

<details>
<summary><code>groups/GroupContexts.test.jsx</code> · 14 testes</summary>

Ecrã dos contextos e grupos do admin (#74) e troca manual de alunos (#75).

| Teste | O que verifica |
|---|---|
| creates a context with the chosen students and shows the group split | Cria o contexto com os alunos escolhidos e mostra como ficam os grupos |
| blocks an impossible configuration with a clear message | Um número de alunos que não dá grupos de 4 a 5 é bloqueado com uma mensagem clara |
| shows the API error when the backend rejects the generation | Se o backend recusa gerar os grupos, aparece o erro |
| shows the Pix animation for at least 2 s while generating | A animação aparece pelo menos 2 segundos enquanto gera |
| opens a previous generation from the history | Abre uma geração antiga a partir do histórico |
| switches between the generations of a context | Com várias gerações, os botões "Geração 2" e "Geração 1" abrem cada uma (#106) |
| does not show the strongest per area when the backend does not send it | O endpoint do admin (#69) não manda o mais forte por área: a secção não aparece, em vez de dizer "sem dados" em todas as áreas (#106) |
| shows members, average, strongest per area and the gap to the other groups | Cada grupo mostra membros, média, o mais forte por área e a diferença para os outros |
| never shows the grades or levels of other students (RN26) | Nunca aparecem notas nem níveis de outros alunos (RN26) |
| warns when the gap between groups is above the limit | Avisa quando a diferença entre grupos passa o limite |
| swaps two students and shows the recalculated averages | Trocar dois alunos atualiza as médias |
| does not call the API when both students are in the same group | Dois alunos do mesmo grupo não chegam à API |
| warns when the swap leaves the groups more than 0,5 apart | Avisa quando a troca deixa os grupos a mais de 0,5 |
| shows the API error when the swap is rejected | Se a API recusa a troca, aparece o erro |

</details>

<details>
<summary><code>groups/groupPlan.test.js</code> · 14 testes</summary>

| Teste | O que verifica |
|---|---|
| rejects the impossible configurations | Números de alunos que não dão grupos de 4 a 5 são recusados |
| only makes groups of 5 and 4 | Os grupos têm sempre 5 ou 4 alunos |
| handles the 11/12 boundary | O caso de 11 e 12 alunos dá a divisão certa |
| explains the split or why it is impossible | O texto explica a divisão ou porque é impossível |
| uses a comma and one decimal place | Os números aparecem com vírgula e uma casa decimal |
| shows the sign of the gap | A diferença entre grupos mostra o sinal (+ ou −) |
| rounds two opposite gaps to the same size (#106) | Dois grupos com −0,05 e +0,05 (com erro de vírgula flutuante) mostram −0,1 e +0,1, e não 0,0 e +0,1 |
| finds the group of a student | Encontra o grupo de um aluno |
| accepts two students from different groups | Aceita trocar alunos de grupos diferentes |
| asks for both students | Pede os dois alunos antes de trocar |
| rejects two students from the same group | Recusa trocar dois alunos do mesmo grupo |
| rejects a student that is not in any group | Recusa um aluno que não está em nenhum grupo |
| accepts groups of 4 and 5 students | Um grupo feito à mão com 4 ou 5 alunos é aceite (#106) |
| rejects smaller and bigger groups with the chosen size | Com 3 ou 6 alunos aparece "Um grupo tem de ter entre 4 e 5 alunos (escolheste 3)." (#106) |

</details>

<details>
<summary><code>groups/TeacherGroups.test.jsx</code> · 8 testes</summary>

Grupos de uma UC na área do docente (#106). O ecrã é o mesmo do admin, com os pedidos da UC simulados.

| Teste | O que verifica |
|---|---|
| opens a context without groups and creates a group with the unassigned students | Um contexto sem grupos abre na mesma, mostra os alunos sem grupo e deixa criar um grupo com 4 deles |
| does not offer a new group without 4 students without a group | Com menos de 4 alunos sem grupo, a opção "Novo grupo" está desativada |
| shows the statistics of each group (R6) | Cada grupo mostra se está equilibrado, as lacunas e, por área, a média, o mínimo e o máximo, os fortes e quantos alunos há em cada nível |
| removes a student from a group and the student becomes unassigned | Tirar um aluno de um grupo de 5 chama a API e o aluno passa para "Sem grupo" |
| checks the size before calling the backend | Um grupo com 3 alunos dá erro logo no ecrã e não chega à API |
| shows the 409 message when the backend rejects the change | Se o backend recusa (409), aparece a mensagem dele |
| deletes a group | Apagar um grupo chama a API e o grupo desaparece |
| generates the groups of the unit and has no swap panel | Gera os grupos da UC; o docente não tem o painel de troca do admin (ajusta com o editor) |

</details>

<details>
<summary><code>mascot/GroupForming.test.jsx</code> · 6 testes</summary>

| Teste | O que verifica |
|---|---|
| shows a squad of four Pix, one banner per area, and the loading text | A animação mostra quatro Pix, uma bandeira por área e o texto de espera |
| only shows the text when the user prefers reduced motion | Com "reduzir movimento" ligado no sistema, só aparece o texto |
| still renders the lobby when matchMedia is not available | Funciona em browsers sem `matchMedia` |
| keeps the animation visible for the minimum time when the request is fast | Se o pedido é rápido, a animação fica o tempo mínimo |
| hides right away when the request took longer than the minimum | Se o pedido demora mais do que o mínimo, a animação some logo |
| stays hidden if it never started | Se não começou, não aparece |

</details>

<details>
<summary><code>mascot/mascot.test.js</code> · 8 testes</summary>

| Teste | O que verifica |
|---|---|
| uses only the base dino when there is no data | Sem dados, aparece o dinossauro base |
| colours the body with the strongest area and stacks every accessory | A cor vem da área mais forte e os acessórios juntam-se |
| keeps the base colour while no area reaches level 3 | Abaixo do nível 3 em todas as áreas, fica a cor base |
| marks a tie and takes the colour from the first area in order | Num empate, fica marcado e usa a cor da primeira área |
| keeps the plain base dino when every level rounds to 1 | Com tudo no nível 1, fica o dinossauro simples |
| starts with a whole egg | O ovo começa inteiro |
| cracks more as the answers go up | O ovo racha mais à medida que o aluno responde |
| has one sprite per stage | Há uma imagem para cada fase do ovo |

</details>

<details>
<summary><code>student/Login.test.jsx</code> · 4 testes</summary>

| Teste | O que verifica |
|---|---|
| always asks for the password and checks it in the backend | Pede sempre a palavra-passe e quem a valida é o backend |
| shows the error for wrong credentials | Credenciais erradas mostram o erro |
| does not call the backend without user or password | Sem utilizador ou palavra-passe, não faz o pedido |
| no longer has the admin password in the frontend | A palavra-passe do admin já não está no código do frontend |

</details>

<details>
<summary><code>student/StudentQuiz.test.jsx</code> · 2 testes</summary>

| Teste | O que verifica |
|---|---|
| shows one question at a time and cracks the egg as the student answers | Uma pergunta de cada vez, e o ovo racha a cada resposta |
| only lets the egg hatch when every question is answered | O ovo só choca quando todas as perguntas estão respondidas |

</details>

<details>
<summary><code>teacher/TeacherApp.test.jsx</code> · 6 testes</summary>

| Teste | O que verifica |
|---|---|
| lists only the teacher units and opens the first one with its students | Mostra só as UCs do docente e abre a primeira com os alunos |
| shows the stats of the chosen student (profile and read-only history) | Mostra o perfil e o histórico do aluno, sem poder editar |
| shows a clear empty state without units | Docente sem UCs vê uma mensagem clara |
| shows a clear empty state for a unit without students | UC sem alunos mostra uma mensagem clara |
| shows the 403 message from the backend | Um 403 do backend mostra a mensagem dele |
| has a groups section with the contexts of the unit and a logout button (#106) | A secção dos grupos usa os pedidos da UC aberta, só oferece os alunos inscritos nela, e o botão de sair funciona |

</details>

<details>
<summary><code>AdminApp.test.jsx</code> · 1 teste</summary>

| Teste | O que verifica |
|---|---|
| shows the ultra rare admin Pix and lets the admin log out | Mostra o Pix do admin e deixa sair da sessão |

</details>

#### Cobertura dos testes (JaCoCo)

O mesmo `clean test` gera o relatório de cobertura do backend (JaCoCo), sem nenhum comando extra:

```bash
cd backend && ./mvnw clean test      # Windows: mvnw.cmd clean test
# abrir backend/target/site/jacoco/index.html no browser (Windows: start target\site\jacoco\index.html)
```

O relatório mostra a cobertura de linhas e de ramos por pacote e por classe. A medição inicial, as classes mais fracas e a meta estão em [`docs/qualidade/cobertura.md`](docs/qualidade/cobertura.md). O `jacoco.xml` gerado é o que o SonarQube lê para mostrar a cobertura.

#### Testes do `QuizService` (Issue #120)

Testes unitários com Mockito (sem base de dados) em `backend/src/test/java/com/studymatch/service/QuizServiceTest.java`. Cobrem os caminhos de erro do quiz de arranque a frio, que antes não eram testados.

| Cobertura do `QuizService` | Linhas | Ramos |
|---|---|---|
| Antes | 40,7% | 30,0% |
| Depois | **100%** | **100%** |

Com estes testes, a cobertura do projeto passou de 78,7% para 82,4% nas linhas e de 69,5% para 73,8% nos ramos.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `submitQuiz_PedidoNulo_Devolve400` | Submeter o quiz sem pedido | 400 e nada é guardado |
| `submitQuiz_ListaDeRespostasNula_Devolve400` | Pedido sem a lista de respostas | 400 e nada é guardado |
| `submitQuiz_RespostasAMais_Devolve400` | Pedido com 21 respostas (o quiz tem 20) | 400 e nada é guardado |
| `submitQuiz_AlunoInexistente_Devolve404` | Submissão de um aluno que não existe | 404 "Estudante não encontrado" e a submissão não é guardada |
| `submitQuiz_QuizInexistente_Devolve404` | Submissão para um quiz que não existe | 404 "Quiz não encontrado" e a submissão não é guardada |
| `submitQuiz_PerguntaInexistente_Devolve400ComOId` | Resposta a uma pergunta que não existe | 400 com o ID da pergunta na mensagem e nenhuma resposta guardada |
| `submitQuiz_ValorForaDaEscala_Devolve400` | Resposta com valor 6 (a escala é de 1 a 5) | 400 e nenhuma resposta guardada |
| `getAllQuizzes_DevolveOsQuizzesDoRepositorio` | Listar os quizzes | Devolve os quizzes que estão na base de dados |
| `getQuizQuestions_QuizInexistente_Devolve404` | Pedir as perguntas de um quiz que não existe | 404 e as perguntas nem chegam a ser procuradas |
| `getQuizQuestions_DevolvePerguntasPorOrdem` | Pedir as perguntas de um quiz, com e sem o quiz associado | Devolve as perguntas pela ordem do repositório |
| `calculateResults_CalculaAMediaPorArea` | Resultado de uma submissão com respostas de duas áreas | Média por área: Programação (5, 4, 3) = 4,0 e Organização (1, 2) = 1,5 |
| `calculateResults_SemRespostas_DevolveMapaVazio` | Resultado de uma submissão sem respostas | Mapa vazio, sem erro |
| `getLatestSubmission_AlunoInexistente_Devolve404` | Última submissão de um aluno que não existe | 404 e as submissões nem chegam a ser procuradas |
| `getLatestSubmission_AlunoSemSubmissoes_Devolve404` | Última submissão de um aluno que nunca fez o quiz | 404 "Nenhuma submissão encontrada para o estudante com ID 1" |
| `getLatestResults_UsaASubmissaoMaisRecente` | Resultados do aluno quando há várias submissões | Usa só a submissão mais recente (média 3,0 a partir de 2 e 4) |

Para gerar o artefacto do backend (`backend/target/backend-*.jar`):

```bash
cd backend && ./mvnw clean package   # Windows: mvnw.cmd clean package
```

#### Testes da autenticação e das atribuições (Issue #122)

Testes que cobrem os ramos que faltavam no acesso aos dados dos estudantes, no login e nas atribuições feitas pelo admin. São testes unitários com Mockito, exceto o `SecurityAccessTest`, que arranca o backend completo com a base H2.

| Classe | Antes (linhas / ramos) | Depois (linhas / ramos) |
|---|---|---|
| `StudentAccess` | 85,7% / 60,0% | **100% / 100%** |
| `AuthService` | 94,6% / 66,7% | **100% / 87,5%** |
| `CourseUnitAssignmentService` | 86,8% / 65,4% | **100% / 96,2%** |
| `SecurityConfig` | 87,7% / 50,0% | **100%** / 50,0% |

No `SecurityConfig` fica por cobrir um único ramo: o `parseId` receber `null`. Isso não acontece na prática, porque a regra só se aplica a URLs com o `{studentId}`. Com estes testes, a cobertura do projeto passou de 78,7% para 80,4% nas linhas e de 69,5% para 76,1% nos ramos.

**`StudentAccessTest`** (`security/`): quem pode ver e alterar os dados de um estudante (RN05, RN16).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `currentUserIsNullWithoutASession` | Pedido sem sessão | Não há utilizador atual (`null`) |
| `currentUserIsNullWhenThePrincipalIsNotAnAuthenticatedUser` | Sessão cujo utilizador não é uma conta do StudyMatch | Não há utilizador atual (`null`) |
| `currentUserReturnsTheLoggedInUser` | Sessão de um aluno | Devolve o aluno da sessão |
| `nobodySeesAStudentWithoutASessionOrWithoutAnId` | Ver um aluno sem sessão, ou sem indicar o ID | Acesso recusado, sem consultar as UCs do docente |
| `theAdminSeesEveryStudent` | O admin a ver alunos diferentes | Acesso permitido a todos |
| `aStudentOnlySeesTheirOwnData` | Um aluno a ver os seus dados e os de outro | Só vê os seus |
| `aTeacherOnlySeesStudentsOfTheirUnits` | Um docente a ver um aluno da sua UC e um de fora | Só vê o aluno da sua UC |
| `onlyTheAdminAndTheStudentThemselvesCanEdit` | Alterar dados como admin, como o próprio aluno, como outro aluno e sem sessão | Só o admin e o próprio aluno podem alterar |
| `aTeacherCannotEditEvenAStudentOfTheirUnit` | Um docente a alterar dados de um aluno | Recusado, mesmo que o aluno esteja na sua UC |
| `isSelfOnlyForTheStudentWithTheSameId` | "É o próprio aluno?" com o ID certo, sem ID, sem sessão e para o admin | Só é verdade para o aluno com o mesmo ID |

**`AuthServiceTest`** (`service/`): testes novos do login, do registo e do logout.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `aLoginWithoutDataIsRejectedWithoutLookingForTheAccount` | Login sem utilizador nem palavra-passe | 401, sem procurar a conta na base de dados |
| `aStudentWithoutAnAccountCannotLogInWithTheEmail` | Aluno que existe mas ainda não tem conta a entrar com o email | 401 |
| `anEmptyRegistrationIsRejected` | Registo sem dados | 400 e o aluno não é criado |
| `aRegistrationIsRejectedWhenTheStudentNumberAlreadyHasAnAccount` | Registo com um número de estudante que já tem conta | 409 e a conta não é guardada |
| `logoutInvalidatesTheToken` | Terminar a sessão | O token deixa de ser válido |

**`CourseUnitAssignmentServiceTest`** (`service/`): testes novos das atribuições do admin (R1, R2).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `listsTheTeacherAccounts` | Listar as contas de docente | Devolve os docentes com o utilizador certo |
| `aTeacherNeedsAUsernameAndAName` | Criar um docente sem dados, com o utilizador em branco ou sem nome | 400 e a conta não é guardada |
| `nullIdsAreTreatedAsNotFound` | Pedidos com o ID da UC, do docente ou do aluno em falta | 404 |
| `removesAnAssignedTeacherAndFailsIfNotAssigned` | Remover um docente associado à UC e um que não está | O primeiro é removido; o segundo dá 404 "Este docente não está associado a esta UC." |
| `theAssignmentsListTheTeachersAndTheEnrolledStudents` | Consultar as atribuições de uma UC | Devolve o docente e o aluno inscritos |

**`SecurityAccessTest`** (`security/`, backend completo) e **`SecurityConfigTest`** (`config/`): regras do Spring Security.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `aStudentIdThatIsNotANumberIsDenied` | Um aluno a pedir `/api/students/abc` e `/api/students/abc/profile` | 403 |
| `loadsTheAccountWithItsHashAndRole` | Carregar uma conta da tabela `app_users` | Utilizador, hash da palavra-passe e role (`ROLE_DOCENTE`) certos |
| `anUnknownUsernameIsNotFound` | Carregar um utilizador que não existe | `UsernameNotFoundException` |

#### Regras e estatísticas dos grupos de uma UC (Issue #106)

Primeira parte da #106: as regras de criar e editar grupos à mão (R4, R5) e as estatísticas por grupo (R6). Estão no pacote `grouping`, em Java puro, sem Spring nem base de dados. Assim o service dos grupos (#69) só tem de ir buscar os dados aos repositórios e chamar estas classes, e a UI não fica presa ao algoritmo.

- `GroupMembershipRules.requireTeacherOfUnit`: a UC tem de ser do docente. Se não for, dá `GroupAccessDeniedException` (o service responde **403**).
- `GroupMembershipRules.validateMembers`: valida a lista final de membros de um grupo. Os alunos não podem estar repetidos, têm de estar inscritos na UC e não podem estar noutro grupo do mesmo contexto, e o tamanho tem de respeitar os limites. Se alguma regra falhar, dá `GroupMembershipConflictException` (o service responde **409**).
- `GroupSizeLimits`: o tamanho dos grupos é de 4 a 5 alunos por omissão e pode ser configurado por contexto.
- `GroupStatistics.ofAll`: calcula, para cada grupo, o nº de membros, a média, a diferença para os outros grupos, se está equilibrado (|diferença| ≤ 0,5) e as lacunas (áreas sem ninguém com nível ≥ 3,5). Por competência (`AreaStatistics`) dá a média, o mínimo, o máximo, o nº de alunos fortes e a distribuição pelos níveis 1 a 5. A média do grupo usa as mesmas regras do algoritmo: um aluno sem dados conta como 3,0.

São classes novas, por isso não há cobertura "antes".

| Classe | Linhas | Ramos |
|---|---|---|
| `GroupMembershipRules` | **100%** (36/36) | **100%** (22/22) |
| `GroupStatistics` | **100%** (50/50) | **100%** (32/32) |
| `AreaStatistics` | **100%** (7/7) | **100%** (4/4) |
| `GroupSizeLimits` | **100%** (8/8) | **100%** (8/8) |

Com estes testes, a cobertura do projeto passou de 88,9% para 89,8% nas linhas e de 82,4% para 84,9% nos ramos.

**`GroupMembershipRulesTest`** (`grouping/`, unitário): regras R4 e R5.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `aTeacherManagesGroupsOfTheirUnit` | Um docente a gerir grupos de uma UC sua | Aceite |
| `aTeacherCannotManageGroupsOfAnotherUnit` | Um docente a gerir grupos de uma UC de outro docente, ou sem UC | 403 "Só pode gerir grupos das suas unidades curriculares." |
| `aValidNewGroupIsAccepted` | Grupo novo com 4 e com 5 alunos inscritos e sem grupo | Aceite |
| `aStudentNotEnrolledIsRejected` | Grupo com um aluno que não está inscrito na UC | 409 "O aluno 99 não está inscrito nesta UC." |
| `aStudentAlreadyInAnotherGroupIsRejected` | Pôr num grupo novo (ou no grupo 2) um aluno que já está no grupo 1 do mesmo contexto | 409 "O aluno 4 já está no grupo 1 deste contexto." |
| `editingAGroupKeepsItsOwnMembers` | Editar o grupo 1 mantendo os seus membros e juntando um aluno sem grupo | Aceite (os membros do próprio grupo não contam como duplicados) |
| `repeatedOrNullStudentsAreRejected` | Lista com o mesmo aluno duas vezes, ou com um valor vazio | 409 "O aluno 3 aparece mais de uma vez no grupo." |
| `sizesOutsideTheDefaultLimitsAreRejected` | Grupos de 3 e de 6 alunos com os limites de omissão | 409 "Um grupo tem de ter entre 4 e 5 alunos (este teria 3)." |
| `sizeIsConfigurablePerContext` | Contexto com grupos de 2 a 3 alunos | Grupo de 2 aceite, grupo de 4 recusado |
| `invalidLimitsAreRejected` | Limites de omissão, mínimo 0 e máximo menor do que o mínimo | Omissão 4–5; os limites inválidos dão erro |
| `missingInputsAreProgrammingErrors` | Chamar as regras sem a lista de UCs, de alunos ou de limites | `NullPointerException` (erro do código, não do utilizador) |

**`GroupStatisticsTest`** (`grouping/`, unitário): estatísticas por grupo (R6).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `countsMembersAndAverage` | Um grupo de 5 alunos com médias 4, 2, 3, 3 e 3 | 5 membros, média 3,0, diferença 0, equilibrado |
| `areaStatistics` | ORG com níveis 5,0; 3,5; 1,0 e 2,4, e PROG com um aluno sem dados | ORG: média 2,975, mín. 1,0, máx. 5,0, 2 fortes, distribuição 1/1/0/1/1. PROG só conta os 3 alunos com dados |
| `gapsAreAreasWithoutAStrongMember` | Grupo forte só em ORG (4,0) e EQUIPA (3,5); TEMPO no máximo 3,4 | Lacunas: TEMPO e PROG |
| `anAreaWithoutDataIsEmpty` | Grupo em que ninguém tem dados em EQUIPA | Média, mín. e máx. vazios; EQUIPA aparece como "sem dados" e como lacuna |
| `gapToOthersAndBalance` | Três grupos com médias 4,0; 3,0 e 3,5 | Diferenças +0,75, −0,75 e 0; só o terceiro está equilibrado |
| `aGapOfExactlyHalfIsBalanced` | Dois grupos com médias 3,5 e 3,0 | Diferença 0,5, ainda equilibrado (limite incluído) |
| `aStudentWithoutDataCountsAsNeutral` | Grupo com três alunos de nível 5 e um sem dados | Média do grupo (5 + 5 + 5 + 3) / 4 = 4,5; nas áreas só contam 3 alunos com dados |
| `invalidInputIsRejected` | Sem competências, com um grupo vazio ou com um grupo em falta | Erro |
| `noGroupsGivesAnEmptyList` | Contexto sem grupos | Lista vazia |

#### Grupos de uma UC na área do docente (Issue #106, 2.ª parte)

Segunda parte da #106: as regras e as estatísticas da 1.ª parte passam a estar ligadas à API e à área do docente. O docente cria contextos numa UC sua (US10), gera grupos (US11), vê as estatísticas de cada grupo (R6) e cria, edita ou apaga grupos à mão (R4, R5).

**Base de dados.** O `V8__add_course_unit_to_group_contexts.sql` junta a coluna `course_unit_id` à tabela `group_contexts`. Aceita `NULL`, por isso os contextos do admin (#69) não mudam. Tem de ser corrido no Supabase antes de arrancar o backend (`ddl-auto=validate`). O `U8` reverte.

**API** (`TeacherGroupService` e `TeacherGroupController`), em `/api/teacher/course-units/{id}/group-contexts`, só para o DOCENTE:

| Pedido | O que faz | Erros |
|---|---|---|
| `GET` | Contextos da UC, com o nº de alunos e a geração atual | 403 UC de outro docente (R4), 404 UC que não existe |
| `POST` | Cria um contexto com alunos inscritos na UC (US10) | 400 sem nome ou sem alunos, 409 aluno não inscrito ou repetido |
| `POST /{contextId}/generate` | Gera os grupos com o algoritmo do #69/#71 (US11) | 400 configuração impossível |
| `GET /{contextId}/groups` | Grupos da geração mais recente, estatísticas de cada um (R6) e alunos sem grupo | 404 contexto de outra UC |
| `POST /{contextId}/groups` | Cria um grupo à mão com alunos sem grupo | 409 (R4, R5) |
| `PUT /{contextId}/groups/{groupId}` | Muda os membros de um grupo; quem sai fica sem grupo | 409 (R4, R5) ou grupo de uma geração antiga |
| `DELETE /{contextId}/groups/{groupId}` | Apaga o grupo; os alunos ficam sem grupo | 404 |

Depois de cada alteração, a média e a diferença de cada grupo são recalculadas e guardadas, por isso o ecrã do admin mostra os mesmos valores. O `/api/group-contexts/**` passou a ser só do admin: esses endpoints não confirmam a UC, e um docente podia usá-los para gerir contextos de outra UC.

**Ecrã.** Área do docente → separador *Grupos*. É o mesmo ecrã do admin (`GroupContexts`), mas com os pedidos da UC, só com os alunos inscritos nela, com as estatísticas por grupo (`GroupStats`) e com o ajuste manual (`GroupEditor`). O ecrã do admin passou a converter as respostas do #69 (uma lista com os grupos de todas as gerações) numa geração de cada vez, com botões para escolher a geração.

| Classe | Antes (linhas / ramos) | Depois (linhas / ramos) |
|---|---|---|
| `TeacherGroupService` | (nova) | **100%** (177/177) / **100%** (52/52) |
| `TeacherGroupController` | (nova) | **100%** (16/16) / sem ramos |
| `GroupGenerationService` | 20,8% / 40,0% | **86,2% / 76,7%** |
| `GroupContext` | 62,5% / 50,0% | **90,5%** / 50,0% |
| `StudentGroup` | 78,9% / 50,0% | **95,5%** / 50,0% |

O `GroupGenerationService` (#69) subiu porque o teste do fluxo completo gera grupos a sério na H2. Com estes testes, a cobertura do projeto passou de 84,7% para **92,4%** nas linhas e de 83,8% para **87,7%** nos ramos.

**`TeacherGroupServiceTest`** (`service/`, unitário com Mockito): acesso, regras dos membros e estatísticas.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `listsTheContextsOfTheUnitWithTheStudentCountAndTheGeneration` | Listar os contextos de uma UC do docente | Nome, UC, 9 alunos e geração 2 |
| `aUnitThatDoesNotExistGives404` | Pedir os contextos de uma UC que não existe | 404 |
| `aTeacherCannotManageGroupsOfAnotherUnit` | Docente a criar um grupo numa UC que não é sua (R4) | 403 "Só pode gerir grupos das suas unidades curriculares." e nada é procurado nem guardado |
| `aContextOfAnotherUnitIsNotFound` | Abrir um contexto que não é desta UC | 404 |
| `createsAContextInTheUnitWithTheEnrolledStudents` | Criar um contexto com 5 alunos inscritos e o nome com espaços | Contexto na UC, nome sem espaços, 5 alunos, ainda sem geração |
| `aContextNeedsANameAndStudents` | Criar sem nome, com nome em branco, sem alunos ou sem pedido | 400 e nada é guardado |
| `aContextOnlyAcceptsEnrolledStudentsOnce` | Contexto com um aluno não inscrito, ou com o mesmo aluno duas vezes | 409 "O aluno 99 não está inscrito nesta UC." / "O aluno 1 aparece mais de uma vez no grupo." |
| `generatingUsesTheAlgorithmAndReturnsTheStatistics` | Gerar os grupos | Chama a geração do #69 e devolve os 2 grupos da geração 1 |
| `withoutGroupsEveryStudentIsUnassigned` | Contexto ainda sem grupos | Sem geração, os 9 alunos sem grupo, limite 0,5 |
| `eachGroupHasItsStatistics` | Grupo 1 (5 alunos, ORG 4 e PROG 2) e grupo 2 (4 alunos, ORG 2 e PROG 5) | Médias 3,0 e 3,5, diferença −0,5 (equilibrado, limite incluído), lacunas PROG e ORG, mais forte em ORG "Aluno 1" |
| `groupsAboveTheLimitAreNotBalanced` | Dois grupos com médias 5,0 e 1,0 | Diferença 4,0: nem o contexto nem o grupo 1 estão equilibrados |
| `withoutCompetenciesTheStatisticsCannotBeCalculated` | Pedir estatísticas sem competências na base de dados | 400 |
| `aStudentAlreadyInAnotherGroupOfTheContextIsRejected` | Pôr no grupo 2 o aluno 1, que já está no grupo 1 (R5) | 409 "O aluno 1 já está no grupo 1 deste contexto." e nada muda |
| `aNewGroupWithStudentsThatAlreadyHaveAGroupIsRejected` | Grupo novo com alunos que já estão no grupo 2 | 409 "O aluno 6 já está no grupo 2 deste contexto." |
| `aGroupWithAStudentNotEnrolledOrOutsideTheLimitsIsRejected` | Grupo com um aluno não inscrito, e grupo de 3 | 409 com a mensagem de cada regra |
| `aGroupRequestNeedsTheListOfStudents` | Criar um grupo sem corpo ou sem a lista | 400 |
| `aGroupOfAnotherContextIsNotFound` | Apagar um grupo de outro contexto, ou que não existe | 404 e nada é apagado |
| `onlyTheLatestGenerationCanBeChanged` | Editar um grupo da geração 1 quando já há a geração 2 | 409 |
| `theFirstGroupStartsGeneration1AndAddsMissingStudentsToTheContext` | Primeiro grupo de um contexto, com um aluno inscrito na UC que ainda não era elegível | Grupo 1 da geração 1; o aluno passa a ser elegível no contexto e os 5 membros são guardados |
| `editingAGroupOnlyRemovesWhoLeavesAndAddsWhoEnters` | Tirar o aluno 5 do grupo 1 | Só o aluno 5 é apagado, ninguém é inserido, e as médias são guardadas |

**`TeacherGroupControllerTest`** (`controller/`, web com o Spring Security).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `withoutASessionGives401` | Pedido sem sessão | 401 e o service nem é chamado |
| `studentsCannotManageGroups` | Pedido com sessão de aluno | 403 |
| `theAdminUsesTheGroupsWithoutUnitAndNotThisRoute` | Pedido com sessão de admin | 403 (o admin usa `/api/group-contexts`) |
| `listsTheContextsOfTheUnit` | `GET` como docente | 200 com o nome, 9 alunos e a geração 1 |
| `createsAContextWith201` | `POST` de um contexto | 201 |
| `returnsTheGroupsWithTheirStatistics` | `GET .../groups` | JSON com o limite 0,5, os membros, as lacunas, as áreas com a distribuição, o mais forte e os alunos sem grupo |
| `generatesCreatesEditsAndDeletesGroups` | `POST generate`, `POST`, `PUT` e `DELETE` de um grupo | 200, 201, 200 e 200 |
| `aUnitOfAnotherTeacherGives403WithTheMessage` | O service recusa a UC (R4) | 403 com a mensagem |
| `aBrokenMembershipRuleGives409WithTheMessage` | O service recusa os membros (R5) | 409 com `status` e `message` |
| `anImpossibleConfigurationGives400WithTheMessage` | O algoritmo recusa 6 alunos | 400 com a mensagem |

**`TeacherGroupFlowTest`** (`security/`, backend completo com a H2): pedidos reais, do login ao grupo editado.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `aTeacherCreatesGeneratesEditsAndDeletesTheGroupsOfTheirUnit` | O docente cria um contexto com 9 alunos inscritos, gera, tenta pôr um aluno em dois grupos, muda um aluno de grupo, apaga um grupo e cria outro | Grupos de 5 e 4 com estatísticas; 409 no aluno repetido; os tamanhos e os alunos sem grupo certos em cada passo; as médias do docente e do admin batem certo |
| `aStudentNotEnrolledInTheUnitCannotJoinAContext` | Contexto com um aluno que não está inscrito na UC | 409 "O aluno … não está inscrito nesta UC." |
| `anImpossibleNumberOfStudentsGives400` | Gerar grupos com 6 alunos | 400 com a mensagem do algoritmo |
| `aTeacherCannotUseTheGroupsWithoutUnit` | Docente e admin em `GET /api/group-contexts` | 403 para o docente, 200 para o admin |

Os testes do frontend estão em `groups/TeacherGroups.test.jsx`, `api/groupApi.test.js` e nos testes novos de `GroupContexts`, `groupPlan` e `TeacherApp` (ver a lista do frontend acima).

**O que fica de fora:** a troca de dois alunos num só passo é a #112 (backend). Na área do docente, um aluno muda de grupo saindo de um e entrando no outro. O tamanho dos grupos fica em 4–5 (ADR-003 D1), porque o algoritmo só faz grupos de 4 e 5. A 3.ª parte (abaixo) deixa o docente escolher o máximo de alunos por grupo.

#### Histórico académico: apagar inscrições e plano de estudos (Issue #139)

O admin pode apagar uma inscrição registada por engano, e cada UC passa a só aceitar inscrições no semestre em que existe no plano de estudos de Engenharia Informática.

**Base de dados.** O `V9__insert_study_plan.sql` põe no código o plano de estudos completo: as 30 UCs dos três anos, com ECTS, ano e semestre, e os pesos de cada UC nas quatro competências do perfil. As UCs do `V3` mantêm o código, para as inscrições que já existem continuarem ligadas: `PROG1` passa a *Algoritmia e Programação* (7 ECTS) e `BD` passa para o 2.º semestre do 2.º ano, como no plano. Usa `ON CONFLICT`, por isso pode ser corrido mais de uma vez. O `U9` reverte. Os pesos das UCs novas são uma proposta e podem ser afinados pela equipa.

**API.**

| Pedido | O que faz | Erros |
|---|---|---|
| `DELETE /api/students/{id}/enrollments/{enrollmentId}` | Apaga a inscrição (só o ADMIN). As tentativas que ficam nessa UC são renumeradas (1, 2, 3…) | 403 aluno ou docente, 404 inscrição de outro aluno ou que não existe |
| `POST /api/students/{id}/enrollments` | Passa a recusar uma UC no semestre errado | 400 "Bases de Dados é do 2.º semestre, não do 1.º." |

O `EnrollmentService` faz `flush()` depois de apagar e antes de renumerar: sem isso, o Hibernate faria primeiro os `UPDATE` e só depois o `DELETE`.

**Ecrã.** Admin → *Estudantes* → histórico académico: cada linha tem um botão *Apagar*, que pede confirmação na própria linha (*Confirmar* / *Cancelar*, sem janelas do browser). Depois de apagar, o histórico e o perfil voltam a ser lidos. No formulário *Nova inscrição*, o semestre vem antes da UC e só aparecem as UCs desse semestre, agrupadas por ano. Se o semestre mudar, a UC escolhida do outro semestre é limpa. O aluno e o docente veem o histórico sem botões (`readOnly`).

| Classe | Antes (linhas / ramos) | Depois (linhas / ramos) |
|---|---|---|
| `EnrollmentService` | 83,6% / 68,4% | **87,3%** (69/79) / **73,9%** (34/46) |
| `EnrollmentController` | 100% (5/5) / sem ramos | **100%** (7/7) / sem ramos |

No projeto todo, a cobertura passa de 92,5% para **92,7%** nas linhas (1588/1713) e de 87,7% para **87,9%** nos ramos (465/529).

**`EnrollmentDeletionServiceTest`** (`service/`, unitário com Mockito).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `deletingFlushesBeforeRenumberingTheAttemptsThatRemain` | Apagar a 2.ª de três tentativas | As tentativas 1 e 3 passam a 1 e 2; a ordem é `delete` → `flush` → `saveAll` |
| `anEnrollmentOfAnotherStudentIsNotFound` | Apagar, através da Ana, uma inscrição do Rui | 404 e nada é apagado |
| `anUnknownEnrollmentIsNotFound` | Apagar uma inscrição que não existe | 404 |
| `aCourseUnitOfTheSecondSemesterRefusesTheFirst` | Inscrever em Bases de Dados (2.º semestre) no 1.º | 400 "Bases de Dados é do 2.º semestre, não do 1.º." e nada é guardado |
| `aCourseUnitWithoutSemesterAcceptsBoth` | UC sem semestre definido | A inscrição é aceite no 2.º semestre |

**`EnrollmentDeletionFlowTest`** (`security/`, backend completo com a H2).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `theAdminDeletesAnAttemptAndTheOtherAttemptsAreRenumbered` | O admin regista três tentativas e apaga a 2.ª | 204; ficam duas, com as tentativas 1 e 2; apagar outra vez dá 404 |
| `anEnrollmentOfAnotherStudentCannotBeDeletedThroughThisStudent` | Apagar a inscrição do Rui pelo URL da Ana | 404 e a inscrição do Rui continua lá |
| `onlyTheAdminCanDeleteEnrollments` | O próprio aluno, o docente e um pedido sem sessão | 403, 403 e 401; a inscrição continua lá |
| `aCourseUnitOnlyAcceptsEnrollmentsInItsSemester` | UC do 1.º semestre no 2.º e UC do 2.º no 1.º | 400 com a mensagem de cada UC; no semestre certo dá 201 |

**`AcademicHistoryDelete.test.jsx`** (`components/`, frontend).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `asks for confirmation in the row, deletes and reloads the renumbered history` | *Apagar* → *Confirmar* | Só apaga depois de confirmar; mostra "Inscrição apagada…", o histórico renumerado e chama o `onChange` |
| `cancels without deleting` | *Apagar* → *Cancelar* | Nada é apagado e as linhas ficam |
| `shows the error from the API and keeps the row` | A API responde 403 | Mostra a mensagem e a linha fica |
| `has no delete button when read only (student and teacher)` | Histórico em `readOnly` | Sem botões nem coluna de ações |
| `groups the units of one semester by curricular year` | `unitsOfSemester` | UCs do semestre escolhido, por ano curricular |
| `keeps units without a semester in both` | UC sem semestre | Aparece nos dois semestres |
| `only offers the units of the chosen semester and clears a unit of the other one` | Mudar de semestre com uma UC escolhida | Só as UCs desse semestre, em grupos "1.º ano"/"2.º ano"; a UC do outro semestre é limpa |
| `sends the unit and the semester chosen` | Registar uma inscrição no 2.º semestre | O pedido leva a UC 3, o semestre 2 e a nota 15 |


#### Trabalho, alunos por grupo e Projetos do aluno (Issue #106, 3.ª parte, e Issue #137)

Cada contexto de grupos passa a ser também o **trabalho**: o docente escreve o enunciado (ou importa-o de um documento), marca a data de entrega e escolhe quantos alunos quer por grupo (R5: "tamanho 4–5 por omissão, configurável por contexto"). No separador **Projetos**, cada aluno vê os projetos das cadeiras em que está inscrito, o lobby do seu grupo, porque ficou nele, sugestões e uma notificação quando há novidades.

**Base de dados.** O `V10__add_work_info_to_group_contexts.sql` junta à tabela `group_contexts` as colunas `description` (`TEXT`), `due_date` (`DATE`) e `group_size` (`INTEGER`, de 2 a 10, ou `NULL` para equilibrado). Junta também `updated_at`, que muda sempre que o trabalho ou os grupos mudam (é o que acende a notificação do aluno). O `V11__create_student_project_views.sql` cria a tabela `student_project_views` (aluno, contexto e quando o abriu). Os dois têm de ser corridos no Supabase antes de arrancar o backend (`ddl-auto=validate`). O `U10` e o `U11` revertem.

**Alunos por grupo.** Sem escolha, fica como antes: grupos de 4 ou 5 (ADR-003 D1). Com um máximo *N*, o `SnakeGroupFormation.planSizes(n, N)` faz ⌈n/N⌉ grupos, o mais iguais possível, sem nenhum passar de *N* (13 alunos com máximo 5 → 5 + 4 + 4). A serpentina e a melhoria da complementaridade (#71) não mudam, porque só trocam alunos entre grupos e por isso mantêm os tamanhos. No ajuste manual, com um máximo escolhido, um grupo pode ter de 1 a *N* alunos (`GroupSizeLimits.forGroupSize`). O `GroupFormation` ganhou um método `default`, para as outras estratégias e os testes do #69 continuarem a funcionar sem mudanças.

**API.**

| Pedido | O que faz | Erros |
|---|---|---|
| `POST /api/teacher/course-units/{id}/group-contexts` | Aceita também `groupSize` | 400 fora de 2–10 |
| `PUT /api/teacher/course-units/{id}/group-contexts/{contextId}` | Guarda o nome, o enunciado, a data de entrega e o `groupSize`; vale para a próxima geração | 400 sem nome, nome com mais de 255 carateres, enunciado com mais de 50 000 ou tamanho fora de 2–10; 403/404 como os outros |
| `POST /api/teacher/documents/text` (multipart, `file`) | Devolve o texto de um PDF (Apache PDFBox), Word `.docx` ou `.txt`/`.md`. Não guarda nada | 400 formato não suportado, ficheiro vazio, partido, protegido por palavra-passe ou sem texto (PDF digitalizado); 413 acima de 10 MB |
| `GET /api/students/{id}/projects` | As UCs em que o aluno está inscrito, cada uma com os seus projetos (e "outros projetos" sem UC). Em cada projeto: enunciado, entrega, tamanho, se tem novidades (`unread`) e o grupo da geração mais recente, com a área mais forte de cada membro, as áreas do grupo, porque ficou nele e sugestões. Traz também `unreadCount` | 403 outro aluno, 404 aluno que não existe |
| `POST /api/students/{id}/projects/{contextId}/seen` | O aluno abriu o projeto: deixa de ser novo até o docente o mudar outra vez | 403 se não é o próprio aluno, 404 projeto em que não está |

O `.docx` é lido sem bibliotecas extra: é um zip, e o texto está nos `w:t` do `word/document.xml`. O XML é lido com StAX sem DTD nem entidades externas (proteção contra XXE), e com um limite de tamanho (proteção contra *zip bombs*).

**Ecrãs.**
- Docente → separador novo *Trabalho*: lista dos trabalhos da UC e um editor com o nome, a data de entrega, os alunos por grupo e o enunciado. *Importar PDF, Word ou TXT* põe o texto do ficheiro no editor, para o docente o rever antes de *Guardar* (com *Desfazer*). Um trabalho novo criado aqui fica com todos os alunos inscritos.
- Docente → *Grupos*: o formulário *Novo contexto* e o contexto aberto têm o seletor *Alunos por grupo* (*Equilibrado (4 ou 5)* ou *Até N por grupo*), e o plano de grupos é calculado com o máximo escolhido.
- Aluno → separador novo *Projetos*, com um contador vermelho de novidades (como nas mensagens):
  - à esquerda, as cadeiras em que está inscrito (por ano e semestre), cada uma com os seus projetos, o contador dessa cadeira e um ponto azul nos projetos que ainda não abriu ou que mudaram;
  - a data de entrega tem cor: **vermelha** até 3 dias, **amarela** até 7 e **verde** com mais tempo (cinzenta se o prazo já passou);
  - ao abrir um projeto: o **lobby do grupo**, em que os Pix dos membros caem um a um no lobby, cada um à frente da bandeira da sua área mais forte, e ficam "prontos" (o próprio aluno com a etiqueta "Tu");
  - por baixo, *Porque ficaste neste grupo*, *Competências do grupo* (quem é o mais forte em cada área e o nível do próprio aluno), *Sugestões para o grupo* (incluindo uma "Para ti"), os contactos dos colegas e o enunciado.

**Explicação e sugestões** (`ProjectInsights`). A explicação diz como o algoritmo forma os grupos (serpentina e complementaridade), se o grupo ficou equilibrado, o que o aluno traz ao grupo (as áreas em que é o mais forte) e que áreas estão cobertas ou em falta (ninguém com nível 3,5 ou mais). As sugestões dão um papel a quem é o mais forte em cada área (ex.: Programação → "liderar a parte técnica e rever o código"), uma dica para cada área em falta (ex.: Gestão de tempo → "marquem entregas intermédias todas as semanas até 18/12") e, só para o próprio aluno, a sua área mais fraca e com quem a pode trabalhar. Tudo respeita a **RN26**: dos colegas só aparecem a área mais forte e quem é o mais forte em cada área, nunca notas nem níveis (os Pix dos colegas são o da área mais forte, sem os acessórios que mostrariam os outros níveis). Também não se mostram médias do grupo, porque num grupo de 2 deixariam adivinhar o nível do colega.

| Classe | Antes (linhas / ramos) | Depois (linhas / ramos) |
|---|---|---|
| `DocumentTextService` | (nova) | **96,7%** (87/90) / **92,7%** (51/55) |
| `StudentProjectService` | (nova) | **100%** (132/132) / **94,8%** (55/58) |
| `ProjectInsights` | (nova) | **100%** (97/97) / **97,1%** (68/70) |
| `TeacherDocumentController` | (nova) | **100%** (4/4) / sem ramos |
| `StudentProjectController` | (nova) | **100%** (6/6) / sem ramos |
| `TeacherGroupService` | 100% / 100% | 100% (212/212) / 96,1% (73/76) |
| `SnakeGroupFormation` | 100% / 97,6% | 100% (141/141) / **97,9%** (94/96) |
| `GroupFormation` | (sem código) | **100%** (3/3) / **100%** (2/2) |
| `GroupSizeLimits` | 100% / 100% | 100% (9/9) / 100% (10/10) |
| `GroupGenerationService` | 86,2% / 76,7% | **95,4%** (125/131) / **81,2%** (26/32) |
| `GroupContext` | 90,5% / 50,0% | **97,7%** (43/44) / **77,8%** (14/18) |

Os 3 ramos que ficam por cobrir no `TeacherGroupService` são novos e estão todos no `updateContext`: o pedido `null` (pelo HTTP, o Spring responde 400 antes de chegar ao serviço), o pedido sem `name` e um enunciado só com espaços (que é guardado como vazio). A cobertura total do projeto, com estas partes, os chats e a avaliação entre pares, está no fim da secção da #26.

**`ChosenGroupSizeTest`** (`grouping/`, unitário).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `planSizesNeverPassTheMaximumAndAreAsEvenAsPossible` (8 casos) | `planSizes(n, N)` para 13/5, 12/3, 7/3, 7/2, 6/5, 4/10, 1/2 e 20/4 | Ex.: 13/5 → 5 + 4 + 4; a soma é *n*, nenhum grupo passa de *N* e os grupos diferem no máximo 1 aluno |
| `withoutAMaximumTheRuleOfFourOrFiveStays` | `planSizes(n, null)` | Igual a `planSizes(n)`; 7 alunos continua impossível |
| `aMaximumOutsideTwoToTenIsRejected` (5 casos) | Máximo −1, 0, 1, 11 e 50 | Erro "entre 2 e 10" |
| `withoutStudentsThereIsNothingToForm` | 0 alunos com máximo 3 | Configuração impossível |
| `distributeUsesTheChosenMaximumAndPutsEveryStudentInOneGroup` | 13 alunos, até 3 | 5 grupos de no máximo 3, cada aluno num só grupo |
| `formWithAMaximumKeepsTheSizesAfterImprovingComplementarity` | 10 alunos, até 2 | 5 grupos de 2 depois das trocas da complementaridade |
| `formWithoutAMaximumIsTheSameAsBefore` | `form(..., null)` e `form(...)` | Os mesmos grupos |
| `anOldStrategyAcceptsNoMaximumButRefusesAChosenOne` | Método `default` do `GroupFormation` | Sem máximo chama o `form` antigo; com máximo, `UnsupportedOperationException` |
| `theLimitsOfAManualGroupFollowTheChosenMaximum` | `GroupSizeLimits.forGroupSize` | Sem máximo é o `DEFAULT` (4–5); com 3 aceita de 1 a 3 |

**`DocumentTextServiceTest`** (`service/`, unitário; os PDF e `.docx` são criados no próprio teste).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `readsATextFileInUtf8WithoutTheBom` | `.txt` em UTF-8 com BOM | O texto, sem o BOM |
| `readsAnOldWindowsTextFile` | `.TXT` em Windows-1252 | "Aplicação de gestão" com os acentos certos |
| `readsMarkdownAsText` | `.md` | O texto |
| `readsTheParagraphsOfAWordDocument` | `.docx` com três parágrafos, texto partido em vários `w:t`, tabulação, quebra de linha e `&amp;` | Uma linha por parágrafo, `\t`, `\n` e "&" |
| `aWordDocumentWithAnExternalEntityIsNotFollowed` | `.docx` com uma entidade externa (`file:///etc/passwd`) | 400, sem ler o ficheiro (XXE) |
| `readsTheTextOfAPdf` | PDF com uma linha de texto | "Projeto final de QS" |
| `aPdfWithAPasswordIsRefusedWithAClearMessage` | PDF protegido | 400 "…palavra-passe." |
| `aPdfWithoutTextLooksLikeAScan` | PDF sem texto | 400 "…não tem texto…" |
| `brokenFilesGive400` | `.pdf` e `.docx` que não o são | 400 "não é um PDF válido" / "não é um Word (.docx) válido" |
| `aZipWithoutTheWordBodyIsNotAWordDocument` | Zip sem `word/document.xml` | 400 |
| `otherFormatsAreNotSupported` (4 casos) | `.doc`, `.exe`, sem extensão, `.png` | 400 "Formato não suportado…" |
| `anEmptyFileGives400` | Ficheiro vazio, `null` e só espaços | 400 |
| `aVeryLongDocumentIsCutAtTheLimit` | Texto com mais de 50 000 carateres | Cortado em 50 000 e `truncated = true` |
| `normalizeUnifiesLineEndsAndRemovesNoise` | `\r\n`, `\r`, espaços no fim, `\0` e várias linhas em branco | Fins de linha `\n`, no máximo uma linha em branco seguida |
| `theExtensionDecidesTheFormat` | `Enunciado.Final.PDF`, sem extensão, `null` | `pdf`, vazio, vazio |

**`ProjectInsightsTest`** (`grouping/`, unitário). Grupo de exemplo: Ana (forte em Organização, fraca em Programação), Rui (forte em Programação) e Eva (forte em Trabalho em grupo); ninguém forte em Gestão de tempo.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `eachAreaSaysIfItIsCoveredAndWhoIsTheStrongestButOnlyMyLevel` | Áreas do grupo vistas pela Ana | Organização coberta pela Ana (o nível 4,6 é dela); Programação coberta pelo Rui, mas o nível que aparece é o da Ana (1,8), nunca o do Rui (RN26); Gestão de tempo sem ninguém |
| `theReasonsExplainTheAlgorithmTheBalanceWhatIBringAndWhatIsMissing` | As quatro razões | Serpentina; "O teu grupo ficou equilibrado…"; "Trazes ao grupo Organização…"; "…3 de 4 áreas (…); falta alguém forte em Gestão de tempo." |
| `myWeakestAreaIsPairedWithTheStrongestColleagueAndEveryAreaGetsARoleOrATip` | As sugestões, com entrega a 18/12 | Primeiro a pessoal ("…trabalha essa parte com Rui…"); depois "Tu podes coordenar…", a dica de Gestão de tempo "…até 18/12.", o papel do Rui e o da Eva |
| `whenIAmTheStrongestInMyWeakestAreaThereIsNobodyToPairWith` | Grupo sem ninguém forte | "…aproveita este projeto para a treinares."; as outras são só dicas para lacunas |
| `withoutAProfileTheStudentCountedAsNeutralAndHasNoPersonalTip` | Aluno sem quiz nem notas | Razão da média neutra 3,0, sem sugestão pessoal e sem nível |
| `aColleagueWhoIsStrongerEverywhereLeavesMeWithMyBestArea` | Uma colega mais forte em tudo | "A tua área mais forte é Gestão de tempo." e todas as áreas cobertas |
| `theBalanceAndHowTheGroupWasMadeAreDescribed` | Grupo acima, abaixo, único e feito à mão | "…acima…", "…abaixo…", "É o único grupo…", "…formado à mão pelo docente." |
| `anAreaWithoutAKnownRoleOrNameStillGetsATextAndNoNamesUseTheCodes` | Competências desconhecidas e sem nomes | Textos com o código ("…ajudar os colegas em XYZ.", "…dividam esta parte por todos.") |
| `aStudentOutsideTheGroupIsAnError` | Pedir a explicação para quem não está no grupo | Erro |
| `bestAndWeakestAreaUseTheFirstOneOnTies` | Empates e aluno sem dados | A primeira área; `null` sem dados |
| `namesAreJoinedInPortuguese` | `joinNames` | "", "A", "A e B", "A, B e C" |

**`StudentProjectServiceTest`** (`service/`, unitário com Mockito).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `projectsAreGroupedByTheEnrolledUnitsInPlanOrder` | Ana inscrita em QS (3.º ano), POO (1.º) e BD (2.º); um projeto de QS, um sem UC e um de uma UC em que já não está | UCs por ano e semestre (POO, BD, QS); POO sem projetos; os outros dois em "Outros projetos"; 3 por ler |
| `aProjectIsNewUntilSeenAndAgainAfterAChange` | Um nunca aberto, um aberto depois da última mudança e um que mudou depois de aberto | Por ler, lido, por ler; contador 2 |
| `projectsWithADueDateComeFirstTheClosestOneFirst` | Dois com data e dois sem | Protótipo, Relatório, Ficha 2 (mais recente), Ficha 1 |
| `theGroupComesFromTheLatestGenerationWithTheExplanationAndOnlyTheStrongestAreaOfEachMember` | Ana no grupo 3 da geração 2 (a geração 1 também existe) | Grupo 3, "me" só na Ana, emails dos colegas, sem área mais forte (sem perfil), 2 áreas, razão da média neutra; a geração antiga nem é lida |
| `withoutGroupsOrOutsideTheLatestGenerationThereIsNoGroupYet` | Projeto sem grupos e projeto em que a Ana ficou de fora | Sem grupo nos dois |
| `withoutCompetenciesTheGroupCannotBeExplained` | Sem competências na base de dados | Sem grupo (não há explicação possível) |
| `anUnknownStudentGives404` | Aluno que não existe | 404 |
| `openingAProjectForTheFirstTimeSavesWhenItWasSeen` | Primeira vez que abre | Guarda aluno, projeto e a hora |
| `openingItAgainUpdatesTheSameRow` | Abrir outra vez | Atualiza a mesma linha |
| `aProjectTheStudentIsNotInGives404` | Projeto em que o aluno não está | 404 e nada é guardado |

**`WorkAndStudentGroupFlowTest`** (`security/`, backend completo com a H2).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `theChosenGroupSizeIsUsedWhenGeneratingAndCanBeChangedInTheWorkTab` | Contexto com 7 alunos "até 3", gerar, guardar a informação com "até 2", gerar outra vez, voltar a equilibrado | 3 grupos de no máximo 3; os campos guardados (nome sem espaços, enunciado, data, 2); 4 grupos de no máximo 2; equilibrado com 7 alunos dá 400 "4 ou 5" |
| `theManualAdjustmentRespectsTheChosenMaximum` | Grupo à mão de 4 e de 2 com "até 3" | 409 "entre 1 e 3" para 4; 201 para 2 |
| `invalidWorkInformationGives400` | Nome em branco ou com 256 carateres, tamanho 1, 11 ou 20, enunciado com 50 001 carateres; aluno a editar; contexto que não existe | 400 com a mensagem; 403; 404 |
| `eachStudentSeesTheProjectsOfTheirUnitsWithTheGroupAndWhy` | Aluna antes e depois de gerar; aluno sem UCs; admin; aluno que não existe | Antes: QS-TESTE com o projeto, sem grupo. Depois: grupo 1 com os 4 colegas, "me" só na Ana, o enunciado, a data, 4 áreas, as razões (serpentina, média neutra) e 4 sugestões; dos colegas só vêm `id`, número, nome, email, `me` e `strongestArea` (RN26). Aluno sem UCs: listas vazias e 0 por ler; 403 nos projetos da Ana. Admin: 200. Aluno inexistente: 404 |
| `aProjectIsNewUntilTheStudentOpensItAndAgainWhenTheTeacherChangesIt` | Ana abre o projeto, a docente muda-o, a Ana abre outra vez; outros a tentar marcar | Por ler → lido (contador −1) → por ler outra vez → lido; outro aluno e a docente: 403; projeto em que o aluno não está: 404 |
| `aTeacherImportsTheTextOfADocumentAndOthersCannot` | `.txt` e `.exe` como docente; aluno; sem sessão | Texto arrumado; 400 "Formato não suportado"; 403; 401 |

**Frontend.**

| Ficheiro | Teste | O que verifica |
|---|---|---|
| `teacher/CourseUnitWork.test.jsx` | `opens the first work of the unit with its information` | Abre o primeiro trabalho com a data, o tamanho e o enunciado; *Guardar* desativado sem alterações |
| | `saves the name, brief, due date and the chosen group size` | O pedido `PUT` leva os quatro campos e o ecrã mostra "até 3 por grupo" |
| | `sends empty fields as null (balanced groups, no date, no brief)` | Campos vazios vão como `null` |
| | `imports the text of a document into the editor and can undo it` | O texto do PDF vai para o editor sem guardar, com o aviso de que foi cortado, e *Desfazer* repõe o anterior |
| | `shows why a document could not be read` | Mostra o erro da API e o enunciado fica |
| | `creates a work with every student enrolled in the unit` | Cria com os 3 alunos inscritos e abre-o |
| | `does not create a work without a name or without students` | Pede o nome; sem alunos inscritos não cria |
| | `shows the error when saving fails` | Mostra o 400 da API |
| `student/StudentProjects.test.jsx` | `lists the projects by enrolled unit with the notification count` | Contador 2 no título, POO "Sem projetos nesta cadeira." com "1.º ano · 2.º semestre", QS com "1 novidade", um ponto azul e "Grupos por formar"; "Outros projetos" |
| | `colours the due date by how close it is` | 2 dias vermelho, 6 dias amarelo, sem data cinzento |
| | `opening a new project clears its notification and shows the lobby, why and suggestions` | Chama `onOpen(20)`; lobby "3/3 prontos" com "Tu", o Pix do Rui (Programação) e o Pix bebé da Eva (sem perfil); razões, "Forte: tu", "Forte: Rui Costa", 2 "Ninguém forte", o nível da Ana, "Para ti" e o email só dos colegas |
| | `a project already seen does not call onOpen and a project without groups says so` | Não marca outra vez; "Ainda não há grupos…" e o enunciado aberto |
| | `a project without unit or brief is shown under "Outros projetos"` | "Outros projetos" e "O docente ainda não escreveu o enunciado…" |
| | `has empty, loading and error states` | Sem cadeiras, a carregar e erro |
| | `shows the unread count on the tab and lowers it when a project is opened` (com o `StudentHome`) | O separador *Projetos* mostra 2; abrir um projeto chama `markProjectSeen(7, 20)` e passa a 1; a Ana aparece com o seu Pix completo |
| | `counts calendar days to the due date` (`dueDateHint`) | "entrega hoje", "falta 1 dia", "faltam 10 dias", "o prazo já passou" |
| | `is red up to 3 days, yellow up to a week and green after` (`dueDateTone`) | 0 e 3 dias vermelho, 4 e 7 amarelo, 8 verde, passado cinzento |
| `groups/groupSize.test.js` | 14 testes de `planGroups`, `describePlan`, `GROUP_SIZE_OPTIONS`, `describeGroupSize` e `groupSizeError` com máximo | Os mesmos tamanhos que o backend (13/5 → 5 + 4 + 4…) e as mensagens de cada caso |
| `groups/TeacherGroupSize.test.jsx` | `creating a context with a maximum shows the plan and sends the size` | 7 alunos não dão 4 ou 5, mas dão "3 + 2 + 2" com "até 3"; o pedido leva `groupSize: 3` |
| | `balanced keeps the old request without groupSize` | Equilibrado não manda `groupSize` |
| | `changing the size next to "Gerar grupos" saves it in the work and keeps the rest` | O `PUT` leva o nome, o enunciado e a data que já existiam, e o novo tamanho |
| | `the admin screen has no size selector` | O ecrã do admin não tem o seletor |

**O que fica de fora:** o aluno vê sempre a geração mais recente; ainda não há um passo de "publicar" os grupos (cada geração nova acende a notificação). A notificação aparece na app, não por email. O ficheiro importado não é guardado, só o texto. Um PDF digitalizado (só imagem) não tem texto para ler.

#### Chats do grupo e com o docente (Issue #138)

Cada grupo tem dois chats, que o aluno abre no projeto (*Projetos* → projeto → *Chat*) e o docente no separador novo *Mensagens*:

- **Grupo** (`STUDENTS`): só os alunos do grupo. Texto, emojis, GIFs e ficheiros até 10 MB; as imagens e os GIFs aparecem no chat, os outros ficheiros descarregam-se.
- **Docente** (`TEACHER`): o grupo e o docente da UC. O docente decide, com um interruptor, se os alunos podem escrever. Se não puderem (é o estado inicial), a mensagem de um aluno fica como **pedido** (`PENDING`): só o autor e o docente a veem, até o docente a **aceitar** (passa a `VISIBLE`, todos a veem) ou **recusar** (`REJECTED`, só o autor a vê, riscada). Se puderem, é um chat aberto. Com o chat fechado, cada aluno só pode ter **um pedido à espera de cada vez**: o seguinte só se envia depois de o docente responder ao anterior (409 no backend; no ecrã, a caixa fica bloqueada com o aviso). Um pedido recusado também deixa de estar à espera, para o aluno não ficar bloqueado.

**GIFs do GIPHY.** O botão *GIF* abre a pesquisa do GIPHY (sem texto mostra os GIFs em alta, com "Powered by GIPHY"); clicar num GIF envia-o. O backend faz a pesquisa (`GiphyService`, `GET /api/gifs?q=…`) para a chave nunca chegar ao browser, e no chat só aceita endereços `https` de `media*.giphy.com` e `i.giphy.com` (nada de imagens de outros sites). A chave é gratuita (developers.giphy.com) e lê-se da variável de ambiente `GIPHY_API_KEY`; **não vai para o repositório**. Sem chave, a pesquisa diz que não está disponível e os GIFs podem ser enviados do computador (📎).

As mensagens novas de outros contam para a notificação: no separador *Projetos* (somam-se aos projetos com novidades), em cada cadeira, no projeto (💬) e nos separadores *Grupo*/*Docente*; no docente, cada grupo mostra as mensagens novas e os pedidos por responder. O ecrã vai buscar mensagens novas a cada 4 s.

**Base de dados.** O `V12__create_group_chats.sql` cria `chat_messages` (grupo, canal, autor, estado, texto e dados do ficheiro), `chat_attachments` (o conteúdo dos ficheiros, à parte para a lista de mensagens não carregar os bytes), `group_chat_settings` (se os alunos podem escrever) e `chat_reads` (até onde cada utilizador leu, para as notificações). Tudo com `ON DELETE CASCADE` a partir do grupo. O `U12` reverte.

**API** (`ChatService`, `ChatController` e `TeacherChatController`). Basta ter sessão; o serviço confirma que é aluno do grupo ou docente da UC (403 caso contrário).

| Pedido | O que faz | Erros |
|---|---|---|
| `GET /api/chat/groups/{id}` | Resumo: projeto, membros, se os alunos podem escrever, que chats há, mensagens novas e pedidos | 403, 404 |
| `GET /api/chat/groups/{id}/{teacher\|students}/messages` | As últimas 200 mensagens que quem pede pode ver; marca o chat como lido | 400 chat desconhecido, 403 (o docente não entra no chat do grupo; um projeto sem UC não tem chat com o docente) |
| `POST /api/chat/groups/{id}/{canal}/messages` (multipart: `text`, `file` e/ou `gifUrl`) | Envia; no chat do docente fechado, a mensagem de um aluno fica `PENDING` | 400 vazia, mais de 4000 carateres, ficheiro acima de 10 MB ou GIF que não é do GIPHY; 409 se o aluno já tem um pedido à espera |
| `GET /api/gifs?q=…` | GIFs do GIPHY (sem texto, os em alta): `{enabled, gifs: [{id, title, url, previewUrl, width, height}]}` | `enabled: false` sem chave; 503 se o GIPHY não responder |
| `PUT /api/chat/groups/{id}/settings` `{studentsCanWrite}` | O docente abre ou fecha o chat aos alunos | 400 sem o campo, 403 se não é o docente |
| `POST /api/chat/groups/{id}/requests/{messageId}/accept` e `/reject` | O docente responde a um pedido | 403, 404, 409 se já foi respondido |
| `GET /api/chat/groups/{id}/messages/{messageId}/attachment` | O ficheiro. Só PNG, JPEG, GIF e WebP vão com o seu tipo (para aparecerem no chat); o resto vai como `application/octet-stream` e `attachment`, sempre com `X-Content-Type-Options: nosniff` | 403, 404 |
| `GET /api/teacher/course-units/{id}/chats` | Os grupos da UC (geração mais recente de cada projeto) com mensagens novas e pedidos | 403, 404 |

O nome dos ficheiros perde as pastas (`../../notas.pdf` → `notas.pdf`). O `V14` junta a coluna `gif_url` a `chat_messages`.

| Classe | Antes (linhas / ramos) | Depois (linhas / ramos) |
|---|---|---|
| `ChatService` | (nova) | **96,3%** (183/190) / **83,9%** (130/155) |
| `ChatController` | (nova) | **100%** (23/23) / **92,9%** (13/14) |
| `TeacherChatController` | (nova) | **100%** (4/4) / sem ramos |
| `ChatChannel` | (nova) | **100%** (9/9) / **100%** (5/5) |
| `GiphyService` | (nova) | **80,6%** (50/62) / **85,0%** (34/40) |
| `GifController` | (nova) | **85,7%** (6/7) / 50,0% (1/2) |

No `GiphyService` fica de fora o pedido HTTP real ao GIPHY (os testes não vão à Internet: simulam a resposta), e no `GifController` o caminho com chave.

**`GroupChatFlowTest`** (`security/`, backend completo com a H2). Grupo de três alunos (Ana, Rui e Eva) e um aluno de outro grupo (Leo).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `theStudentsChatIsOnlyForTheStudentsOfTheGroupAndAcceptsFiles` | Ana escreve com emoji, Rui envia um GIF, Ana envia um PDF; docente, Leo e admin tentam entrar; mensagem vazia, longa e chat desconhecido | 201 `VISIBLE`; a Eva vê as duas mensagens e o GIF (`image/gif`, `nosniff`); o PDF vem como download e sem pastas no nome; 403 para o docente, o Leo e o admin; 400, 400 e 400; grupo inexistente 404 |
| `whenTheTeacherClosesTheChatStudentMessagesAreRequestsUntilAccepted` | Chat fechado: pedidos da Ana e do Rui; o Rui tenta aceitar; a docente aceita um e recusa o outro | `PENDING`; a Eva não vê nada, a Ana vê o seu; 2 pedidos para a docente, 1 para a Ana; 403 para o Rui; `VISIBLE` e `REJECTED`; responder outra vez dá 409; a Eva passa a ver a mensagem aceite e o recusado só o Rui; a resposta da docente vai direta |
| `aStudentOnlyHasOneRequestWaitingAtATime` | Dois pedidos seguidos da Ana; o Rui pede; a docente aceita; novo pedido; a docente recusa; outro pedido; chat do grupo | O segundo da Ana dá 409 com a mensagem; o do Rui passa; depois de aceite a Ana pode pedir outra vez; depois de recusado também; no chat do grupo escreve à vontade |
| `gifsFromGiphyAreSentByAddressAndOthersAreRefused` | GIF do GIPHY, GIF de outro site, pesquisa sem chave, sem sessão | 201 com `gifUrl` (o Rui vê-o); 400 "Só se podem enviar GIFs do GIPHY."; `enabled: false`; 401 |
| `whenTheTeacherOpensTheChatStudentsWriteDirectly` | Abrir o chat (aluno, sem campo, docente) e fechar outra vez | 403, 400, 200; a Ana escreve direto; fechado volta a ser pedido |
| `newMessagesNotifyUntilTheChatIsOpened` | Mensagens da Ana, do Rui e da docente | A Eva tem 2 novas no grupo e 1 no docente (3 em *Projetos*); a Ana não conta as suas; abrir o chat do grupo apaga essas 2; a docente vê 1 pedido e 0 novas no grupo; o aluno não vê a lista do docente (403) e uma UC inexistente dá 404 |

**`GiphyServiceTest`** (`service/`, unitário; o pedido ao GIPHY é simulado).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `searchesWithTheKeyAndKeepsOnlyGiphyImages` | Pesquisa "  parabéns  " com uma resposta com 4 GIFs (um de outro site, um sem versão pequena, um sem imagens) | URL com a chave, `q=parab%C3%A9ns` e `rating=pg`; ficam 2 GIFs, com título, endereços e largura; sem versão pequena usa a normal |
| `withoutTextItShowsTheTrendingGifs` | Pesquisa vazia | Pede `trending` |
| `withoutAKeyTheSearchIsUnavailable` | Sem chave (vazia ou `null`) | `enabled` falso e 503 |
| `whenGiphyFailsTheUserIsToldToTryAgain` | O GIPHY responde com erro | 503 |
| `aResponseWithoutDataHasNoGifs` | Resposta sem `data` | Lista vazia |
| `imagesFromGiphyAreAccepted` (4 casos) e `otherAddressesAreRefused` (6 casos) | `isGiphyMedia` | Só `https` de `media*.giphy.com` e `i.giphy.com`; recusa `http`, `giphy.com/gifs`, domínios parecidos, `javascript:` e texto |
| `emptyOrHugeAddressesAreRefused` | `null` e mais de 500 carateres | Recusados |

**`ChatRulesTest`** (`service/`, unitário).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `aPendingRequestIsSeenByItsAuthorAndTheTeacherAndARejectedOneOnlyByTheAuthor` | `canSee` para cada estado | Pedido: autor e docente; recusado: só o autor; visível: todos |
| `theStudentsChatIsOnlyForMembersAndTheTeacherChatNeedsAUnit` | `canUse` | Chat do grupo só para membros; chat com o docente só com UC |
| `fileNamesLoseTheirFoldersAndUnknownTypesBecomeDownloads` | `cleanName` e `cleanType` | Sem pastas (`/` e `\`), "ficheiro" sem nome, no máximo 255 carateres; tipo desconhecido → `application/octet-stream` |
| `onlyPngJpegGifAndWebpAreShownInTheChat` | `isImage` | GIF e WebP sim; SVG e HTML não |
| `channelsComeFromTheUrl` | `ChatChannel.fromPath` | `teacher`/`STUDENTS`; outro valor ou `null` dá erro |

#### Avaliação entre pares no fim do trabalho (Issue #26, US15)

Quando o projeto termina (o docente carrega em *Terminar projeto e abrir avaliação* no separador *Trabalho*, ou a data de entrega passa), cada aluno dá a cada colega do grupo uma nota de **1 a 5 em cada área** (Organização, Gestão de tempo, Programação e Trabalho em grupo). É **anónima**: o avaliado só vê médias e quantos colegas o avaliaram. Pode ser mudada enquanto estiver aberta; o docente pode *Reabrir projeto*, o que a fecha.

**Efeito no perfil** (`PeerAdjustment`). Em cada área, a média das notas que os colegas deram ao aluno (de todos os projetos) pesa **20%** no nível: `nível = 80% × nível do quiz e das notas + 20% × média dos colegas`, sempre entre 1 e 5. Se os colegas dão mais do que o nível atual, o nível sobe; se dão menos, desce. Uma área sem dados (nem quiz nem notas) não muda: a avaliação ajusta, não cria níveis. Como os grupos usam o perfil, a avaliação conta para os próximos grupos. Em *Como é calculado*, cada área mostra a linha *Colegas* com a média, quantos colegas avaliaram e o nível antes e depois.

**Base de dados.** O `V13__create_peer_evaluations.sql` junta `finished_at` a `group_contexts` e cria `peer_evaluations` (grupo, quem avalia, quem é avaliado, área e nota de 1 a 5, sem se avaliar a si próprio e uma nota por par e área). O `U13` reverte.

**API.**

| Pedido | O que faz | Erros |
|---|---|---|
| `GET /api/evaluations/groups/{id}` | Colegas, áreas, notas já dadas, se está aberta e quantos colegas já avaliaram o aluno | 403 se não é aluno do grupo, 404 |
| `PUT /api/evaluations/groups/{id}` `{evaluations: [{studentId, scores: {ORG: 4, …}}]}` | Guarda (ou muda) as notas para todos os colegas | 409 fechada; 400 falta um colega ou uma área, nota fora de 1–5, alguém de fora ou o próprio aluno |
| `POST` / `DELETE /api/teacher/course-units/{id}/group-contexts/{contextId}/finish` | O docente termina (abre a avaliação) ou reabre o projeto; conta como novidade para os alunos | 403, 404 |
| `GET /api/students/{id}/profile` | Cada área traz também `peerLevel`, `peerEvaluators` e `levelBeforePeers` | — |
| `GET /api/teacher/course-units/{id}/group-contexts/{contextId}/grades` | Os grupos do trabalho: se a avaliação está aberta, se falta alguma nota e, por aluno, a nota, se aprovou e se já avaliou os colegas | 403, 404 |
| `PUT …/group-contexts/{contextId}/groups/{groupId}/grades` `{grades: [{studentId, grade}]}` | Lança, muda ou apaga (`null`) as notas; arredonda a uma casa decimal | 409 antes da data de entrega; 400 nota fora de 0–20, aluno de fora ou lista vazia; 403, 404 |
| `GET /api/students/{id}/projects` | Cada projeto traz `grade` e `passed` do aluno (só depois de ele avaliar os colegas) | — |

**Avaliação obrigatória.** Quando o trabalho acaba, aparece ao aluno um aviso que cobre a página e não se fecha: só *Avaliar agora* (abre o projeto na avaliação) ou *Sair*. Volta a aparecer enquanto houver avaliações por fazer, e cada uma conta para a notificação do separador *Projetos*.

**Notas do trabalho, por aluno.** Depois da data de entrega (ou de o docente terminar o projeto), cada grupo no separador *Grupos* do docente tem por cima o separador **⏳ Avaliação pendente**. Ao abrir, mostra o nome de cada aluno (e se já avaliou os colegas) com um campo para a nota de 0 a 20; ao escrever aparece logo **Aprovado** (9,5 ou mais) ou **Reprovado**. Pode colar-se uma coluna de notas (ex.: do Excel), que preenche os alunos seguintes. Com todas as notas lançadas, o separador passa a **✓ Avaliado**. Lançar notas conta como novidade para os alunos.

**Estado do trabalho para o aluno.** Depois de avaliar os colegas: **🕒 Concluído · pendente** (amarelo) enquanto o docente não lança a nota, e **✓ Trabalho de grupo concluído** com a nota e "Aprovado" ou "Reprovado" quando já há nota. A nota só aparece depois de o aluno avaliar os colegas. O `V14` cria a tabela `project_grades` (grupo, aluno, nota de 0 a 20, uma por aluno e grupo).

| Classe | Antes (linhas / ramos) | Depois (linhas / ramos) |
|---|---|---|
| `PeerEvaluationService` | (nova) | **98,9%** (90/91) / **85,7%** (48/56) |
| `PeerEvaluationController` | (nova) | **100%** (5/5) / sem ramos |
| `PeerAdjustment` | (nova) | **100%** (30/30) / **100%** (12/12) |
| `GroupGradeService` | (nova) | **96,6%** (84/87) / **83,3%** (40/48) |
| `TeacherGradeController` | (nova) | **100%** (6/6) / 50,0% (1/2) |
| `ProjectGrade` | (nova) | **81,2%** (13/16) / **100%** (2/2) |
| `ProfileService` | 100% / 100% | 98,0% (96/98) / 92,9% (13/14) |

O `ProfileResponse.CompetencyProfile` mantém também o construtor antigo (sem os colegas), para os testes do `ProfileController` (#113) continuarem a compilar sem mudanças. O `ProfileService` desce um pouco porque o construtor antigo (sem as avaliações, mantido para os testes do #45 continuarem a compilar) já não é usado pelo Spring. Com os chats, a avaliação entre pares e as notas, a cobertura do projeto fica em **94,5%** nas linhas (2647/2800) e **88,4%** nos ramos (990/1120), contra 92,7% e 87,9% com a #139 (92,5% e 87,7% na `main`).

**`PeerEvaluationFlowTest`** (`security/`, backend completo com a H2).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `theEvaluationOpensWhenTheTeacherFinishesAndChangesTheLevelsOfTheProfile` | Ana (com perfil), Rui e Eva; avaliar antes e depois de a docente terminar; notas erradas; o Rui e a Eva dão à Ana 5 em Programação e 1 em Organização; a Eva muda a nota; a docente reabre | Fechada (409) com a entrega em 2099; depois de terminar abre e o projeto mostra *Avaliar colegas*; 400 a faltar colega, nota 6, alguém de fora ou sem corpo; guardar dá `done`; mudar atualiza (não duplica); a Ana tem 2 avaliadores; no perfil, Programação passa a `0,8 × antes + 0,2 × 5` (sobe) e Organização a `0,8 × antes + 0,2 × 1` (desce), com `peerLevel` 5 e 2 colegas; reabrir fecha |
| `onlyStudentsOfTheGroupCanEvaluate` | Aluno de fora, docente, grupo inexistente, aluno a terminar o projeto | 403, 403, 404, 403 |

**`ProjectGradeFlowTest`** (`security/`, backend completo com a H2).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `theTeacherGradesEachStudentAfterTheDueDateAndTheStudentSeesItAfterEvaluating` | Ana e Rui num grupo, entrega em 2099; lançar antes e depois de terminar; notas erradas; Ana 15,46 e Rui 9,4, depois Rui 9,5; a Ana antes e depois de avaliar o Rui; apagar a nota do Rui; aluno, trabalho, grupo e UC errados | 409 antes; depois "pendente" sem notas; 400 para 20,5, aluno de fora e lista vazia; Ana 15,5 aprovada e Rui reprovado, com 9,5 já aprovado; a Ana só vê 15,5 (aprovada) depois de avaliar; o docente vê quem já avaliou; apagar volta a "pendente"; 403 e 404 |

**`PeerAdjustmentTest`** (`profile/`, unitário).

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `theColleaguesAverageWeighsTwentyPercent` | 3 com média 5; 4 com média 1 | 3,4 e 3,4 |
| `goodRatingsRaiseTheLevelAndBadRatingsLowerIt` | Média acima, abaixo e igual | Sobe, desce, igual |
| `theLevelStaysBetweenOneAndFive` | Extremos | 5 e 1 |
| `withoutDataOrWithoutRatingsNothingChanges` | Sem nível ou sem notas | Fica igual |
| `averagesCountEachEvaluatorOncePerArea` | Notas de dois colegas, um deles em dois projetos | Média 4,5 com 2 avaliadores; 3,0 com 1 |
| `applyAdjustsOnlyTheAreasWithRatingsAndData` | Perfil com 3 áreas | Só Programação muda (3,4); as outras ficam o mesmo objeto; sem notas devolve o mesmo perfil |

**Frontend.**

| Ficheiro | Teste | O que verifica |
|---|---|---|
| `chat/GroupChat.test.jsx` | `shows the messages with the author, mine on the other side, and marks them as read` | Nome do autor, as minhas à direita, chama `onRead` |
| | `sends a message with Enter and adds emojis` | O emoji entra no texto; Enter envia e limpa a caixa |
| | `sends a GIF and shows images inside the chat` | O GIF recebido aparece como imagem; enviar um GIF manda o ficheiro |
| | `other files are downloaded and files over 10 MB are refused` | Descarrega o PDF; um ficheiro de 11 MB dá erro sem enviar |
| | `when the teacher closed the chat, a student sends a request` | Aviso do chat fechado, "Pedido enviado…", "Pedido recusado…", botão *Enviar pedido* |
| | `the teacher accepts or rejects requests in the chat` | *Aceitar* e *Recusar* chamam a API; o recusado desaparece |
| | `shows the API errors and polls for new messages` | Mostra o 403 e vai buscar mensagens novas |
| `teacher/TeacherMessages.test.jsx` | `lists the groups by project with new messages and requests` | Grupos por projeto, "2 mensagens novas", "1 pedido" |
| | `opens a group chat and opens or closes it to the students` | Abre o chat; o interruptor chama `setStudentsCanWrite(1, true)` |
| | `has empty and error states` | Sem grupos e erro |
| `student/ProjectChatsAndEvaluation.test.jsx` | `has a group chat and a teacher chat, each with its new messages` | Separadores *Grupo* (3 novas) e *Docente*; o aviso de pedido no chat do docente |
| | `without a unit there is only the group chat` | Um só separador |
| | `shows the error from the API` | Mostra o 403 |
| | `is closed until the teacher finishes the project` | Mensagem de fechada |
| | `asks for a score in every area for every colleague and saves it` | *Enviar* só fica ativo com tudo preenchido; envia as notas; "Avaliação guardada", *Atualizar avaliação* e "2 colegas já te avaliaram" |
| | `shows the errors from the API` | 409 ao guardar e 403 ao abrir |
| `components/CompetencyProfilePeers.test.jsx` | 3 testes | A linha *Colegas* com a média, os colegas e o nível antes e depois; nada sem avaliações; singular com 1 colega |
| `teacher/CourseUnitWork.test.jsx` | `finishes the project to open the peer evaluation and can reopen it` e `shows the error when finishing fails` | *Terminar projeto* chama `finish`, mostra "Terminado a …" e o aviso; *Reabrir* chama `reopen`; erro 403 |
| `groups/GroupGradeTab.test.jsx` | `only appears after the due date` | Antes da data de entrega não aparece |
| | `shows "Avaliação pendente" and each student with a grade field` | Os alunos, quem já avaliou, a nota já lançada e "Sem nota" |
| | `says passed or failed as soon as the grade is typed` | 9,5 → Aprovado; 9.4 → Reprovado; 21 → Nota inválida (e não deixa lançar) |
| | `pasting a column of grades fills the next students and saves them` | Colar "15,5 / 8 / 17" preenche os três; *Lançar notas* manda as três |
| | `a single pasted value goes to that field only, and errors are shown` | Um valor só preenche esse campo; mostra o 409 |
| | 2 testes de `grades.js` | Lê "15,46", " 9.5 ", 20 e 0; recusa 20,1, -1 e texto; aprova a partir de 9,5; escreve 15,5 com vírgula |
| `groups/TeacherGrading.test.jsx` | `each group has its tab after the due date and saving updates it` e `before the due date there is no tab` | Cada grupo tem o seu separador; lançar as notas passa a "✓ Avaliado"; antes da data não há separador |
| `student/ProjectCompletion.test.jsx` | 3 testes de `projectStatus` | Sem estado antes do fim; avaliar → pendente → concluído com nota; lista do que falta avaliar |
| | 3 testes de `ProjectStatus` | "🕒 Concluído · pendente" amarelo; "✓ Trabalho de grupo concluído" com "Nota 15,5 · Aprovado" ou "Nota 8 · Reprovado"; "Avaliar colegas" |
| | 2 testes de `EvaluationRequired` | Não tem *Fechar*: só *Avaliar agora* e *Sair*; conta vários trabalhos; desaparece sem avaliações |
| | `the notice opens the project at the peer evaluation and counts on the tab` | Com o `StudentHome`: o aviso conta no separador, *Avaliar agora* abre o projeto na avaliação e o aviso volta se o aluno sair sem avaliar |
| `chat/GroupChat.test.jsx` | `searches GIPHY and sends the chosen GIF`, `without a GIPHY key the picker says so` e `with a request waiting, the student cannot send another one` | Os GIFs em alta, a pesquisa e o envio do `gifUrl`; o aviso sem chave; a caixa bloqueada com um pedido à espera |

#### Correções da revisão (Issues #151, #152, #153 e #154)

A revisão do histórico académico (#139), dos Projetos (#137), dos chats (#138) e da avaliação entre pares (#26) encontrou quatro erros. Cada um tem a sua issue e um teste que falhava antes da correção.

- **#151, apagar a 1.ª de 3 tentativas dava erro 500.** As outras duas passam de 2.ª para 1.ª e de 3.ª para 2.ª, mas o Hibernate fazia os dois `UPDATE` num só flush e às vezes começava pelo 3 → 2, quando a tentativa 2 ainda existia: a restrição `uk_enrollment_attempt` (aluno, UC, tentativa) falhava. Agora o `EnrollmentService` renumera uma tentativa de cada vez, da menor para a maior, com `saveAndFlush`, e só grava as que mudam de número.
- **#152, "Apagar grupo" apagava à primeira.** Apagar um grupo apaga também, em cascata (`V12` a `V14`), o chat, as avaliações entre pares e as notas. O botão passa a mostrar o aviso "Apagar o grupo N apaga também o chat, as avaliações entre pares e as notas dele." com *Confirmar* e *Cancelar*; escolher outro grupo também cancela.
- **#153, a avaliação entre pares aceitava grupos antigos.** Se o docente refazia os grupos, um aluno ainda podia avaliar os colegas do grupo antigo, e essas notas contavam para o perfil. Agora ver ou enviar a avaliação de um grupo que não é da geração mais recente dá **409**: "O docente refez os grupos deste projeto: avalia os colegas do teu grupo atual."
- **#154, o separador Projetos fazia demasiadas consultas.** Para cada colega calculava o perfil completo (várias consultas por aluno), repetido em cada projeto, e o ecrã pedia a lista toda a cada 20 s. Agora o perfil de cada colega calcula-se uma vez por pedido, e a verificação a cada 20 s usa um endpoint novo só com os contadores; a lista só se volta a carregar quando eles mudam. Com o separador do browser escondido o ecrã não pergunta nada (e pergunta logo ao voltar).

| Pedido (2 projetos, 3 grupos de 4, 12 colegas) | Antes | Depois |
|---|---|---|
| `GET /api/students/{id}/projects` (abrir o separador) | 158 consultas | **98** |
| Verificação a cada 20 s | 158 consultas (a lista toda) | **19** (`/projects/unread`), e só recarrega a lista se houver novidades |
| Separador do browser escondido | 158 consultas a cada 20 s | **nenhuma** |

A lista ainda cresce com o número de colegas, porque o perfil de cada um vem do `ProfileService` (várias consultas por aluno). Para baixar mais seria preciso calcular os perfis em lote nesse serviço.

| Endpoint | Resposta | Erros |
|---|---|---|
| `GET /api/students/{id}/projects/unread` | `{ unreadCount, unreadMessages }`: projetos por abrir e mensagens novas, os mesmos números da lista. Pode pedir o próprio aluno, o admin ou um docente de uma UC do aluno (a mesma regra do `GET /projects`) | 403, 404 |

| Classe | Antes (linhas / ramos) | Depois (linhas / ramos) |
|---|---|---|
| `EnrollmentService` | 87,3% (69/79) / 73,9% (34/46) | 87,7% (71/81) / 75,0% (36/48) |
| `PeerEvaluationService` | 98,9% (89/90) / 85,7% (48/56) | 98,9% (93/94) / **86,2%** (50/58) |
| `StudentProjectService` | 100% (132/132) / 94,8% (55/58) | 100% (160/160) / **97,1%** (68/70) |
| `StudentProjectController` | 100% (6/6) / sem ramos | 100% (7/7) / sem ramos |

No projeto todo, a cobertura passa de 93,4% para **93,5%** nas linhas (2895/3097) e de 85,8% para **86,1%** nos ramos (1054/1224). São 506 testes no backend e 206 no frontend, todos a passar.

| Teste | O que verifica | Resultado esperado |
|---|---|---|
| `EnrollmentDeletionFlowTest` · `deletingTheFirstOfThreeAttemptsRenumbersTheOthersWithoutBreakingTheUniqueKey` | A Ana tem três tentativas na mesma UC (2023 e 2024 reprovada, 2025 aprovada); o admin apaga a 1.ª | 204; ficam a de 2024 e a de 2025, como 1.ª e 2.ª tentativa (antes da correção: 500 com a violação da `uk_enrollment_attempt`) |
| `EnrollmentDeletionServiceTest` · `deletingFlushesBeforeRenumberingTheAttemptsThatRemain` (alterado) | Apagar a 2.ª de 3 com o repositório simulado | `delete`, `flush` e depois `saveAndFlush` só da 3.ª (passa a 2.ª); a 1.ª não muda e não é gravada |
| `PeerEvaluationFlowTest` · `onlyTheGroupOfTheLatestGenerationCanBeEvaluated` | A docente cria um grupo à mão, gera os grupos outra vez e termina o projeto; a Ana abre e envia a avaliação do grupo antigo e abre a do grupo novo | 409 com a mensagem nos dois pedidos do grupo antigo; 200 e `open: true` no grupo atual |
| `StudentProjectsQueryCountTest` · `theProjectsOfAStudentTakeAFixedNumberOfQueriesPerProject` | 12 alunos em 2 projetos com 3 grupos de 4; conta as consultas SQL (estatísticas do Hibernate) da lista e dos contadores; outro aluno pede os contadores da Ana | A lista mostra os 8 colegas da Ana com no máximo 110 consultas (98); os contadores são os mesmos da lista, com no máximo 25 consultas (19); 403 para o outro aluno |
| `StudentProjectServiceTest` · `theCountersCountTheUnreadProjectsAndMessagesWithoutCalculatingProfiles` | Três projetos (de uma UC, com o grupo na 2.ª geração; do admin; sem grupos), um já visto; 3 e 2 mensagens novas no grupo da UC, 1 no do admin | 2 projetos por abrir e 6 mensagens; no projeto do admin não se pergunta o chat com o docente; nenhum perfil é calculado |
| `StudentProjectServiceTest` · `withoutAnAccountTheCountersHaveNoMessagesAndAnUnknownStudentGives404` | Aluno sem conta com 1 projeto; aluno que não existe | `{1, 0}` sem ler chats nem membros; 404 |
| `groups/TeacherGroups.test.jsx` · `deletes a group` (alterado) | Escolher o grupo 2, carregar em *Apagar grupo 2* e depois em *Confirmar* | Aparece o aviso e ainda não apaga; ao confirmar chama `deleteGroup(20, 32)` e o grupo desaparece |
| `groups/TeacherGroups.test.jsx` · `cancels deleting a group` | *Apagar* → *Cancelar*; *Apagar* → escolher o grupo 1 | Volta o botão *Apagar grupo 2* sem aviso; com o grupo 1 aparece *Apagar grupo 1*; nunca chama `deleteGroup` |
| `student/StudentProjects.test.jsx` · `every 20 s only asks for the counters and reloads the list when they change` | Com o relógio simulado: 20 s sem novidades, 20 s com uma mensagem nova, 20 s com o separador do browser escondido | 1.ª vez: pede os contadores e não recarrega a lista; 2.ª: recarrega a lista; 3.ª: não pede nada |

## Documentação

| Documento | Descrição |
|---|---|
| [Casos de uso](docs/casos-de-uso.md) | 16 casos de uso: as 6 áreas do enunciado e 4 propostas da equipa |
| [Modelo de domínio](docs/modelo-dominio.md) | Diagrama de classes UML do domínio |
| [Arquitetura](docs/arquitetura.md) | Diagrama de arquitetura e responsabilidades dos componentes |
| [ADR-001](docs/decisions/ADR-001-stack-tecnologica.md) | Decisão e justificação da stack |
| [ADR-002](docs/decisions/ADR-002-perfil-e-cold-start.md) | Modelo do perfil de competências e estratégia de cold start |
| [CONTRIBUTING](CONTRIBUTING.md) | Workflow, convenções de código e Definition of Done |

## Workflow da equipa

Todo o trabalho segue o fluxo **Issue → Branch → Pull Request → Review → Merge**:

- cada tarefa é uma Issue no Project board;
- branches com o formato `feat/<id>-descricao` ou `docs/<id>-descricao`;
- cada PR precisa da aprovação de outro membro, e ninguém aprova o seu próprio PR;
- depois do merge, a branch é eliminada.

Os detalhes estão no [CONTRIBUTING.md](CONTRIBUTING.md).

## Equipa — Grupo 2

| Membro | GitHub |
|---|---|
| Elisio Leite | [@ELZY01](https://github.com/ELZY01) |
| Aires David | [@A1res16](https://github.com/A1res16) |
| Bruna Costa | [@Bruninha9](https://github.com/Bruninha9) |
| Francisco Jacinto | [@FranciscoJacinto7077](https://github.com/FranciscoJacinto7077) |

## Estado atual do projeto

O projeto StudyMatch evoluiu desde a fundação do Sprint 1 e do subsistema de perfil do estudante desenvolvido no Sprint 2. Atualmente, inclui gestão de estudantes e histórico académico, cálculo de perfis de competências, quiz de arranque a frio, explicação dos perfis, autenticação, validação de dados e formação automática de grupos.

A formação de grupos permite gerar grupos equilibrados, configurar contextos de agrupamento e consultar estatísticas. O algoritmo e as regras de equilíbrio estão documentados no [ADR-003](docs/decisions/ADR-003-formacao-de-grupos.md).

As regras de cálculo dos perfis e o funcionamento do quiz de arranque a frio estão documentados no [ADR-002](docs/decisions/ADR-002-perfil-e-cold-start.md).

O projeto inclui testes automatizados para o backend e frontend, bem como documentação técnica sobre arquitetura, casos de uso, segurança e decisões de desenvolvimento.
