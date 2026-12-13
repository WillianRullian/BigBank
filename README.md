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

```
bigbank-domain          regras de negócio puras (sem framework)
bigbank-application     casos de uso e portas (repositórios, hasher, transações)
bigbank-infrastructure  JPA, Flyway, BCrypt, adaptadores das portas
bigbank-api             Spring Boot: REST, JWT, RFC 9457, OpenAPI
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

## Endpoints principais

- `POST /api/v1/auth/login`
- `/api/v1/clientes`, `/api/v1/contas` (depósito, saque, transferência atômica, extrato), `/api/v1/produtos` (cartão, empréstimo, investimento, seguro)
- `POST /api/v1/produtos/emprestimos/simulacao` (público)

Clientes só acessam os próprios recursos; operações administrativas exigem `GESTOR`.

## Autores do projeto original

Victor Samir Ribeiro dos Anjos, João Kassio Ferreira Santos Muniz, Pedro Damasceno do Prado Cabral e Willian Rulian Ferreira dos Anjos.
