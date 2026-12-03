# Relatório de Qualidade — Sprint 3 (Issue #85)

**Projeto:** StudyMatch (`v1.0.0`) · **Issue:** #85 (sub-issue de #67) · **Data:** 30/11/2026

Este documento consolida as evidências de qualidade do Sprint 3 (testes, desempenho, métricas estáticas e dinâmicas, melhorias aplicadas e avaliação de segurança), complementando o [`docs/sprint3-review-guide.md`](../sprint3-review-guide.md).

---

## 1. Tabela-Resumo das Métricas de Qualidade (Secção 10)

| Métrica | Resultado | Interpretação |
|---|---|---|
| **Line Coverage (JaCoCo)** | **93,9%** (2 768 / 2 949 linhas) | Acima da meta de 85% (subida de +15,9 pp face aos 78,0% de 16/11/2026), com forte cobertura em `grouping` (99,5%), `security` (100,0%), `controller` (97,6%), `profile` (95,9%) e `service` (94,9%). |
| **Branch Coverage (JaCoCo)** | **86,9%** (1 004 / 1 156 ramos) | Subida de +18,3 pp face aos 68,6% iniciais; `grouping` atinge 97,6% e `security` 91,2%, ficando `service` (85,6%) e `profile` (84,2%) próximos do limiar de 90%. |
| **Cyclomatic Complexity (SonarQube)** | Quality Gate **Passed** (máx. classe: `TeacherGroupService.java` com 61; maior complexidade cognitiva: `SnakeGroupFormation.java` com 72) | Sem bloqueio de qualidade, mas identifica pontos complexos na lógica de grupos/docentes a acompanhar e modularizar em futuras iterações. |
| **Duplicated Lines (SonarQube)** | **0,6%** (44 linhas / 2 blocos em 2 ficheiros) | Duplicação global reduzida, concentrada em `Competency.java` (19,6%) e `CourseUnit.java` (17,6%) no pacote `model`. |
| **Maintainability Issues (SonarQube)** | **0 problemas** reportados pelo SonarQube | Nenhuma falha de manutenibilidade assinalada pela análise estática; mantém-se o acompanhamento de `TeacherGroupService.java`. |
| **Métrica da Equipa — Revisão de PRs** | **100%** (62 / 62 PRs revistas; 0 sem revisão) | Regra de pelo menos 1 revisor por Pull Request cumprida integralmente, reforçando a revisão cruzada antes do merge. |

---

## 2. Cobertura de Testes (JaCoCo — Antes e Depois)

Medição comparativa entre o estado inicial de 16/11/2026 (`jacoco-antes-2026-11-16.csv`) e a medição final de 30/11/2026 (`jacoco-depois-2026-11-30.csv`, via `./mvnw clean test` e relatório JaCoCo 0.8.13).

### Comparação global

| Métrica | Antes (16/11/2026) | Depois (30/11/2026) | Variação | Meta |
|---|---|---|---|---|
| **Line Coverage** | **78,0%** (895 / 1 148) | **93,9%** (2 768 / 2 949) | **+15,9 pp** | >= 85% |
| **Branch Coverage** | **68,6%** (238 / 347) | **86,9%** (1 004 / 1 156) | **+18,3 pp** | >= 90% em negócio |
| **Instruction Coverage** | **80,6%** (3 938 / 4 884) | **94,9%** (13 458 / 14 180) | **+14,3 pp** | — |
| **Method Coverage** | **72,0%** (275 / 382) | **90,5%** (720 / 796) | **+18,5 pp** | — |

### Detalhe final por pacote (30/11/2026)

| Pacote | Linhas cobertas | Line Coverage | Ramos cobertos | Branch Coverage |
|---|---|---|---|---|
| `com.studymatch.grouping` | 397 / 399 | **99,5%** | 246 / 252 | **97,6%** |
| `com.studymatch.security` | 94 / 94 | **100,0%** | 52 / 57 | **91,2%** |
| `com.studymatch.service` | 1 420 / 1 497 | **94,9%** | 587 / 686 | **85,6%** |
| `com.studymatch.profile` | 118 / 123 | **95,9%** | 64 / 76 | **84,2%** |
| `com.studymatch.controller` | 161 / 165 | **97,6%** | 21 / 32 | **65,6%** |
| `com.studymatch.model` | 402 / 493 | **81,5%** | 31 / 47 | **66,0%** |
| `com.studymatch.config` | 91 / 91 | **100,0%** | 3 / 6 | **50,0%** |
| `com.studymatch.dto` | 84 / 84 | **100,0%** | 0 / 0 | n/a |
| `com.studymatch` | 1 / 3 | **33,3%** | 0 / 0 | n/a |

