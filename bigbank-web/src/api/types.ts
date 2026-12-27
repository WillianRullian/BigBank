export type PerfilAcesso = 'GESTOR' | 'CLIENTE';

export type TipoConta = 'CONTA_CORRENTE' | 'CONTA_POUPANCA';

export type TipoTransacao =
  | 'DEPOSITO'
  | 'SAQUE'
  | 'TAXA_SAQUE'
  | 'TAXA_MANUTENCAO'
  | 'RENDIMENTO'
  | 'TRANSFERENCIA_ENVIADA'
  | 'TRANSFERENCIA_RECEBIDA'
  | 'PAGAMENTO_FATURA';

export type TipoProduto =
  | 'CARTAO_CREDITO'
  | 'EMPRESTIMO'
  | 'INVESTIMENTO'
  | 'SEGURO';

export interface UsuarioAutenticado {
  id: string;
  identificador: string;
  nome: string;
  perfil: PerfilAcesso;
}

export interface LoginRequest {
  identificador: string;
  senha: string;
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresAt: string;
  usuario: UsuarioAutenticado;
}

export interface GestorResponse {
  id: string;
  matriculaFuncional: string;
  nome: string;
  login: string;
  ativo: boolean;
}

export interface ClienteResponse {
  id: string;
  nome: string;
  cpfFormatado: string;
  dataNascimento: string;
  endereco: string;
  telefone: string;
  email: string;
  ativo: boolean;
}

export interface ContaResponse {
  id: string;
  numeroConta: number;
  clienteId: string;
  tipo: TipoConta;
  saldo: number;
  saldoDisponivelParaSaque: number;
  limiteChequeEspecial: number | null;
  taxaManutencaoMensal: number | null;
  taxaRendimentoMensalDecimal: number | null;
  diaRendimento: number | null;
  dataUltimoRendimento: string | null;
  ativa: boolean;
  criadaEm: string;
}

export interface TransacaoResponse {
  id: string;
  numeroConta: number;
  tipo: TipoTransacao;
  valor: number;
  saldoAnterior: number;
  saldoPosterior: number;
  descricao: string;
  referenciaTransferenciaId: string | null;
  ocorridaEm: string;
}

export interface TitularResumoResponse {
  numeroConta: number;
  tipo: TipoConta;
  ativa: boolean;
  nomeTitular: string;
  cpfMascarado: string;
}

export interface ProdutoResponse {
  id: string;
  clienteId: string;
  tipo: TipoProduto;
  descricao: string;
  ativo: boolean;
  validadeCartao: string | null;
  limiteTotal: number | null;
  faturaAtual: number | null;
  limiteDisponivel: number | null;
  valorPrincipal: number | null;
  taxaJurosMensalDecimal: number | null;
  parcelas: number | null;
  parcelasPagas: number | null;
  valorParcela: number | null;
  nomeAtivo: string | null;
  valorInicial: number | null;
  taxaRendimentoMensalDecimal: number | null;
  tipoSeguro: string | null;
  valorMensal: number | null;
  cobertura: number | null;
}

export interface SimularEmprestimoRequest {
  valorPrincipal: number;
  taxaJurosMensalPercentual: number;
  parcelas: number;
}

export interface SimulacaoEmprestimoDto {
  valorPrincipal: number;
  taxaJurosMensalPercentual: number;
  parcelas: number;
  valorParcela: number;
  valorTotal: number;
  totalJuros: number;
}

export interface ContasPorTipoResponse {
  tipo: TipoConta;
  quantidade: number;
  saldoTotal: number;
}

export interface ProdutosPorTipoResponse {
  tipo: TipoProduto;
  quantidade: number;
}

export interface DashboardClienteResponse {
  cliente: ClienteResponse;
  saldoTotalContas: number;
  quantidadeContasAtivas: number;
  faturaTotalCartoes: number;
  limiteDisponivelTotalCartoes: number;
  quantidadeProdutosAtivos: number;
  contas: ContaResponse[];
  produtos: ProdutoResponse[];
  ultimasTransacoes: TransacaoResponse[];
}

export interface DashboardGestorResponse {
  totalClientesAtivos: number;
  totalContasAtivas: number;
  saldoTotalSobCustodia: number;
  contasPorTipo: ContasPorTipoResponse[];
  totalProdutosAtivos: number;
  produtosPorTipo: ProdutosPorTipoResponse[];
  transacoesUltimas24h: number;
  volumeUltimas24h: number;
}

export interface PaginaResponse<T> {
  itens: T[];
  pagina: number;
  tamanho: number;
  totalElementos: number;
  totalPaginas: number;
  possuiProxima: boolean;
  possuiAnterior: boolean;
}

export interface ProblemDetail {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  instance?: string;
  campos?: Record<string, string>;
}

export interface ValorOperacaoRequest {
  valor: number;
}

export interface TransferenciaRequest {
  contaOrigem: number;
  contaDestino: number;
  valor: number;
  descricao: string;
}

export interface TransferenciaResponse {
  transferenciaId: string;
  contaOrigem: number;
  contaDestino: number;
  valor: number | string;
}

export interface AtualizarClienteRequest {
  nome: string;
  endereco: string;
  telefone: string;
  email: string;
}

export interface ExtratoQueryParams {
  inicio?: string;
  fim?: string;
  tipo?: TipoTransacao;
  page?: number;
  size?: number;
}
