-- =============================================================================
-- 01 - Création du rôle tp_api et des bases tp_rest (démo) et tp_rest_test (tests)
-- À exécuter avec un compte d'ADMINISTRATION PostgreSQL (ex. postgres), une seule fois.
-- Le mot de passe n'est PAS écrit dans ce fichier : il est passé en variable psql.
--
--   psql -h localhost -p 5432 -U postgres -d postgres ^
--        -v api_password="<mot_de_passe_local_a_definir>" -f sql/01-create-database-and-role.sql
--
-- Script rejouable : les objets déjà présents ne sont pas recréés.
-- =============================================================================
\set ON_ERROR_STOP on

-- Rôle de connexion de l'application : ni superutilisateur, ni création de bases ou de rôles.
SELECT format('CREATE ROLE tp_api LOGIN PASSWORD %L NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS',
              :'api_password')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'tp_api')
\gexec

-- Si le rôle existait déjà : on réapplique les restrictions et le mot de passe fourni.
SELECT format('ALTER ROLE tp_api LOGIN PASSWORD %L NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS',
              :'api_password')
\gexec

-- Bases dont tp_api est propriétaire
SELECT 'CREATE DATABASE tp_rest OWNER tp_api ENCODING ''UTF8'' TEMPLATE template0'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'tp_rest')
\gexec

SELECT 'CREATE DATABASE tp_rest_test OWNER tp_api ENCODING ''UTF8'' TEMPLATE template0'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'tp_rest_test')
\gexec

-- Droits sur le schéma public de chaque base (schéma choisi pour le TP)
\connect tp_rest
REVOKE ALL ON DATABASE tp_rest FROM PUBLIC;
GRANT CONNECT, TEMPORARY ON DATABASE tp_rest TO tp_api;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
ALTER SCHEMA public OWNER TO tp_api;
GRANT USAGE, CREATE ON SCHEMA public TO tp_api;

\connect tp_rest_test
REVOKE ALL ON DATABASE tp_rest_test FROM PUBLIC;
GRANT CONNECT, TEMPORARY ON DATABASE tp_rest_test TO tp_api;
REVOKE CREATE ON SCHEMA public FROM PUBLIC;
ALTER SCHEMA public OWNER TO tp_api;
GRANT USAGE, CREATE ON SCHEMA public TO tp_api;

-- Vérification : attendu rolsuper=f, rolcreatedb=f, rolcreaterole=f
SELECT rolname, rolsuper, rolcreatedb, rolcreaterole, rolcanlogin FROM pg_roles WHERE rolname = 'tp_api';
SELECT datname, pg_get_userbyid(datdba) AS owner FROM pg_database WHERE datname IN ('tp_rest', 'tp_rest_test');
