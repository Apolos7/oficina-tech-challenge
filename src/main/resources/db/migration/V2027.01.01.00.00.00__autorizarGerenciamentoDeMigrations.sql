INSERT INTO escopo_acesso (codigo, descricao)
VALUES ('migration:gerenciar', 'Consultar, validar e executar migrations do banco');

INSERT INTO papel_escopo (codigo_papel, codigo_escopo)
VALUES ('ADMINISTRADOR', 'migration:gerenciar');
