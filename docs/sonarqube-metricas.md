# Análise de Qualidade — SonarQube e Métrica da Equipa

## 1. Âmbito da análise

Foi utilizado o SonarQube Community Build 26.11.0.134175 para analisar o backend do StudyMatch.

- Projeto: StudyMatch
- Ferramenta: SonarQube Community Build
- Âmbito: Backend
- Quality Gate: Passed

## 2. Complexidade ciclomática

**Finding:** A classe `TeacherGroupService.java` apresenta uma complexidade ciclomática total de 61, o valor mais elevado entre as classes analisadas.

A classe `SnakeGroupFormation.java` apresenta a maior complexidade cognitiva, com 72.

**Why it matters:** Uma complexidade elevada representa mais caminhos de execução e maior dificuldade de compreensão, teste e manutenção.

**Decision:** Manter a implementação atual nesta versão, evitando uma refatoração de risco.

**Action:** Registar `TeacherGroupService.java` como candidata a refatoração, considerando a separação das suas responsabilidades.

*Nota: os valores apresentados são totais por classe. A complexidade do método individual mais complexo ainda necessita de ser identificada.*

## 3. Código duplicado

Resultados do SonarQube:

- Duplicação global: 0,6%
- Linhas duplicadas: 44
- Blocos duplicados: 2
- Ficheiros afetados: 2

Ficheiros identificados:

| Ficheiro | Duplicação |
|---|---:|
| `Competency.java` | 19,6% |
| `CourseUnit.java` | 17,6% |

**Finding:** As duplicações encontram-se concentradas nas duas classes do pacote `model`.

**Why it matters:** A duplicação pode dificultar futuras alterações, uma vez que a mesma lógica ou estrutura pode ter de ser atualizada em vários locais.

**Decision:** Manter o código nesta versão, considerando que a duplicação global é reduzida.

**Action:** Registar as duas classes como candidatas a revisão e eventual refatoração.

## 4. Manutenibilidade

**Finding:** O SonarQube apresenta 0 problemas de manutenibilidade no backend analisado.

**Why it matters:** A análise não identificou problemas classificados pelo SonarQube nesta categoria.

**Decision:** Não realizar alterações sem problemas concretos identificados.

**Action:** Manter os resultados como referência para futuras análises e acompanhar a complexidade de `TeacherGroupService.java`.

## 5. Métrica adicional da equipa — Revisão de Pull Requests

A equipa definiu como regra que cada Pull Request deve ter, no mínimo, um revisor. O autor pode escolher dois ou mais revisores, incluindo todos os membros da equipa.

**Justificação:** A revisão por outro membro da equipa permite analisar as alterações antes da integração, promovendo a qualidade do código e a deteção antecipada de erros.

**Métrica:** Percentagem de Pull Requests com pelo menos um revisor.

**Fórmula:**

PRs com pelo menos um revisor / Total de PRs × 100

**Resultado observado:**

- Pull Requests fechadas: 62
- Pull Requests revistas: 62
- Pull Requests sem revisão: 0
- Percentagem de PRs revistas: 100%

**Conclusão:** A equipa cumpriu a regra definida, uma vez que todas as 62 Pull Requests fechadas foram revistas.

## 6. Conclusão

A análise do backend do StudyMatch apresentou um Quality Gate aprovado, 0,6% de código duplicado e nenhum problema de manutenibilidade identificado pelo SonarQube.

Foram identificadas oportunidades de melhoria na complexidade de `TeacherGroupService.java` e nas duplicações de `Competency.java` e `CourseUnit.java`.

A métrica adicional da equipa apresentou um resultado de 100% de Pull Requests revistas, cumprindo a regra de pelo menos um revisor por Pull Request.

---

# Atualização — SonarQube Cloud (02/12/2026)

