ALTER TABLE servico_os ADD COLUMN iniciado_em TIMESTAMP WITH TIME ZONE;
ALTER TABLE servico_os ADD COLUMN concluido_em TIMESTAMP WITH TIME ZONE;
ALTER TABLE servico_os ADD CONSTRAINT ck_servico_os_tempo_execucao
    CHECK (iniciado_em IS NULL OR concluido_em IS NULL OR concluido_em >= iniciado_em);
