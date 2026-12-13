CREATE TABLE servico (
    id UUID PRIMARY KEY,
    descricao TEXT NOT NULL CHECK (length(btrim(descricao)) > 0),
    preco NUMERIC NOT NULL CHECK (preco >= 0)
);
