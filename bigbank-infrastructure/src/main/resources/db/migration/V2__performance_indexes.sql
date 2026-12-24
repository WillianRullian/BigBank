CREATE INDEX IF NOT EXISTS idx_clientes_ativo_nome ON clientes (ativo, nome);
CREATE INDEX IF NOT EXISTS idx_gestores_ativo_nome ON gestores (ativo, nome);
CREATE INDEX IF NOT EXISTS idx_contas_ativa_tipo ON contas (ativa, tipo);
CREATE INDEX IF NOT EXISTS idx_contas_cliente_ativa ON contas (cliente_id, ativa);
CREATE INDEX IF NOT EXISTS idx_produtos_ativo_tipo ON produtos_bancarios (ativo, tipo);
CREATE INDEX IF NOT EXISTS idx_produtos_cliente_ativo ON produtos_bancarios (cliente_id, ativo);
CREATE INDEX IF NOT EXISTS idx_transacoes_conta_tipo_data ON transacoes (numero_conta, tipo, ocorrida_em DESC);
CREATE INDEX IF NOT EXISTS idx_transacoes_referencia ON transacoes (referencia_transferencia_id);
CREATE INDEX IF NOT EXISTS idx_transacoes_ocorrida_em ON transacoes (ocorrida_em DESC);
