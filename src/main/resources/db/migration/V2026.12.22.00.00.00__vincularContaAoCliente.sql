ALTER TABLE conta
    ADD COLUMN cliente_id UUID UNIQUE REFERENCES cliente(id);

INSERT INTO papel_acesso (codigo, nome)
VALUES ('CLIENTE', 'Cliente');

INSERT INTO papel_escopo (codigo_papel, codigo_escopo)
VALUES ('CLIENTE', 'cliente:decidir-orcamento');
