# BigBank

Refatoração em **Java 24** do sistema bancário acadêmico [BigBankAP2](https://github.com/victorsranjos/BigBankAP2) (UESB – Algoritmo e Programação 2). O código original (JavaFX + arquivos `.dat`) está preservado na branch [`legacy`](../../tree/legacy).

## O que mudou

| Antes (`legacy`) | Agora |
| :--- | :--- |
| JavaFX + NetBeans/Ant | API REST (Spring Boot) + Maven Wrapper, pronta para VS Code |
| `double` para dinheiro | `BigDecimal` com `HALF_EVEN` (`Dinheiro`, `TaxaPercentual`) |
| Serialização `.dat` | SQL com Flyway (H2 em dev, PostgreSQL em produção) |
| Login `admin`/`admin`, senha em texto puro | JWT + BCrypt, perfis `GESTOR` e `CLIENTE` |
| Tabela Price com bug de precedência | Fórmula correta, validada por teste (1000 a 5% em 12x = 112,83) |
| Cartão com dupla dedução de limite | `limiteTotal` imutável, `faturaAtual` controlada |
| Histórico como `List<String>` | Ledger de `Transacao` com saldo anterior/posterior |
| CPF sem dígitos verificadores | Validação mod-11 completa |
| Lógica nos controllers | Arquitetura hexagonal em módulos Maven |

## Arquitetura

### Visão Geral Full-Stack e Arquitetura Hexagonal

```mermaid
flowchart LR
    Web["bigbank-web (React 19 · Vite · Tailwind v4 · TanStack Query)"]

    subgraph Backend["Backend Java 24 / Spring Boot 4.1.3"]
        Api["bigbank-api (REST · JWT RBAC · RFC 9457 · OpenAPI)"]
        App["bigbank-application (Use Cases · Ports · AtorAutenticado · Paginacao)"]
        Domain["bigbank-domain (Regras Puras · Dinheiro HALF_EVEN · Cpf mod-11 · Ledger)"]
        Infra["bigbank-infrastructure (JPA/Hibernate 7 · Locks FOR UPDATE · Flyway · BCrypt)"]
    end

    Db[("Banco SQL (H2 dev / PostgreSQL prod)")]

    Web -->|"HTTPS / JSON + Bearer JWT"| Api
    Api --> App
    App --> Domain
    Infra -->|"Implementa Ports"| App
    Infra --> Domain
    Infra -->|"JDBC Batching + Flyway V1/V2"| Db
```

### Fluxo de Transferência Atômica com Lock Ordenado

```mermaid
sequenceDiagram
    actor C as Cliente (bigbank-web)
    participant API as ContaController
    participant UC as GerenciarContaUseCase
    participant TX as SpringTransactionRunner
    participant DB as H2 / PostgreSQL

    C->>API: GET /api/v1/contas/{destino}/titular-resumo
    API->>DB: Consulta conta ativa + titular
    DB-->>API: Nome + CPF mascarado (***.###.###-**)
    API-->>C: Prévia segura para confirmação

    C->>API: POST /api/v1/contas/transferencias
    API->>UC: transferir(comando, AtorAutenticado)
    UC->>TX: execute()
    TX->>DB: SELECT ... FOR UPDATE (numero_conta ASC)
    UC->>UC: Valida posse da origem e saldo disponível
    UC->>DB: Atualiza saldos + INSERT ledger (enviada/recebida)
    TX-->>UC: COMMIT atômico
    UC-->>API: transferenciaId
    API-->>C: 200 OK + Comprovante (transferenciaId)
```

```
bigbank-domain          regras de negócio puras (sem framework)
bigbank-application     casos de uso e portas (repositórios, hasher, transações)
bigbank-infrastructure  JPA, Flyway (V1/V2), BCrypt, adaptadores e locks pessimistas
bigbank-api             Spring Boot: REST, JWT RBAC, RFC 9457, OpenAPI
bigbank-web             React 19, TypeScript, Vite, Tailwind v4, TanStack Query
```

## Como executar

Pré-requisito: **JDK 24** (`JAVA_HOME` apontando para ele).

```bash
./mvnw clean test          # roda todos os testes
./mvnw -pl bigbank-api -am spring-boot:run
```

Swagger UI: http://localhost:8080/swagger-ui.html

### Primeiro acesso

Não há credencial fixa no código. Para criar o primeiro gestor, defina antes de subir a API:

```bash
BIGBANK_BOOTSTRAP_ENABLED=true
BIGBANK_BOOTSTRAP_LOGIN=seu.login
BIGBANK_BOOTSTRAP_SENHA=uma-senha-forte
```

Depois use `POST /api/v1/auth/login`. Em produção, defina também `BIGBANK_JWT_SECRET` (mínimo 32 bytes) e `BIGBANK_DB_URL`/`BIGBANK_DB_USER`/`BIGBANK_DB_PASSWORD` para PostgreSQL.

### Ambiente de desenvolvimento com dados de teste (perfil `dev`)

O seed automático de dados de teste fica **desabilitado por padrão** e é **bloqueado no perfil `prod`**. Para subir a API localmente já populada de forma idempotente com um gestor administrador, um cliente de teste e uma carteira bancária de exemplo, execute com o perfil `dev`:

```bash
./mvnw -pl bigbank-api -am spring-boot:run -Dspring-boot.run.profiles=dev
```

Credenciais padrão do perfil `dev` (todas sobrescrevíveis via variáveis de ambiente `BIGBANK_SEED_*`):

| Perfil | Identificador (`POST /api/v1/auth/login`) | Senha |
| :--- | :--- | :--- |
| `GESTOR` (Admin) | `admin.bigbank` | `Admin@BigBank2026` |
| `CLIENTE` (Demo) | `teste@bigbank.dev` ou CPF `52998224725` | `Teste@BigBank2026` |

Dados provisionados para o cliente de teste (`Maria Clara Teste`):
- **Contas e extrato**: Conta Corrente (cheque especial R$ 2.500,00, taxa R$ 29,90) e Conta Poupança (rendimento 0,50%/mês, dia 10), com depósitos, saque (com tarifa de 0,2%), transferência entre contas, cobrança de taxa de manutenção e pagamento parcial de fatura.
- **Produtos bancários**: Cartão de Crédito (limite R$ 8.000,00 com compras e pagamento parcial), Empréstimo (R$ 10.000,00 em 24x a 2,50%/mês com 2 parcelas pagas), Investimento (`Tesouro Selic 2029` – R$ 3.500,00) e Seguro (`Seguro Vida e Proteção Financeira` – cobertura R$ 150.000,00).

## Endpoints principais

- `POST /api/v1/auth/login`
- `/api/v1/clientes`, `/api/v1/contas` (depósito, saque, transferência atômica, extrato), `/api/v1/produtos` (cartão, empréstimo, investimento, seguro)
- `POST /api/v1/produtos/emprestimos/simulacao` (público)

Clientes só acessam os próprios recursos; operações administrativas exigem `GESTOR`.

## Interface Web (bigbank-web)

Aplicação web construída com **React 19**, **TypeScript**, **Vite**, **Tailwind CSS v4**, **TanStack Query** e **React Router**, seguindo o sistema visual *Private Banking Ledger* (`bigbank-web/DESIGN.md`) com suporte a temas claro/escuro e acessibilidade WCAG 2.2 AA.

### Como executar localmente

1. Suba a API com dados de teste (perfil `dev`):

```bash
./mvnw -pl bigbank-api -am spring-boot:run -Dspring-boot.run.profiles=dev
```

2. Em outro terminal, instale as dependências e inicie o frontend:

```bash
cd bigbank-web && npm install && npm run dev
```

A aplicação estará disponível em `http://localhost:5173`.

### Rotas principais

- `/login` — autenticação JWT (`CLIENTE` e `GESTOR`)
- `/simulador` — simulador público de empréstimo pela Tabela Price
- `/app` — Portal do Cliente (saldo consolidado, privacidade de valores, ações rápidas, contas, produtos e últimas movimentações)
- `/app/contas` — contas e operações com drawers de Depósito, Saque e Transferência Atômica (confirmação via `titular-resumo` + comprovante)
- `/app/extrato` — extrato paginado com filtros por conta, período e tipo de movimentação
- `/app/perfil` — visualização de identidade (CPF e data de nascimento somente leitura) e edição cadastral
- `/backoffice` — Backoffice do Gestor (indicadores executivos, distribuição por tipo e listagens paginadas de clientes e gestores ativos)

## Autores do projeto original

Victor Samir Ribeiro dos Anjos, João Kassio Ferreira Santos Muniz, Pedro Damasceno do Prado Cabral e Willian Rulian Ferreira dos Anjos.