**Leitura:** a introdução dos testes `@WebMvcTest` dos controllers, da formação de grupos (`grouping`) e dos caminhos de erro nos serviços elevou a cobertura de linhas para **93,9%** e a de ramos para **86,9%**, mantendo-se no pacote `model` essencialmente getters/setters e campos não exercitados diretamente.

---

## 3. Melhorias Documentadas (Problem -> Evidence -> Modification -> Verification)

### Melhoria 1 — Resposta HTTP 400 em configurações de grupos inválidas em vez de erro 500 não tratado (#83 / #113)

- **Problem:** Cenários inválidos na geração/configuração de grupos (como tentar formar grupos de 4 ou 5 elementos para um número impossível de alunos, por exemplo 7 alunos) provocavam exceções não tratadas na camada HTTP (`Servlet Request processing failed` / `500`), em vez de devolverem uma resposta controlada `400` com mensagem clara ao cliente.
- **Evidence:** Antes da correção, a execução da suíte de testes falhava em `GroupContextErrorsTest.generate_impossibleConfiguration_returns400WithMessage` com erro `500` (`Impossível formar grupos de 4 ou 5` com 7 alunos), resultando em `BUILD FAILURE` (`Tests run: 376, Failures: 0, Errors: 1`), conforme registado em `docs/qualidade/evidencias/113-antes-erro-500.png`.
- **Modification:** Padronizou-se o tratamento de erros de domínio/validação na API para que condições inválidas de configuração/entrada sejam mapeadas para respostas HTTP `400` com mensagem explicativa em vez de propagarem como erro interno `500`.
- **Verification:** Após a correção e nova execução de `./mvnw clean test`, `GroupContextErrorsTest` passou a validar corretamente o `400` com mensagem, e a suíte completa terminou com `Tests run: 376, Failures: 0, Errors: 0, Skipped: 0` e `BUILD SUCCESS`, evidenciado em `docs/qualidade/evidencias/113-depois-400-build-success.png`.

### Melhoria 2 — Centralização da URL base da API no `quizApi.js` (#87)

- **Problem:** A URL base da API encontrava-se repetida em múltiplos pontos de `quizApi.js`, aumentando o risco de inconsistências ou erros de digitação quando fosse necessário alterar o endereço ou prefixo da API entre ambientes.
- **Evidence:** A inspeção do módulo `quizApi.js` revelou repetição literal da URL da API em chamadas distintas do serviço de quiz, exigindo edições em vários locais para uma mesma alteração de endpoint/base URL.
- **Modification:** Extraiu-se e centralizou-se a configuração da URL base da API num único ponto dentro de `quizApi.js`, reutilizando essa referência nas respetivas chamadas HTTP.
- **Verification:** Verificou-se o funcionamento da integração do quiz e a compilação/execução do projeto sem regressões após a centralização da URL.

---
## 4. Síntese de Desempenho (JMeter — Issue #80)

Plano executado com **Apache JMeter 5.6.3** sobre `/api/health` (substituindo `/actuator/health`, que devolvia `401` por exigir autenticação), com a reativação da *Baseline* e execução em dois cenários registados em `docs/qualidade/jmeter/resultado.jtl` (**520** pedidos no total: *Baseline* com 1 utilizador e 20 iterações; *Carga* com 50 utilizadores concorrentes, ramp-up de 10 s e 10 iterações por utilizador):

| Cenário | Pedidos | Throughput | Média | Mediana | p95 | Mínimo | Máximo | Taxa de Erro |
|---|---|---|---|---|---|---|---|---|
| **Baseline (1 utilizador)** | 20 | ~27,6/s | 29,9 ms | 5 ms | 10 ms | 1 ms | 506 ms | **0,00%** (`200, true`) |
| **Carga (50 utilizadores)** | 500 | ~50,6/s | 4,6 ms | 3 ms | 8 ms | 1 ms | 298 ms | **0,00%** (`200, true`) |

