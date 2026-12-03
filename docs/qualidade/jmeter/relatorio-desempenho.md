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