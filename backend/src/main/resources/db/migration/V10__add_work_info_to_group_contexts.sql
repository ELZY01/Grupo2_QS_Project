-- =====================================================
-- StudyMatch
-- V10: Informação do trabalho nos contextos de grupos
--
-- O docente escreve (ou importa de um PDF/Word/TXT) o
-- enunciado, a data de entrega e quantos alunos quer por
-- grupo. group_size vazio = equilibrado (grupos de 4 ou 5).
-- updated_at muda sempre que o trabalho ou os grupos mudam:
-- é o que acende a notificação do aluno em "Projetos".
--
-- Tem de ser corrida no Supabase antes do merge:
-- o backend usa ddl-auto=validate.
-- =====================================================

BEGIN;

ALTER TABLE group_contexts
    ADD COLUMN IF NOT EXISTS description TEXT;

ALTER TABLE group_contexts
    ADD COLUMN IF NOT EXISTS due_date DATE;

ALTER TABLE group_contexts
    ADD COLUMN IF NOT EXISTS group_size INTEGER;

ALTER TABLE group_contexts
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP;

UPDATE group_contexts
SET updated_at = COALESCE(generated_at, created_at)
WHERE updated_at IS NULL;

-- Apaga primeiro, para o script poder ser corrido mais de uma vez.
ALTER TABLE group_contexts
    DROP CONSTRAINT IF EXISTS chk_gc_group_size;

ALTER TABLE group_contexts
    ADD CONSTRAINT chk_gc_group_size
        CHECK (group_size IS NULL OR group_size BETWEEN 2 AND 10);

COMMIT;
