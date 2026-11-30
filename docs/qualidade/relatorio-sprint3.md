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