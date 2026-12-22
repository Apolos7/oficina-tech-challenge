INSERT INTO escopo_acesso (codigo, descricao)
VALUES ('notificacao:acompanhar', 'Acompanhar notificações das próprias ordens de serviço');

INSERT INTO papel_escopo (codigo_papel, codigo_escopo)
VALUES ('CLIENTE', 'notificacao:acompanhar');
