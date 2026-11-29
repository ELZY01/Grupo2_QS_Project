-- =====================================================
-- StudyMatch - reversão do V13 (avaliação entre pares)
-- Apaga as avaliações; os perfis voltam a não as usar.
-- =====================================================

BEGIN;

DROP TABLE IF EXISTS peer_evaluations;
ALTER TABLE group_contexts DROP COLUMN IF EXISTS finished_at;

COMMIT;
