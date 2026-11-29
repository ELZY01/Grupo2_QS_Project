-- =====================================================
-- StudyMatch - reversão do V9 (plano de estudos)
-- Apaga as UCs novas do plano (e os pesos e inscrições
-- delas) e repõe PROG1 e BD como estavam em V3.
-- =====================================================

BEGIN;

DELETE FROM course_unit_competencies
WHERE course_unit_id IN (SELECT id FROM course_units WHERE code IN ('ALGA', 'AM', 'AOC', 'CC', 'MD', 'RC', 'SI', 'FF', 'SIC', 'AED', 'ER', 'EA', 'LP', 'SO', 'COMP', 'LAMM', 'LTW', 'EMP', 'GP', 'IA', 'LAMOV', 'QS', 'EST', 'LAD', 'SEGI', 'SD'));

DELETE FROM enrollments
WHERE course_unit_id IN (SELECT id FROM course_units WHERE code IN ('ALGA', 'AM', 'AOC', 'CC', 'MD', 'RC', 'SI', 'FF', 'SIC', 'AED', 'ER', 'EA', 'LP', 'SO', 'COMP', 'LAMM', 'LTW', 'EMP', 'GP', 'IA', 'LAMOV', 'QS', 'EST', 'LAD', 'SEGI', 'SD'));

DELETE FROM course_units WHERE code IN ('ALGA', 'AM', 'AOC', 'CC', 'MD', 'RC', 'SI', 'FF', 'SIC', 'AED', 'ER', 'EA', 'LP', 'SO', 'COMP', 'LAMM', 'LTW', 'EMP', 'GP', 'IA', 'LAMOV', 'QS', 'EST', 'LAD', 'SEGI', 'SD');

UPDATE course_units SET name = 'Programação I', ects = 6 WHERE code = 'PROG1';
UPDATE course_units SET semester = 1 WHERE code = 'BD';

COMMIT;
