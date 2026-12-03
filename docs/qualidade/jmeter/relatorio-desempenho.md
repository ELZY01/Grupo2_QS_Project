# Relatório de Desempenho - StudyMatch API (#80)
## 1. Endpoint Escolhido
- **Endpoint:** `/api/health` (substituindo `/actuator/health`, que devolvia `401` por exigir autenticação, utilizado para validação de estabilidade e desempenho da API HTTP do Spring Boot).
- **Limitação funcional e próximo plano:** como `/api/health` responde apenas `"UP"` sem tocar na base de dados nem nas regras de domínio do StudyMatch, não representa uma operação de negócio completa; está identificado o plano `studymatch-perfil.jmx` (`GET /api/students/{id}/profile` com login/token e execução separada de baseline e carga) para medir operações relevantes do sistema.

## 2. Metodologia e Execução
O plano de testes foi executado utilizando o **Apache JMeter 5.6.3** com dois cenários distintos:
1. **Baseline:** 1 utilizador executando 20 iterações consecutivas.
2. **Teste de Carga:** 50 utilizadores concorrentes com ramp-up de 10 segundos (e 10 iterações por utilizador), num total de **520 pedidos** na execução completa registada em `docs/qualidade/jmeter/resultado.jtl`.

## 3. Resultados e Métricas

| Cenário | Pedidos | Throughput | Média | Mediana | p95 | Mínimo | Máximo | Taxa de Erro |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Baseline (1 utilizador)** | 20 | ~27.6/s | 29,9 ms | 5 ms | 10 ms | 1 ms | 506 ms | 0.00% (`200, true`) |
| **Carga (50 utilizadores)** | 500 | ~50.6/s | 4,6 ms | 3 ms | 8 ms | 1 ms | 298 ms | 0.00% (`200, true`) |

*Nota sobre a taxa de erro e comparação Baseline vs. Carga:* A reexecução limpa sobre `/api/health` eliminou os erros `401` das medições anteriores sobre `/actuator/health`, obtendo respostas `200 OK` (`200, true`) com **0.00%** de taxa de erro em ambos os cenários registados em `docs/qualidade/jmeter/resultado.jtl`. Na comparação entre cenários, a média da *Baseline* (`29,9 ms`) é superior à da *Carga* (`4,6 ms`) devido ao *warm-up* inicial da JVM no primeiro pedido (`506 ms`), enquanto a mediana (`5 ms` vs. `3 ms`) e o `p95` (`10 ms` vs. `8 ms`) evidenciam tempos baixos e estáveis sobre um endpoint leve sem acesso a base de dados.

## 4. Conclusão
A aplicação respondeu sem erros (`0.00%`, `200, true`) sobre `/api/health` tanto na *Baseline* (`20` pedidos, média `29,9 ms`, mediana `5 ms`, `p95` `10 ms`, máx. `506 ms`) como na *Carga* (`500` pedidos, média `4,6 ms`, mediana `3 ms`, `p95` `8 ms`, máx. `298 ms`), com a diferença média entre cenários explicada pelo *warm-up* inicial da JVM e o throughput mais elevado sob concorrência (`~50.6/s` vs. `~27.6/s`). Ainda assim, por se tratar de um endpoint de *healthcheck* sem acesso a base de dados nem lógica de negócio, estes resultados não substituem a medição de operações funcionais — ficando reservada para o plano `studymatch-perfil.jmx` (`GET /api/students/{id}/profile`) a validação de desempenho sobre uma operação relevante do StudyMatch.

---

## 5. Operação relevante: perfil do aluno (03/12/2026)

> As secções 1 a 4 acima medem o `/api/health` (infraestrutura HTTP). Esta secção cumpre o ponto 8.1 do enunciado, que pede uma operação relevante do StudyMatch, e executa o plano `studymatch-perfil.jmx` referido na secção 1.

### 5.1 Operação escolhida e justificação