*Nota — Comparação Baseline vs. Carga e limitação do endpoint:* A substituição de `/actuator/health` por `/api/health` eliminou os erros `401` anteriores (`0%` de erro em ambos os cenários). Na comparação entre cenários, a média da *Baseline* (`29,9 ms`) é superior à da *Carga* (`4,6 ms`) devido ao *warm-up* inicial da JVM no primeiro pedido (`506 ms`), enquanto a mediana (`5 ms` vs. `3 ms`) e o `p95` (`10 ms` vs. `8 ms`) mostram tempos reduzidos e estáveis. Contudo, como `/api/health` apenas devolve `"UP"` sem aceder à base de dados nem às regras de domínio do StudyMatch, não representa uma operação de negócio completa — estando identificado o plano `studymatch-perfil.jmx` (`GET /api/students/{id}/profile` com autenticação) para medir operações relevantes do sistema.

**Operação relevante — perfil do aluno (03/12/2026).** Para cumprir o ponto 8.1, o plano `studymatch-perfil.jmx` mede `GET /api/students/{id}/profile` com autenticação (detalhe em [`jmeter/relatorio-desempenho.md`](jmeter/relatorio-desempenho.md), secção 5):

| Cenário | Pedidos | Throughput | Média | Mediana | p95 | Taxa de Erro |
|---|---|---|---|---|---|---|
| **Baseline (1 utilizador)** | 20 | 0,39/s | 2 590 ms | 2 367 ms | 4 586 ms | **0,00%** |
| **Carga (50 utilizadores)** | 500 | 2,02/s | 21 360 ms | 21 192 ms | 35 988 ms | **21,00%** (`500`) |

Sob carga, as 10 ligações do pool (HikariCP) ficam todas ocupadas e os pedidos que esperam mais de 30 s falham (`Connection is not available, request timed out after 30015ms`, confirmado no log). O gargalo é o acesso à base de dados e não o servidor HTTP (o `/api/health` responde em 3 ms de mediana com a mesma carga). Fica registado como limitação conhecida, com as melhorias propostas: menos consultas por perfil, pool ajustado ao plano Supabase e nova medição.

---

## 5. Síntese de Segurança (OWASP ZAP e Testes Manuais — Issue #82)

- **OWASP ZAP 2.17.0 (baseline scan passivo, 15/11/2026):** **0 FAIL**; frontend com 9 avisos e 59 regras sem problemas; API (`/api/health`) com 2 avisos e 66 regras sem problemas. Os alertas reais concentraram-se em cabeçalhos em falta no servidor que publica o frontend (ex.: `Content-Security-Policy` e anti-clickjacking), enquanto a API já devolve `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY` e `Cache-Control: no-store`.
- **Testes manuais (T1–T6):** corrigidas a remoção de credenciais no frontend e a proteção de rotas/sessões com Spring Security e BCrypt (`401` sem token e `403` em acessos indevidos/IDOR), bem como o bloqueio por força bruta no login (`LoginThrottle` -> `429` após 5 falhas em 15 minutos). Mantêm-se riscos residuais documentados (cabeçalhos no servidor do frontend, token em `localStorage`, estado em memória e contas de demonstração).

---
## 6. Conclusão

O Sprint 3 encerra com ganhos expressivos de cobertura automatizada no backend (**93,9%** de linhas e **86,9%** de ramos no JaCoCo), **Quality Gate Passed** no SonarQube com **0,6%** de duplicação global e **0** problemas de manutenibilidade, **100%** de revisão nas 62 PRs fechadas, testes de desempenho com JMeter executados em *Baseline* (`20` pedidos, média `29,9 ms`, mediana `5 ms`, `p95` `10 ms`, `0%` erro) e *Carga* (`500` pedidos, média `4,6 ms`, mediana `3 ms`, `p95` `8 ms`, `0%` erro) sobre `/api/health` — com a ressalva de complementar futuramente com o cenário funcional `studymatch-perfil.jmx` (`GET /api/students/{id}/profile`) — e correções de segurança validadas.