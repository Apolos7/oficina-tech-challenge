CREATE TABLE item_estoque (
    id UUID PRIMARY KEY,
    descricao TEXT NOT NULL CHECK (length(btrim(descricao)) > 0),
    tipo VARCHAR(20) NOT NULL CHECK (tipo IN ('PECA', 'INSUMO')),
    quantidade_disponivel INTEGER NOT NULL DEFAULT 0 CHECK (quantidade_disponivel >= 0),
    versao BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE ordem_servico (
    id UUID PRIMARY KEY,
    cliente_id UUID NOT NULL REFERENCES cliente(id),
    veiculo_id UUID NOT NULL REFERENCES veiculo(id),
    status VARCHAR(30) NOT NULL CHECK (status IN ('RECEBIDA', 'EM_DIAGNOSTICO', 'AGUARDANDO_APROVACAO', 'EM_EXECUCAO', 'FINALIZADA', 'ENTREGUE')),
    forma_encerramento VARCHAR(40) CHECK (forma_encerramento IN ('REPROVACAO_ORCAMENTO_INICIAL', 'ENCERRAMENTO_ATENDENTE', 'CONCLUSAO_SERVICOS')),
    orcamento_enviado BOOLEAN NOT NULL,
    decisao_inicial_registrada BOOLEAN NOT NULL,
    rodada_adicional_em_avaliacao BOOLEAN NOT NULL,
    versao BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE servico_os (
    id UUID PRIMARY KEY,
    ordem_servico_id UUID NOT NULL REFERENCES ordem_servico(id),
    servico_id UUID NOT NULL REFERENCES servico(id),
    descricao TEXT NOT NULL CHECK (length(btrim(descricao)) > 0),
    preco_aplicado NUMERIC NOT NULL CHECK (preco_aplicado >= 0),
    adicional BOOLEAN NOT NULL,
    situacao_orcamentaria VARCHAR(20) NOT NULL CHECK (situacao_orcamentaria IN ('PENDENTE', 'APROVADO', 'RECUSADO')),
    situacao_execucao VARCHAR(20) NOT NULL CHECK (situacao_execucao IN ('NAO_INICIADO', 'EM_EXECUCAO', 'CONCLUIDO'))
);

CREATE TABLE item_do_servico (
    id UUID PRIMARY KEY,
    servico_os_id UUID NOT NULL REFERENCES servico_os(id),
    item_estoque_id UUID NOT NULL REFERENCES item_estoque(id),
    quantidade INTEGER NOT NULL CHECK (quantidade > 0),
    preco_unitario_aplicado NUMERIC NOT NULL CHECK (preco_unitario_aplicado >= 0),
    status VARCHAR(20) NOT NULL CHECK (status IN ('RESERVADO', 'PENDENTE', 'UTILIZADO', 'CANCELADO')),
    UNIQUE (id, item_estoque_id)
);

CREATE TABLE pendencia_estoque (
    item_estoque_id UUID NOT NULL REFERENCES item_estoque(id),
    item_do_servico_id UUID NOT NULL REFERENCES item_do_servico(id),
    quantidade INTEGER NOT NULL CHECK (quantidade > 0),
    PRIMARY KEY (item_estoque_id, item_do_servico_id),
    UNIQUE (item_do_servico_id),
    FOREIGN KEY (item_do_servico_id, item_estoque_id)
        REFERENCES item_do_servico(id, item_estoque_id)
);

CREATE TABLE pedido_compra (
    id UUID PRIMARY KEY,
    item_estoque_id UUID NOT NULL REFERENCES item_estoque(id),
    item_do_servico_id UUID NOT NULL REFERENCES item_do_servico(id),
    quantidade INTEGER NOT NULL CHECK (quantidade > 0),
    status VARCHAR(30) NOT NULL CHECK (status IN ('AGUARDANDO_RECEBIMENTO', 'RECEBIDO')),
    UNIQUE (item_do_servico_id),
    FOREIGN KEY (item_do_servico_id, item_estoque_id)
        REFERENCES item_do_servico(id, item_estoque_id)
);

CREATE INDEX idx_servico_os_ordem ON servico_os(ordem_servico_id);
CREATE INDEX idx_item_servico_servico_os ON item_do_servico(servico_os_id);
CREATE INDEX idx_pendencia_estoque_item ON pendencia_estoque(item_estoque_id);
CREATE INDEX idx_pedido_compra_estoque ON pedido_compra(item_estoque_id);
