INSERT INTO escopo_acesso (codigo, descricao) VALUES
    ('cliente:excluir', 'Excluir clientes'),
    ('veiculo:excluir', 'Excluir veículos');

INSERT INTO papel_escopo (codigo_papel, codigo_escopo) VALUES
    ('ATENDENTE', 'cliente:excluir'),
    ('ATENDENTE', 'veiculo:excluir');
