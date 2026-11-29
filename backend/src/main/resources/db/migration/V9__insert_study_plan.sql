-- =====================================================
-- StudyMatch
-- V9: Plano de estudos de Engenharia Informática
--
-- Todas as UCs dos três anos, com ECTS, ano e semestre.
-- Cada UC só existe num semestre: o backend recusa
-- inscrições noutro semestre (EnrollmentService).
--
-- As UCs de V3 mantêm o código (as inscrições já feitas
-- continuam ligadas): PROG1 passa a Algoritmia e
-- Programação (7 ECTS) e BD passa para o 2.º semestre.
--
-- Os pesos ligam cada UC às competências do perfil.
-- ON CONFLICT torna o script seguro de correr de novo.
-- =====================================================

BEGIN;

INSERT INTO course_units
(code, name, ects, academic_year, semester)
VALUES
    -- 1.º ano, 1.º semestre
    ('PROG1', 'Algoritmia e Programação', 7, 1, 1),
    ('ALGA', 'Álgebra Linear e Geometria Analítica', 6, 1, 1),
    ('AM', 'Análise Matemática', 6, 1, 1),
    ('AOC', 'Arquitetura e Organização de Computadores', 6, 1, 1),
    ('CC', 'Competências Comportamentais', 5, 1, 1),
    -- 1.º ano, 2.º semestre
    ('MD', 'Matemática Discreta', 6, 1, 2),
    ('POO', 'Programação Orientada a Objetos', 6, 1, 2),
    ('RC', 'Redes de Computadores', 6, 1, 2),
    ('SI', 'Sistemas de Informação', 5, 1, 2),
    ('FF', 'Fundamentos de Física', 4, 1, 2),
    ('SIC', 'Sociedade da Informação e do Conhecimento', 3, 1, 2),
    -- 2.º ano, 1.º semestre
    ('AED', 'Algoritmos e Estruturas de Dados', 6, 2, 1),
    ('ER', 'Engenharia de Requisitos', 6, 2, 1),
    ('EA', 'Estatística Aplicada', 6, 2, 1),
    ('LP', 'Laboratório de Programação', 6, 2, 1),
    ('SO', 'Sistemas Operativos', 6, 2, 1),
    -- 2.º ano, 2.º semestre
    ('BD', 'Bases de Dados', 6, 2, 2),
    ('COMP', 'Compiladores', 6, 2, 2),
    ('ES', 'Engenharia de Software', 6, 2, 2),
    ('LAMM', 'Laboratório de Aplicações Multimédia', 6, 2, 2),
    ('LTW', 'Laboratório de Tecnologias Web', 6, 2, 2),
    -- 3.º ano, 1.º semestre
    ('EMP', 'Empreendedorismo', 6, 3, 1),
    ('GP', 'Gestão de Projetos', 6, 3, 1),
    ('IA', 'Inteligência Artificial', 6, 3, 1),
    ('LAMOV', 'Laboratório de Aplicações Móveis', 6, 3, 1),
    ('QS', 'Qualidade de Software', 6, 3, 1),
    -- 3.º ano, 2.º semestre
    ('EST', 'Estágio', 8, 3, 2),
    ('LAD', 'Laboratório de Análise de Dados', 6, 3, 2),
    ('SEGI', 'Segurança Informática', 6, 3, 2),
    ('SD', 'Sistemas Distribuídos', 6, 3, 2)
    ON CONFLICT (code) DO UPDATE
    SET name = EXCLUDED.name,
        ects = EXCLUDED.ects,
        academic_year = EXCLUDED.academic_year,
        semester = EXCLUDED.semester;


INSERT INTO course_unit_competencies
(course_unit_id, competency_id, weight)
SELECT
    uc.id,
    c.id,
    dados.weight
FROM (
         VALUES
             ('PROG1', 'PROG', 1.0),
             ('PROG1', 'ORG', 0.3),
             ('ALGA', 'ORG', 0.6),
             ('ALGA', 'PROG', 0.4),
             ('AM', 'ORG', 0.6),
             ('AM', 'PROG', 0.4),
             ('AOC', 'PROG', 0.7),
             ('AOC', 'ORG', 0.4),
             ('CC', 'EQUIPA', 1.0),
             ('CC', 'TEMPO', 0.6),
             ('CC', 'ORG', 0.6),
             ('MD', 'PROG', 0.6),
             ('MD', 'ORG', 0.5),
             ('POO', 'PROG', 1.0),
             ('POO', 'EQUIPA', 0.4),
             ('RC', 'PROG', 0.5),
             ('RC', 'ORG', 0.5),
             ('SI', 'ORG', 0.8),
             ('SI', 'EQUIPA', 0.5),
             ('FF', 'ORG', 0.5),
             ('FF', 'TEMPO', 0.4),
             ('SIC', 'EQUIPA', 0.6),
             ('SIC', 'ORG', 0.4),
             ('AED', 'PROG', 1.0),
             ('AED', 'ORG', 0.4),
             ('ER', 'ORG', 0.8),
             ('ER', 'EQUIPA', 0.7),
             ('ER', 'TEMPO', 0.5),
             ('EA', 'ORG', 0.5),
             ('EA', 'PROG', 0.4),
             ('LP', 'PROG', 1.0),
             ('LP', 'TEMPO', 0.5),
             ('SO', 'PROG', 0.8),
             ('SO', 'ORG', 0.4),
             ('BD', 'PROG', 0.8),
             ('BD', 'ORG', 0.5),
             ('COMP', 'PROG', 1.0),
             ('COMP', 'ORG', 0.4),
             ('ES', 'EQUIPA', 1.0),
             ('ES', 'TEMPO', 0.8),
             ('ES', 'ORG', 0.7),
             ('LAMM', 'PROG', 0.7),
             ('LAMM', 'EQUIPA', 0.6),
             ('LAMM', 'TEMPO', 0.5),
             ('LTW', 'PROG', 0.9),
             ('LTW', 'EQUIPA', 0.5),
             ('LTW', 'TEMPO', 0.5),
             ('EMP', 'EQUIPA', 0.8),
             ('EMP', 'ORG', 0.7),
             ('EMP', 'TEMPO', 0.6),
             ('GP', 'ORG', 1.0),
             ('GP', 'TEMPO', 1.0),
             ('GP', 'EQUIPA', 0.8),
             ('IA', 'PROG', 0.9),
             ('IA', 'ORG', 0.4),
             ('LAMOV', 'PROG', 0.9),
             ('LAMOV', 'EQUIPA', 0.5),
             ('LAMOV', 'TEMPO', 0.5),
             ('QS', 'PROG', 0.7),
             ('QS', 'ORG', 0.7),
             ('QS', 'EQUIPA', 0.6),
             ('EST', 'ORG', 0.8),
             ('EST', 'TEMPO', 0.8),
             ('EST', 'EQUIPA', 0.8),
             ('EST', 'PROG', 0.6),
             ('LAD', 'PROG', 0.8),
             ('LAD', 'ORG', 0.5),
             ('SEGI', 'PROG', 0.8),
             ('SEGI', 'ORG', 0.5),
             ('SD', 'PROG', 0.9),
             ('SD', 'EQUIPA', 0.5)
     ) AS dados(uc_code, competency_code, weight)
         JOIN course_units uc
              ON uc.code = dados.uc_code
         JOIN competencies c
              ON c.code = dados.competency_code
    ON CONFLICT (course_unit_id, competency_id) DO NOTHING;

COMMIT;
