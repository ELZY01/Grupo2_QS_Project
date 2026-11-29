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
