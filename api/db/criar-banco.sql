-- Cria (ou atualiza) o usuario e o banco da API. Executado pelo configurar.ps1:
--   psql -U postgres -v usuario=sol_app -v senha=... -v banco=sol_viagens -f criar-banco.sql
-- O usuario da aplicacao NAO e superusuario: so e dono do proprio banco (menor privilegio).

SELECT format('CREATE ROLE %I LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE', :'usuario')
 WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'usuario') \gexec

SELECT format('ALTER ROLE %I WITH LOGIN PASSWORD %L', :'usuario', :'senha') \gexec

SELECT format('CREATE DATABASE %I OWNER %I ENCODING %L TEMPLATE template0', :'banco', :'usuario', 'UTF8')
 WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = :'banco') \gexec

SELECT format('REVOKE ALL ON DATABASE %I FROM PUBLIC', :'banco') \gexec
