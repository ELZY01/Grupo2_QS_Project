# Changelog

Todas as alterações relevantes do StudyMatch serão documentadas neste ficheiro.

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