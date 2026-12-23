ALTER TABLE conta
    ADD COLUMN senha_inicial_pendente BOOLEAN NOT NULL DEFAULT TRUE;

INSERT INTO escopo_acesso (codigo, descricao)
VALUES ('conta:alterar-propria-senha', 'Alterar a própria senha');

INSERT INTO papel_escopo (codigo_papel, codigo_escopo)
SELECT codigo, 'conta:alterar-propria-senha' FROM papel_acesso;
