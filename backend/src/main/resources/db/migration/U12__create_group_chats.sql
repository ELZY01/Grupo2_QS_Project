-- =====================================================
-- StudyMatch - reversão do V12 (chats dos grupos)
-- Apaga as mensagens, os ficheiros e as definições dos chats.
-- =====================================================

BEGIN;

DROP TABLE IF EXISTS chat_reads;
DROP TABLE IF EXISTS chat_messages;
DROP TABLE IF EXISTS chat_attachments;
DROP TABLE IF EXISTS group_chat_settings;

COMMIT;
