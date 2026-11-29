-- =====================================================
-- StudyMatch - reversão do V10 (informação do trabalho)
-- Remove só as colunas novas; contextos e grupos ficam.
-- =====================================================

BEGIN;

ALTER TABLE group_contexts DROP CONSTRAINT IF EXISTS chk_gc_group_size;
ALTER TABLE group_contexts DROP COLUMN IF EXISTS updated_at;
ALTER TABLE group_contexts DROP COLUMN IF EXISTS group_size;
ALTER TABLE group_contexts DROP COLUMN IF EXISTS due_date;
ALTER TABLE group_contexts DROP COLUMN IF EXISTS description;

COMMIT;
