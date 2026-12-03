# Relatório de Desempenho - StudyMatch API (#80)
## 1. Endpoint Escolhido
- **Endpoint:** `/api/health` (substituindo `/actuator/health`, que devolvia `401` por exigir autenticação, utilizado para validação de estabilidade e desempenho da API HTTP do Spring Boot).
- **Limitação funcional e próximo plano:** como `/api/health` responde apenas `"UP"` sem tocar na base de dados nem nas regras de domínio do StudyMatch, não representa uma operação de negócio completa; está identificado o plano `studymatch-perfil.jmx` (`GET /api/students/{id}/profile` com login/token e execução separada de baseline e carga) para medir operações relevantes do sistema.

## 2. Metodologia e Execução
O plano de testes foi executado utilizando o **Apache JMeter 5.6.3** com dois cenários distintos:
1. **Baseline:** 1 utilizador executando 20 iterações consecutivas.
2. **Teste de Carga:** 50 utilizadores concorrentes com ramp-up de 10 segundos (e 10 iterações por utilizador), num total de **520 pedidos** na execução completa registada em `docs/qualidade/jmeter/resultado.jtl`.

## 3. Resultados e Métricas

| Cenário / Execução | Amostras (Total) | Throughput | Média (ms) | Mínimo (ms) | Máximo (ms) | Taxa de Erro |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Execução completa (Baseline + Carga em `/api/health`)** | 520 | 47.6/s | 5 ms | 1 ms | 506 ms | 0.00% (`200, true`) |

*Nota sobre a taxa de erro:* A reexecução limpa sobre `/api/health` eliminou os erros `401` das medições anteriores sobre `/actuator/health`, obtendo respostas válidas `200 OK` (`200, true`) com **0.00%** de taxa de erro em todos os 520 pedidos.

## 4. Conclusão
A aplicação demonstrou excelente estabilidade e capacidade de resposta sobre `/api/health`, processando os **520 pedidos** com **0.00% de erro** (`200, true`), um débito de **47.6/s** e um tempo de resposta médio de **5 ms** (mínimo de **1 ms** e máximo de **506 ms**).