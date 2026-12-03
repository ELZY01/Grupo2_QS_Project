# Changelog

Todas as alterações relevantes do StudyMatch serão documentadas neste ficheiro.

## [1.1.1] - 2026-12-03

Correções encontradas nos testes de aceitação dos 11 pontos da demonstração final.

### Corrigido
- **Segurança (CWE-915, mass assignment):** criar um estudante com um `"id"` no pedido substituía o estudante existente com esse id. O `id` enviado pelo cliente passa a ser ignorado, com teste de regressão (#165).
- A troca manual de alunos no admin falhava sempre com "IDs obrigatórios": o frontend enviava os IDs com nomes diferentes dos esperados pelo backend (#164).
- A coleção Postman só passava na 1.ª execução (409 por dados repetidos); agora gera número e email únicos em cada execução (#157).

### Qualidade
- Teste de desempenho da operação relevante `GET /api/students/{id}/profile` (JMeter, baseline e carga com mediana e p95) (#163).
- Nova análise SonarQube Cloud com cobertura do JaCoCo: Quality Gate Passed, 91,4% de cobertura, 0,4% de duplicação (#160).
- A versão do backend (`pom.xml`) passa a acompanhar a release.

### Limitações conhecidas
- **Desempenho sob carga:** com 50 utilizadores em simultâneo, o perfil do aluno esgota as 10 ligações à base de dados e 21% dos pedidos falham por tempo de espera (> 30 s). Melhorias previstas: menos consultas por perfil e pool ajustado ao plano Supabase.
- **`CsvImportService.importCsv`:** um método de 260 linhas com complexidade 31 e 75,8% de cobertura; a refatoração fica para a próxima versão. Inclui a expressão regular do email assinalada pelo SonarQube.
- **UC05 (definir competências e associar a UCs):** não tem ecrã na aplicação; as competências e os pesos das UCs são definidos nas migrações SQL.
- **Entrada de dados dos estudantes:** o `POST` e o `PUT` ainda recebem a entidade `Student`; a solução completa é um DTO de entrada.
- **Frontend:** faltam os cabeçalhos `Content-Security-Policy` e anti-clickjacking no servidor que o publica (OWASP ZAP).
- **Sessões:** o token fica no `localStorage` e as sessões ficam em memória (reiniciar o backend termina-as).

## [1.1.0] - 2026-12-01

### Adicionado
- Apagar inscrições do histórico académico e plano de estudos com o semestre de cada UC (#139).
- Separador "Trabalho" do docente (enunciado, data de entrega e alunos por grupo) e separador "Projetos" do aluno, com o grupo, a explicação e as notificações (#106, #137).
- Chat do grupo e chat com o docente, com pedidos, ficheiros e GIFs (#138).
- Avaliação entre pares no fim do trabalho e notas por aluno (#26).
- Troca de alunos entre grupos (#112).
- Importação de estudantes e notas por CSV (#25).
- Coleção Postman com os testes obrigatórios (#79).
- Relatório de qualidade do Sprint 3, análise do SonarQube e guia da demonstração final (#85, #90).

### Corrigido
- Apagar a 1.ª de 3 tentativas de uma UC dava erro 500 (#151).
- "Apagar grupo" passa a pedir confirmação, porque apaga também o chat, as avaliações e as notas (#152).
- A avaliação entre pares só aceita o grupo da geração mais recente (#153).
- O separador "Projetos" faz menos consultas e a verificação a cada 20 s só pede os contadores (#154).
- Comentário da migração dos grupos (#68).

### Base de dados
- Migrações `V8` a `V14` (em `backend/src/main/resources/db/migration`), a correr no Supabase por esta ordem antes de arrancar esta versão.

## [1.0.0] - 2026-11-27

### Adicionado
- Sistema de autenticação e gestão de contas.
- Gestão de estudantes e respetivos perfis académicos.
- Gestão de unidades curriculares e atribuições.
- Sistema de formação de grupos de estudantes.
- Regras de equilíbrio e estatísticas na formação de grupos.
- Testes automatizados para o backend e frontend.
- Documentação técnica, arquitetura e decisões de desenvolvimento.

### Melhorado
- Validação de dados através de Bean Validation.
- Cobertura de testes do backend.

### Tecnologias
- Java 21 e Spring Boot.
- Maven e Hibernate/JPA.
- PostgreSQL com Supabase.
- React e Vite.
- JUnit 5 e Vitest.