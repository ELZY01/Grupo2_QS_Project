# Cobertura de testes (JaCoCo)

- **Issue:** #76 · relacionada com #72, #113, #114, #115 e com o relatório de qualidade (#85)
- **Ferramenta:** JaCoCo 0.8.13, configurado em `backend/pom.xml`
- **Como gerar:** `cd backend` e `mvnw clean test` (Windows) ou `./mvnw clean test`; o relatório fica em `backend/target/site/jacoco/index.html`
- **Dados brutos:** `jacoco-antes-2026-11-16.csv` (exportado pelo próprio JaCoCo, uma linha por classe)

## Medição inicial ("antes"), 16/11/2026

Medido sobre o `main` depois dos PRs #116 (interface dos grupos) e #117 (tabelas dos grupos), antes dos testes dos controllers e do algoritmo final dos grupos.

| Métrica | Cobertos | Cobertura |
|---|---|---|
| **Linhas** | 895 de 1 148 | **78,0%** |
| **Ramos** (*branches*) | 238 de 347 | **68,6%** |
| Instruções | 3 938 de 4 884 | 80,6% |
| Métodos | 275 de 382 | 72,0% |

### Por pacote

| Pacote | Linhas | Ramos | Leitura |
|---|---|---|---|
| `profile` | 97,2% | 88,0% | Regras do perfil e do cold start (Sprint 2), bem testadas. |
| `security` | 96,8% | 71,9% | Autenticação bem coberta; faltam alguns ramos de acesso (`StudentAccess`, 56%). |
| `config` | 92,1% | 50,0% | Arranque e segurança; poucos ramos no total. |
| `service` | 79,2% | **59,6%** | Faltam sobretudo caminhos de erro. 59 ramos por cobrir. |
| `controller` | 70,6% | **25,0%** | Sem testes próprios: só cobertos indiretamente. |
| `grouping` | 61,9% | 83,3% | Só o `GroupCandidate` tem testes; o resultado dos grupos ainda não. |
| `model` | 59,4% | 38,9% | Entidades JPA: getters, setters e entidades novas dos grupos ainda sem uso. |
| `dto` | 100% | sem ramos | Records sem lógica. |
| `com.studymatch` | 33,3% | sem ramos | Só o `main()` do `BackendApplication`. |

### Classes importantes com cobertura fraca

| Classe | Linhas | Ramos | Porque importa | Plano |
|---|---|---|---|---|
| `QuizService` | 40,7% | 30,0% | Submissão do quiz = arranque a frio. Os erros (aluno ou pergunta inexistente, respostas a mais) não são testados. | Testes dos caminhos de erro; `@WebMvcTest` do `QuizController` (#115) |
| `StudentService` | 51,2% | 50,0% | Validação dos dados do aluno: metade dos ramos nunca corre. | Testes das validações; melhoria #84 (Bean Validation) |
| `QuizController` | 27,3% | 0,0% | Pedido de entrada do quiz. | `@WebMvcTest` (#115) |
| `AdminAssignmentController` | 60,0% | 25,0% | Só o administrador pode atribuir docentes e alunos. | `@WebMvcTest` (#114) |
| `EnrollmentService` | 83,6% | 68,4% | Registo de notas, que alimenta o perfil. 12 ramos por cobrir. | Casos inválidos (nota fora de 0–20, estado incoerente) |
| `FormedGroup`, `GroupFormationResult` | 0% | 0% | Resultado da formação de grupos. | Testes da implementação dos grupos (#71, #72) |

### O que não vale a pena forçar

- **`BackendApplication.main()`:** só arranca o Spring; já é exercitado pelo teste `contextLoads`.
- **Getters e setters das entidades (`model`):** sem lógica; ficam cobertos quando os services e controllers que as usam forem testados. Não se escrevem testes só para getters.

## Meta

- **≥ 90% de linhas e de ramos** em `profile`, `service` e `grouping`, que é a lógica de negócio.
- **≥ 85% de linhas no total**, sem excluir pacotes do relatório.

Cobertura alta não prova que o código está certo: só mostra que foi executado. Por isso cada teste novo verifica o resultado (valores esperados, códigos 400/404) e os limites (por exemplo, 11 vs 12 alunos), e não só que o código "corre".

## Medição final ("depois")

Medido a 03/12/2026 sobre o `main` da release v1.1.1 (507 testes, 0 falhas), com o mesmo comando. Dados brutos intermédios: `jacoco-depois-2026-11-30.csv`.

| Métrica | Antes (16/11) | Depois (03/12) |
|---|---|---|
| **Linhas** | 895 de 1 148 · **78,0%** | 2 895 de 3 097 · **93,5%** |
| **Ramos** (*branches*) | 238 de 347 · **68,6%** | 1 054 de 1 224 · **86,1%** |
| Instruções | 80,6% | 13 996 de 14 805 · 94,5% |
| Métodos | 72,0% | 734 de 812 · 90,4% |
| Classes | — | 161 de 161 · 100% |

### Por pacote (depois)

| Pacote | Instruções | Ramos | Leitura |
|---|---|---|---|
| `grouping` | 99% | 97% | Lógica nova dos grupos (ADR-003), quase toda coberta. |
| `security` | 99% | 91% | Autenticação, tokens e controlo de acesso. |
| `config` | 99% | 50% | Poucos ramos no total (configuração do arranque). |
| `profile` | 95% | 84% | Regras do perfil e do cold start (ADR-002). |
| `controller` | 95% | 65% | Testes `@WebMvcTest`; faltam ramos de validação de pedidos. |
| `service` | 93% | 84% | O que falta concentra-se no `CsvImportService` (75,8%). |
| `model` | 83% | 65% | Entidades: getters, setters e `equals`. |
| `dto` | 100% | sem ramos | Records sem lógica. |

### Leitura

- As metas foram cumpridas: **93,5% de linhas no total** (meta ≥ 85%) e `grouping` acima de 90% em linhas e ramos. Em `service` e `profile` os ramos ficaram em 84%, abaixo da meta de 90%.
- O código cresceu para quase o triplo (1 148 → 3 097 linhas) e a cobertura subiu ao mesmo tempo.
- O maior grupo de ramos por testar está no `CsvImportService.importCsv` (complexidade 31, 19 condições por cobrir), registado como problema mais relevante em `docs/sonarqube-metricas.md` e como limitação conhecida da v1.1.1.
- A troca manual de alunos tinha testes no frontend e no backend e estava partida (#164): cobertura alta não substitui os testes de integração (Postman).
