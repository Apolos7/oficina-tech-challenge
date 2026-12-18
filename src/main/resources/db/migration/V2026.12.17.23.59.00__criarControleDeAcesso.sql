CREATE TABLE access_role (
    code VARCHAR(40) PRIMARY KEY,
    name VARCHAR(80) NOT NULL
);

CREATE TABLE access_scope (
    code VARCHAR(100) PRIMARY KEY,
    description VARCHAR(200) NOT NULL
);

CREATE TABLE role_scope (
    role_code VARCHAR(40) NOT NULL REFERENCES access_role(code),
    scope_code VARCHAR(100) NOT NULL REFERENCES access_scope(code),
    PRIMARY KEY (role_code, scope_code)
);

CREATE TABLE security_account (
    id UUID PRIMARY KEY,
    username VARCHAR(120) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE security_account_role (
    account_id UUID NOT NULL REFERENCES security_account(id),
    role_code VARCHAR(40) NOT NULL REFERENCES access_role(code),
    PRIMARY KEY (account_id, role_code)
);

INSERT INTO access_role (code, name) VALUES
    ('ADMINISTRADOR', 'Administrador'),
    ('ATENDENTE', 'Atendente'),
    ('MECANICO', 'Mecânico'),
    ('ESTOQUISTA', 'Estoquista');

INSERT INTO access_scope (code, description) VALUES
    ('conta:create', 'Criar contas'),
    ('conta:read', 'Consultar contas'),
    ('cliente:create', 'Cadastrar clientes'),
    ('cliente:read', 'Consultar clientes'),
    ('cliente:update', 'Atualizar clientes'),
    ('cliente:decidir-orcamento', 'Decidir orçamento e serviços adicionais como cliente'),
    ('veiculo:create', 'Cadastrar veículos'),
    ('veiculo:read', 'Consultar veículos'),
    ('veiculo:update', 'Atualizar veículos'),
    ('ordem:receive', 'Receber ordens de serviço'),
    ('ordem:read', 'Consultar ordens de serviço'),
    ('ordem:deliver', 'Registrar entrega de veículos'),
    ('ordem:close', 'Encerrar ordens como atendente'),
    ('ordem:diagnose', 'Diagnosticar ordens de serviço'),
    ('ordem:execute', 'Executar serviços aprovados'),
    ('ordem:finish', 'Finalizar ordens após execução'),
    ('estoque:create', 'Cadastrar itens de estoque'),
    ('estoque:read', 'Consultar estoque'),
    ('estoque:update', 'Atualizar itens de estoque'),
    ('estoque:delete', 'Excluir itens de estoque'),
    ('estoque:entry', 'Registrar entrada de estoque'),
    ('purchase:read', 'Consultar pedidos de compra'),
    ('purchase:create', 'Gerar pedidos de compra'),
    ('purchase:receive', 'Registrar recebimentos de compra'),
    ('servico:create', 'Cadastrar serviços'),
    ('servico:read', 'Consultar catálogo de serviços'),
    ('servico:update', 'Atualizar serviços'),
    ('servico:delete', 'Excluir serviços');

INSERT INTO role_scope (role_code, scope_code)
SELECT 'ADMINISTRADOR', code FROM access_scope WHERE code LIKE 'conta:%';

INSERT INTO role_scope (role_code, scope_code) VALUES
    ('ATENDENTE', 'cliente:create'),
    ('ATENDENTE', 'cliente:read'),
    ('ATENDENTE', 'cliente:update'),
    ('ATENDENTE', 'veiculo:create'),
    ('ATENDENTE', 'veiculo:read'),
    ('ATENDENTE', 'veiculo:update'),
    ('ATENDENTE', 'ordem:receive'),
    ('ATENDENTE', 'ordem:read'),
    ('ATENDENTE', 'ordem:deliver'),
    ('ATENDENTE', 'ordem:close'),
    ('ATENDENTE', 'servico:create'),
    ('ATENDENTE', 'servico:read'),
    ('ATENDENTE', 'servico:update'),
    ('ATENDENTE', 'servico:delete'),
    ('MECANICO', 'ordem:read'),
    ('MECANICO', 'ordem:diagnose'),
    ('MECANICO', 'ordem:execute'),
    ('MECANICO', 'ordem:finish'),
    ('ESTOQUISTA', 'estoque:create'),
    ('ESTOQUISTA', 'estoque:read'),
    ('ESTOQUISTA', 'estoque:update'),
    ('ESTOQUISTA', 'estoque:delete'),
    ('ESTOQUISTA', 'estoque:entry'),
    ('ESTOQUISTA', 'purchase:read'),
    ('ESTOQUISTA', 'purchase:create'),
    ('ESTOQUISTA', 'purchase:receive');
