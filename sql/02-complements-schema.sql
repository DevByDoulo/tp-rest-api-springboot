-- =============================================================================
-- 02 - Compléments de schéma (reproductible, rejouable)
-- À exécuter avec tp_api sur tp_rest APRÈS le premier démarrage en profil tp
-- (les tables users et products doivent exister) :
--
--   psql -h localhost -p 5432 -U tp_api -d tp_rest -f sql/02-complements-schema.sql
--
-- Pourquoi : ddl-auto=update crée les tables et colonnes manquantes, mais ne remplace pas
-- des migrations : il n'ajoute pas toujours une contrainte à une table déjà existante et
-- ne corrige pas une contrainte déjà présente. Ce script garantit les contraintes attendues
-- même si les tables ont été créées par une version antérieure des entités.
-- =============================================================================
\set ON_ERROR_STOP on

DO $$
BEGIN
    -- Unicité de l'email (couvre aussi les écritures concurrentes)
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uk_users_email') THEN
        ALTER TABLE users ADD CONSTRAINT uk_users_email UNIQUE (email);
    END IF;
    -- Email stocké normalisé (minuscules)
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_users_email_lowercase') THEN
        ALTER TABLE users ADD CONSTRAINT ck_users_email_lowercase CHECK (email = lower(email));
    END IF;
    -- Rôle stocké par libellé, valeurs autorisées
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_users_role') THEN
        ALTER TABLE users ADD CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN'));
    END IF;
    -- Prix strictement positif
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_products_price_positive') THEN
        ALTER TABLE products ADD CONSTRAINT ck_products_price_positive CHECK (price > 0);
    END IF;
END $$;

-- Type exact du prix : NUMERIC(12,2) (aucune perte de précision)
ALTER TABLE products ALTER COLUMN price TYPE numeric(12, 2);

-- Inspection du schéma obtenu
SELECT table_name, column_name, data_type, character_maximum_length, numeric_precision, numeric_scale, is_nullable
FROM information_schema.columns
WHERE table_schema = 'public' AND table_name IN ('users', 'products')
ORDER BY table_name, ordinal_position;

SELECT conrelid::regclass AS table_name, conname, pg_get_constraintdef(oid) AS definition
FROM pg_constraint
WHERE conrelid IN ('users'::regclass, 'products'::regclass)
ORDER BY 1, 2;