> As secções 1 a 5 acima são a análise de 29/11 (SonarQube Community Build) e ficam como registo. Esta atualização repete a análise sobre o `main` de 02/12, que já inclui código posterior (importação CSV #25, chat, avaliação entre pares), para comparar a evolução.

## 6. Âmbito da nova análise

- **Ferramenta:** SonarQube Cloud, análise pelo scanner do Maven (Método A da ficha da UC), sem Docker
- **Âmbito:** backend Java (`backend/`), 7,7k linhas de código, 151 ficheiros de produção
- **Perfil de qualidade:** Sonar way core (Java) · **Quality Gate:** Sonar way → **Passed**
- **Cobertura:** lida do relatório JaCoCo (`target/site/jacoco/jacoco.xml`)

Comando usado (na pasta `backend`, com o token na variável `SONAR_TOKEN`, nunca no `pom.xml`):

```
mvnw -B clean verify org.sonarsource.scanner.maven:sonar-maven-plugin:5.8.0.7211:sonar -Dsonar.organization=<org> -Dsonar.projectKey=<chave> -Dsonar.coverage.jacoco.xmlReportPaths=target/site/jacoco/jacoco.xml
```

> A análise automática da Cloud (sem scanner) mostrava 16k linhas, 9,9% de duplicação e nenhuma cobertura: analisava também o frontend e não compilava o Java. Por isso usou-se o scanner, que analisa só o backend e lê o JaCoCo.

## 7. Comparação 29/11 → 02/12

| Métrica | 29/11 | 02/12 |
|---|---|---|
| Quality Gate | Passed | Passed |
| Cobertura (linhas + condições) | — | 91,4% |
| Cobertura de linhas / condições | — | 93,5% / 86,1% |
| Duplicação | 0,6% (44 linhas) | 0,4% (44 linhas) |
| Classe com maior complexidade ciclomática | `TeacherGroupService` (61) | `ChatService` (107); `TeacherGroupService` subiu para 76 |
| Classe com maior complexidade cognitiva | `SnakeGroupFormation` (72) | `SnakeGroupFormation` (79) |
| Problemas de manutenibilidade | 0 | 0 |
| Problemas no total | — | 5 (3 segurança, 2 fiabilidade) |

A duplicação manteve-se nas mesmas 44 linhas; desceu em percentagem porque o código cresceu.

## 8. Complexidade e cobertura em conjunto

| Classe | Ciclomática | Cognitiva | Cobertura |
|---|---:|---:|---:|
| `ChatService` | 107 | 67 | — |
| `TeacherGroupService` | 76 | — | — |
| `SnakeGroupFormation` | 64 | **79** | 99% |
| `ProjectInsights` | 47 | 50 | 99% |
| `CsvImportService` | — | 46 | **75,8%** |

Isto responde à nota da secção 2 ("a complexidade do método individual mais complexo ainda necessita de ser identificada"): medido por método, `CsvImportService.importCsv` tem **complexidade ciclomática 31 em 260 linhas**, o valor mais alto do backend (o limite habitual é 10). Seguem-se `PeerEvaluationService.submit` (21), `ChatService.send` (21) e `GroupGradeService.setGrades` (18).

Complexidade sozinha não chega para decidir. O `SnakeGroupFormation` é a classe mais complexa (cognitiva 79), mas tem 99% de cobertura: o risco está controlado pelos testes. O `CsvImportService` junta complexidade alta com a cobertura mais baixa dos services (75,8%, 19 linhas e 19 condições por testar).

## 9. Problema de qualidade mais relevante

**Finding:** `CsvImportService.importCsv` é um único método de 260 linhas, complexidade ciclomática 31, com 75,8% de cobertura.

**Why it matters:** é onde um defeito tem mais probabilidade de escapar: muitos caminhos de execução e 19 condições nunca exercitadas pelos testes. O SonarQube não o marca como problema de manutenibilidade (o perfil "Sonar way core" não inclui a regra de complexidade por método), mas as métricas mostram o risco.

**Decision:** não refatorar antes da entrega: alterar um método de 260 linhas na véspera é mais arriscado do que mantê-lo.

**Action:** issue para a versão seguinte: dividir em `validateHeaders`, `parseRow` e `saveStudent` e testar os 19 ramos em falta.

## 10. Problemas reportados (5)

| # | Ficheiro | Problema | Tipo | Decisão |
|---|---|---|---|---|
| 1 | `SecurityConfig` L59 | CSRF desativado | Segurança · High | **Seguro neste caso:** a API é stateless (`SessionCreationPolicy.STATELESS`), a autenticação é por token no cabeçalho `Authorization: Bearer` e não usa cookies nem formulários. Um ataque CSRF depende de o browser enviar credenciais automaticamente (cookies), o que aqui não acontece. |
| 2–3 | `StudentController` L42 e L86 | Entidade JPA `Student` recebida diretamente no `@RequestBody` (CWE-915, mass assignment) | Segurança · High | **Corrigir:** receber um DTO só com os campos editáveis (número, nome, email, curso, ano). Só o admin acede a estes endpoints, o que reduz o impacto, mas o cliente não deve controlar campos como o `id`. |
| 4 | `CsvImportService` L152 | Expressão regular do email com backtracking super-linear (ReDoS) | Fiabilidade · Medium | **Corrigir com a refatoração da secção 9:** limitar o tamanho do email antes do `matches` ou usar a mesma validação `@Email` da entidade. O CSV vem do admin, por isso o risco é baixo. |
| 5 | `ChatDtos` L55 | `record` com campo `byte[]`: `equals`/`hashCode` comparam a referência | Fiabilidade · Medium | **Aceitar:** o record só transporta o ficheiro para download e nunca é comparado. |
