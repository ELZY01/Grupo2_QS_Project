# Guia da Demonstração Final — Sprint 3 (Issue #90)

**Objetivo**: Estruturar o guião completo da demonstração final do **StudyMatch** (`v1.0.0`), cobrindo os **11 pontos obrigatórios da secção 17 do enunciado** (funcionalidade, testes, desempenho, métricas de qualidade, melhorias, segurança e release final).

> **Nota**: O guião anterior da *Sprint 2 Review* encontra-se arquivado em [`docs/arquivo/sprint2-review-guide.md`](arquivo/sprint2-review-guide.md).

---

## Parte I — Demonstração Funcional do Produto (Pontos 1 a 4)

### 1. Student Profile — Contribuição do Histórico Académico
* **O que demonstrar**: Selecionar um estudante com notas registadas (ex.: `20260001` ou dados de demonstração da issue #78) e abrir a vista detalhada do perfil (US16).
* **Pontos-chave a explicar**:
    * Ponderação combinada entre **Quiz inicial (83%)** e **Histórico académico / notas por UC (17%)**.
    * Conversão das melhores notas por unidade curricular para níveis (1–5), peso e contribuição na evolução da mascote **Pix**.
    * Explicação transparente sem expor notas individuais noutros ecrãs (RN26).

### 2. Cold Start — Estudante sem Histórico Académico Suficiente
* **O que demonstrar**: Criar ou selecionar um estudante sem notas lançadas e preencher o quiz obrigatório.
* **Pontos-chave a explicar**:
    * O perfil inicial é gerado a **100% com base no quiz** (decisão D8 do ADR-002), sem penalizar competências sem histórico como `0`.
    * Ao registar uma primeira nota em tempo real, o sistema recalcula automaticamente a ponderação de **100% Quiz** para **83% Quiz / 17% Histórico**.

### 3. Group Formation — Geração Automática e Estratégia de Matching
* **O que demonstrar**: Criar um contexto de agrupamento (`POST /api/group-contexts`), selecionar alunos elegíveis (ex.: dataset de demonstração com 20+ alunos), gerar grupos (`POST /api/group-contexts/{id}/generate`) e consultar gerações guardadas (`GET /api/group-contexts/{id}/groups`).
* **Pontos-chave a explicar**:
    * **Dimensão dos grupos (RN21)**: distribuição automática em grupos de **4 ou 5 alunos** (`k = ceil(n / 5)`; ex.: 23 alunos -> `5 + 5 + 5 + 4 + 4`) e rejeição explícita de configurações impossíveis (1, 2, 3, 6, 7 ou 11 alunos).
    * **Estratégia de matching (ADR-003)**: ordenação pela média do perfil com desempate determinístico por número de estudante, distribuição em **serpentina** (`G1, G2, G3, G3, G2, G1...`) e **otimização por complementaridade** nas 4 áreas (aceitando trocas apenas se a diferença entre médias dos grupos permanecer `<= 0,5`).
    * **Explicação por grupo**: apresentação da média do grupo, membro mais forte por competência e diferença face aos restantes grupos.
    * **Alteração ao vivo**: preparar o contexto para alterar dados/elegibilidade na hora caso o docente solicite nova geração durante a demo.

### 4. Team Creativity — Funcionalidades Diferenciadoras da Equipa
* **O que demonstrar**:
    * **Ajuste manual de grupos (UC12 / #23 / #112)**: trocar manualmente dois alunos entre grupos distintos (`POST /api/group-contexts/{id}/swap`), mantendo grupos de 4–5 alunos, recalculando médias, emitindo aviso se a diferença ultrapassar `0,5` (RN24) e registando auditoria (`GroupSwapLog` — RN25).
    * **Animação de carregamento "A formar grupos..."**: entrada dos 4 Pix representativos das 4 áreas de competência a juntarem-se no centro, com duração mínima perceptível e suporte a `prefers-reduced-motion`.

---

## Parte II — Testes Funcionais, Integração e Desempenho (Pontos 5 a 7)

### 5. JUnit — Execução e Discussão de Testes Unitários e de Regressão
* **O que demonstrar**: Correr `./mvnw test` no terminal (ou no IntelliJ) e apresentar a organização das suítes de testes.
* **Pontos-chave a explicar**:
    * **Regressão garantida**: todos os **57 testes do Sprint 2** continuam verdes sem desativações.
    * **Testes da lógica nova (Sprint 3)**: validação das dimensões de grupos (4 ou 5 alunos) e casos de fronteira impossíveis (`1, 2, 3, 6, 7, 11` vs. `12` e `23` alunos), elegibilidade, prevenção de duplicados, determinismo no desempate, *cold start*, complemento de competências e troca manual entre grupos (`GroupGenerationServiceSwapTest`).
    * **Testes de controllers (`@WebMvcTest`)**: cobertura da camada HTTP sem dependência da base de dados.

### 6. Postman — Fluxo Completo de Integração da API
* **O que demonstrar**: Executar a coleção Postman exportada do projeto (`Issue #79`) com asserts automáticos ativos.
* **Pontos-chave a explicar**:
    * **Teste 1 (Operação válida)**: criação ou consulta de estudante/perfil com validação de status HTTP e payload.
    * **Teste 2 (Operação inválida)**: envio de dados inválidos ou identificadores inexistentes e verificação de resposta de erro controlada (`400` / `404`).
    * **Teste 3 (Persistência)**: criação de registo via API seguida de `GET` para confirmar gravação efetiva.
    * **Teste 4 (Fluxo de negócio completo)**: encadeamento de pedidos com variáveis Postman (criar/obter alunos -> associar notas -> consultar perfis -> criar contexto e gerar grupos -> consultar grupos gerados).
    * **Teste 5 (Geração de grupos)**: validação dedicada do endpoint de geração e posterior consulta das equipas persistidas.

### 7. JMeter — Resultados de Baseline e Teste de Carga
* **O que demonstrar**: Apresentar o plano de testes Apache JMeter (`Issue #80`) e comparar os resultados obtidos entre o cenário de *baseline* e o cenário de carga.
* **Pontos-chave a explicar**:
    * **Operação testada e justificação**: endpoint crítico escolhido (ex.: consulta de perfil de estudante ou geração/consulta de grupos).
    * **Configuração dos cenários**: *Baseline* (1 utilizador virtual, poucas iterações) vs. *Load Test* (múltiplos utilizadores concorrentes, *ramp-up* e número de iterações documentados).
    * **Análise comparativa das 5 métricas obrigatórias**: Tempo Médio (*Average*), Mediana (*Median*), Percentil 95 (*p95*), *Throughput* (pedidos/s) e Taxa de Erro (*Error Rate*), interpretando o impacto da concorrência.

---

## Parte III — Qualidade, Segurança e Release Final (Pontos 8 a 11)

### 8. Quality Metrics — JaCoCo, SonarQube e Problema Mais Relevante
* **O que demonstrar**: Apresentar os relatórios do **JaCoCo** (cobertura de linhas e de ramos, incluindo comparação antes/depois e eventuais exclusões justificadas como modelos/DTOs) e do **SonarQube** (complexidade ciclomática, duplicação de linhas, problemas de manutenibilidade e métrica extra da equipa).
* **Pontos-chave a explicar**:
    * Interpretação dos valores em conjunto (não apenas números isolados), destacando como os testes unitários e de fronteira cobrem a lógica crítica de negócio.
    * Identificação do problema de qualidade mais relevante encontrado na análise e decisão sobre o tratamento.

### 9. Improvement — Exemplo Concreto (Antes -> Problema -> Melhoria -> Depois)
* **O que demonstrar**: Mostrar um exemplo real e concreto de melhoria/refatoração aplicado durante o Sprint 3 (com foco em desenho ou manutenibilidade, conforme a secção 11 do enunciado).
* **Pontos-chave a explicar**:
    * **Antes**: estado inicial e evidência objetiva do problema (ex.: erro 500 em vez de 404/400 no quiz, cadeia de `if` em `validateStudent`, duplicação de URL em `quizApi.js` ou remoção de código morto).
    * **Problema**: impacto na manutenibilidade, fiabilidade ou experiência de utilização.
    * **Melhoria**: alteração aplicada e respetiva justificação técnica.
    * **Depois**: evidência após a alteração (testes verdes e nova medição/análise).

### 10. Security — Análise OWASP ZAP e Teste Manual de Segurança
* **O que demonstrar**: Apresentar os resultados do scan automático **OWASP ZAP** e a execução/resultado de pelo menos **um teste manual de segurança** na API (ex.: via Postman).
* **Pontos-chave a explicar**:
    * **OWASP ZAP**: análise de alertas relevantes, componente afetado, avaliação se constituem risco real ou falso positivo e ações tomadas.
    * **Teste manual de segurança**: cenário testado, comportamento esperado, comportamento observado e conclusão.

### 11. Final Release — Versão Final, Build Reprodutível e Execução
* **O que demonstrar**: Apresentar a release **v1.0.0** no GitHub (tag, *Release Notes*, funcionalidades, melhorias, limitações conhecidas como UC14/UC15 e `CHANGELOG.md`) e demonstrar como obter, compilar e executar o projeto de raiz.
* **Pontos-chave a explicar**:
    * **Build reprodutível**: execução limpa via `./mvnw clean test package` (e configuração da base de dados/variáveis conforme o `README.md`), sem depender apenas de configurações locais de IDE.
    * **Arranque da aplicação**: como iniciar backend e frontend para a demonstração final.