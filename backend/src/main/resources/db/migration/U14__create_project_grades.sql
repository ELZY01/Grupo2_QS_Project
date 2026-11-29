-- =====================================================
-- StudyMatch - reversão do V14 (notas do trabalho e GIFs)
-- =====================================================

BEGIN;

ALTER TABLE chat_messages DROP COLUMN IF EXISTS gif_url;
DROP TABLE IF EXISTS project_grades;

COMMIT;
