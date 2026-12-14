CREATE TABLE veiculo_AUD (
    id UUID NOT NULL,
    REV INTEGER NOT NULL REFERENCES REVINFO (REV),
    REVTYPE INTEGER,
    cliente_id UUID,
    placa VARCHAR(7),
    marca TEXT,
    modelo TEXT,
    ano INTEGER,
    PRIMARY KEY (id, REV)
);

CREATE TABLE servico_AUD (
    id UUID NOT NULL,
    REV INTEGER NOT NULL REFERENCES REVINFO (REV),
    REVTYPE INTEGER,
    descricao TEXT,
    preco NUMERIC,
    PRIMARY KEY (id, REV)
);
