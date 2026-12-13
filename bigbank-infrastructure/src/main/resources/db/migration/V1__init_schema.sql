CREATE SEQUENCE seq_numero_conta START WITH 1001 INCREMENT BY 1;

CREATE TABLE clientes (
    id UUID PRIMARY KEY,
    nome VARCHAR(150) NOT NULL,
    cpf VARCHAR(11) NOT NULL UNIQUE,
    data_nascimento DATE NOT NULL,
    endereco VARCHAR(255) NOT NULL,
    telefone VARCHAR(30) NOT NULL,
    email VARCHAR(254) NOT NULL UNIQUE,
    senha_hash VARCHAR(255) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE gestores (
    id UUID PRIMARY KEY,
    matricula_funcional VARCHAR(40) NOT NULL UNIQUE,
    nome VARCHAR(150) NOT NULL,
    login VARCHAR(80) NOT NULL UNIQUE,
    senha_hash VARCHAR(255) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE contas (
    id UUID PRIMARY KEY,
    numero_conta BIGINT NOT NULL UNIQUE,
    cliente_id UUID NOT NULL REFERENCES clientes(id),
    tipo VARCHAR(30) NOT NULL,
    saldo NUMERIC(19, 2) NOT NULL,
    limite_cheque_especial NUMERIC(19, 2),
    taxa_manutencao_mensal NUMERIC(19, 2),
    taxa_rendimento_mensal NUMERIC(19, 6),
    dia_rendimento INTEGER,
    data_ultimo_rendimento DATE,
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    criada_em TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_contas_cliente_id ON contas(cliente_id);

CREATE TABLE transacoes (
    id UUID PRIMARY KEY,
    numero_conta BIGINT NOT NULL REFERENCES contas(numero_conta),
    tipo VARCHAR(40) NOT NULL,
    valor NUMERIC(19, 2) NOT NULL,
    saldo_anterior NUMERIC(19, 2) NOT NULL,
    saldo_posterior NUMERIC(19, 2) NOT NULL,
    descricao VARCHAR(255) NOT NULL,
    referencia_transferencia_id UUID,
    ocorrida_em TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_transacoes_conta_data ON transacoes(numero_conta, ocorrida_em DESC);

CREATE TABLE produtos_bancarios (
    id UUID PRIMARY KEY,
    cliente_id UUID NOT NULL REFERENCES clientes(id),
    tipo VARCHAR(30) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    validade_cartao VARCHAR(7),
    limite_total NUMERIC(19, 2),
    fatura_atual NUMERIC(19, 2),
    valor_principal NUMERIC(19, 2),
    taxa_juros_mensal NUMERIC(19, 6),
    parcelas INTEGER,
    parcelas_pagas INTEGER,
    nome_ativo VARCHAR(120),
    valor_inicial NUMERIC(19, 2),
    taxa_rendimento_mensal NUMERIC(19, 6),
    tipo_seguro VARCHAR(120),
    valor_mensal NUMERIC(19, 2),
    cobertura NUMERIC(19, 2)
);

CREATE INDEX idx_produtos_cliente_id ON produtos_bancarios(cliente_id);