- **Endpoint:** `GET /api/students/{id}/profile` (aluno 5: quiz feito e 2 UCs concluídas, origem Misto)
- **Porquê:** é a operação central do StudyMatch. Combina o quiz com o histórico académico (ADR-002), é usada nos ecrãs do aluno, do docente e do admin e é a base da formação de grupos. Lê várias tabelas (aluno, inscrições, UCs, competências, respostas do quiz, avaliações entre pares), por isso mede a aplicação e a base de dados, e não só o servidor HTTP. É também o primeiro exemplo dado no enunciado.
- **Fluxo do plano:** um *setUp Thread Group* faz `POST /api/auth/login` uma vez e guarda o token; os utilizadores virtuais pedem o perfil com `Authorization: Bearer <token>` e validam `200` e a presença de `competencies`.
- **Ambiente:** backend local (`localhost:8080`), base de dados Supabase (PostgreSQL, região eu-west-2), pool de ligações por omissão do Spring Boot (HikariCP, 10 ligações, espera máxima de 30 s), Apache JMeter 5.6.3 em modo não gráfico.

```
jmeter -n -t studymatch-perfil.jmx -Jthreads=1 -Jrampup=1 -Jloops=20 -JstudentId=5 -l baseline.jtl -e -o baseline-html
jmeter -n -t studymatch-perfil.jmx -Jthreads=50 -Jrampup=10 -Jloops=10 -JstudentId=5 -l carga.jtl -e -o carga-html
```

### 5.2 Resultados (linha `GET /api/students/{id}/profile`, sem o pedido de login)

| Cenário | Pedidos | Throughput | Média | Mediana | p90 | p95 | p99 | Mínimo | Máximo | Taxa de erro |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **Baseline (1 utilizador, 20 pedidos)** | 20 | 0,39/s | 2 590 ms | 2 367 ms | 3 551 ms | 4 586 ms | 4 640 ms | 1 906 ms | 4 640 ms | **0,00%** |
| **Carga (50 utilizadores, ramp-up 10 s, 10 iterações)** | 500 | 2,02/s | 21 360 ms | 21 192 ms | 32 441 ms | 35 988 ms | 43 689 ms | 1 602 ms | 57 742 ms | **21,00%** (105 × `500`) |

Resultados brutos: `perfil-baseline.jtl` e `perfil-carga.jtl` (nesta pasta).

### 5.3 Comparação e interpretação

1. **Mesmo sem carga, o perfil é lento (mediana de 2,4 s).** O cálculo faz várias consultas à base de dados, e cada uma é uma ida e volta à Supabase, fora da máquina local.
2. **A aplicação não escala com a carga.** Com 50 vezes mais utilizadores, o throughput só sobe cerca de 5 vezes (0,39/s → 2,02/s) e a mediana passa de 2,4 s para 21,2 s: os pedidos ficam em fila.
3. **Causa dos erros, confirmada no log do backend:** `HikariPool-1 - Connection is not available, request timed out after 30015ms (total=10, active=10, idle=0, waiting=25)`. As 10 ligações estavam todas ocupadas e chegaram a estar 25 pedidos à espera; quem esperou mais de 30 s recebeu `500`. Por isso o p95 (36 s) e o p99 (44 s) ultrapassam os 30 s e os erros só aparecem depois de a fila crescer.
4. **Comparação com o `/api/health` (secções 3 e 4):** o mesmo servidor responde ao *healthcheck* em 3 ms de mediana com 50 utilizadores. O gargalo não é o HTTP nem o Spring: é o acesso à base de dados.

### 5.4 Decisão e próximos passos

- **Decisão:** não alterar a configuração antes da entrega. Mudar o pool ou as consultas sem nova medição é arriscado, e o uso real esperado (uma turma a consultar o perfil, não 50 pedidos em simultâneo) é bem menor do que o cenário de carga.
- **Melhorias identificadas, por ordem de impacto:**
  1. **Reduzir o número de consultas por perfil** (por exemplo, carregar inscrições e UCs numa só consulta com `JOIN FETCH` e guardar em cache as competências, que quase nunca mudam). Ataca a causa: menos tempo por pedido liberta as ligações mais depressa.
  2. **Ajustar o pool** (`spring.datasource.hikari.maximum-pool-size`) ao limite de ligações do plano Supabase, e voltar a medir.
  3. **Base de dados mais próxima do servidor** em produção, para baixar a latência de cada consulta.
- **Como verificar:** repetir os dois cenários com o mesmo plano e comparar a mediana, o p95 e a taxa de erro com a tabela 5.2.

> Nota sobre a secção 3: no `resultado.jtl`, o throughput da baseline do `/api/health` é 31,9/s (20 pedidos); o valor 27,6/s vem da execução anterior sobre `/actuator/health`.

