CREATE TABLE fila_priorizacao_os (
    id INTEGER PRIMARY KEY CHECK (id = 1),
    versao BIGINT NOT NULL CHECK (versao >= 0)
);

INSERT INTO fila_priorizacao_os (id, versao) VALUES (1, 0);

CREATE TABLE priorizacao_os (
    ordem_id UUID PRIMARY KEY REFERENCES ordem_servico(id),
    posicao INTEGER NOT NULL UNIQUE CHECK (posicao > 0)
);
