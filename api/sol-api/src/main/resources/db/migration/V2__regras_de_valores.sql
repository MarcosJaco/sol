-- Regras que o próprio banco garante, mesmo se alguém mexer direto nas tabelas.
-- Cada regra só é criada se ainda não existir, para valer tanto num banco novo
-- quanto num banco que veio da versão anterior (em C#).

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_excursoes_tipo') THEN
        ALTER TABLE excursoes ADD CONSTRAINT ck_excursoes_tipo
            CHECK (tipo IN ('bate-e-volta', 'fim-de-semana', 'internacional'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_excursoes_preco') THEN
        ALTER TABLE excursoes ADD CONSTRAINT ck_excursoes_preco
            CHECK (preco IS NULL OR preco >= 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'ck_excursoes_vagas') THEN
        ALTER TABLE excursoes ADD CONSTRAINT ck_excursoes_vagas
            CHECK (vagas_reservadas >= 0 AND (vagas_totais IS NULL OR vagas_totais > 0));
    END IF;
END
$$;
