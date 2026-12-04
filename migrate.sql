-- Rulează O DATĂ, după ce aplici patch-ul și înainte de a porni serverul nou.
--   docker exec -i daemon-postgres psql -U daemon_admin -d daemon_db < migrate.sql
--
-- Hibernate 6 pune pe coloanele enum o constrângere CHECK cu valorile de la momentul creării tabelei,
-- iar ddl-auto=update NU o actualizează. Fără asta, CHANGE_ROLE / DEACTIVATE_USER ar da eroare la INSERT.
ALTER TABLE audit_logs DROP CONSTRAINT IF EXISTS audit_logs_action_check;

-- Coloana pentru soft delete (o creează și Hibernate, aici e pentru siguranță).
ALTER TABLE users ADD COLUMN IF NOT EXISTS active boolean NOT NULL DEFAULT true;
