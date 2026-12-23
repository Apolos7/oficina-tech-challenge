CREATE TABLE papel_acesso (
    codigo VARCHAR(40) PRIMARY KEY,
    nome VARCHAR(80) NOT NULL
);

CREATE TABLE escopo_acesso (
    codigo VARCHAR(100) PRIMARY KEY,
    descricao VARCHAR(200) NOT NULL
);

CREATE TABLE papel_escopo (
    codigo_papel VARCHAR(40) NOT NULL REFERENCES papel_acesso(codigo),
    codigo_escopo VARCHAR(100) NOT NULL REFERENCES escopo_acesso(codigo),
    PRIMARY KEY (codigo_papel, codigo_escopo)
);

CREATE TABLE conta (
    id UUID PRIMARY KEY,
    nome_usuario VARCHAR(120) NOT NULL UNIQUE,
    hash_senha VARCHAR(100) NOT NULL,
    ativa BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE conta_papel (
    conta_id UUID NOT NULL REFERENCES conta(id),
    codigo_papel VARCHAR(40) NOT NULL REFERENCES papel_acesso(codigo),
    PRIMARY KEY (conta_id, codigo_papel)
);

INSERT INTO papel_acesso (codigo, nome) VALUES
    ('ADMINISTRADOR', 'Administrador'),
    ('ATENDENTE', 'Atendente'),
    ('MECANICO', 'Mecânico'),
    ('ESTOQUISTA', 'Estoquista');

INSERT INTO escopo_acesso (codigo, descricao) VALUES
    ('conta:criar', 'Criar contas'),
    ('conta:consultar', 'Consultar contas'),
    ('cliente:cadastrar', 'Cadastrar clientes'),
    ('cliente:consultar', 'Consultar clientes'),
    ('cliente:atualizar', 'Atualizar clientes'),
    ('cliente:decidir-orcamento', 'Decidir orçamento e serviços adicionais como cliente'),
    ('veiculo:cadastrar', 'Cadastrar veículos'),
    ('veiculo:consultar', 'Consultar veículos'),
    ('veiculo:atualizar', 'Atualizar veículos'),
    ('ordem:receber', 'Receber ordens de serviço'),
    ('ordem:consultar', 'Consultar ordens de serviço'),
    ('ordem:registrar-entrega', 'Registrar entrega de veículos'),
    ('ordem:encerrar', 'Encerrar ordens como atendente'),
    ('ordem:diagnosticar', 'Diagnosticar ordens de serviço'),
    ('ordem:executar', 'Executar serviços aprovados'),
    ('ordem:finalizar', 'Finalizar ordens após execução'),
    ('estoque:cadastrar', 'Cadastrar itens de estoque'),
    ('estoque:consultar', 'Consultar estoque'),
    ('estoque:atualizar', 'Atualizar itens de estoque'),
    ('estoque:excluir', 'Excluir itens de estoque'),
    ('estoque:registrar-entrada', 'Registrar entrada de estoque'),
    ('pedido-compra:consultar', 'Consultar pedidos de compra'),
    ('pedido-compra:gerar', 'Gerar pedidos de compra'),
    ('pedido-compra:registrar-recebimento', 'Registrar recebimentos de compra'),
    ('servico:cadastrar', 'Cadastrar serviços'),
    ('servico:consultar', 'Consultar catálogo de serviços'),
    ('servico:atualizar', 'Atualizar serviços'),
    ('servico:excluir', 'Excluir serviços');

INSERT INTO papel_escopo (codigo_papel, codigo_escopo)
SELECT 'ADMINISTRADOR', codigo FROM escopo_acesso WHERE codigo LIKE 'conta:%';

INSERT INTO papel_escopo (codigo_papel, codigo_escopo) VALUES
    ('ATENDENTE', 'cliente:cadastrar'),
    ('ATENDENTE', 'cliente:consultar'),
    ('ATENDENTE', 'cliente:atualizar'),
    ('ATENDENTE', 'veiculo:cadastrar'),
    ('ATENDENTE', 'veiculo:consultar'),
    ('ATENDENTE', 'veiculo:atualizar'),
    ('ATENDENTE', 'ordem:receber'),
    ('ATENDENTE', 'ordem:consultar'),
    ('ATENDENTE', 'ordem:registrar-entrega'),
    ('ATENDENTE', 'ordem:encerrar'),
    ('ATENDENTE', 'servico:cadastrar'),
    ('ATENDENTE', 'servico:consultar'),
    ('ATENDENTE', 'servico:atualizar'),
    ('ATENDENTE', 'servico:excluir'),
    ('MECANICO', 'ordem:consultar'),
    ('MECANICO', 'ordem:diagnosticar'),
    ('MECANICO', 'ordem:executar'),
    ('MECANICO', 'ordem:finalizar'),
    ('ESTOQUISTA', 'estoque:cadastrar'),
    ('ESTOQUISTA', 'estoque:consultar'),
    ('ESTOQUISTA', 'estoque:atualizar'),
    ('ESTOQUISTA', 'estoque:excluir'),
    ('ESTOQUISTA', 'estoque:registrar-entrada'),
    ('ESTOQUISTA', 'pedido-compra:consultar'),
    ('ESTOQUISTA', 'pedido-compra:gerar'),
    ('ESTOQUISTA', 'pedido-compra:registrar-recebimento');
