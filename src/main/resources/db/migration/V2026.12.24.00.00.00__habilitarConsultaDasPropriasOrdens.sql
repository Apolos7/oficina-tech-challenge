INSERT INTO escopo_acesso (codigo, descricao)
VALUES ('ordem:consultar-propria', 'Consultar as próprias ordens de serviço');

INSERT INTO papel_escopo (codigo_papel, codigo_escopo)
VALUES ('CLIENTE', 'ordem:consultar-propria');
