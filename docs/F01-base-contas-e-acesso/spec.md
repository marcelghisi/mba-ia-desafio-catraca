# Spec: Base, contas e acesso

## 1. Technical Overview

**O quê:** o esqueleto executável da Catraca e o contexto `accounts`. Inclui backend em Spring Boot, frontend em Angular servido pelo backend, Postgres, scripts de ambiente, seed, cadastro, login, logout e controle de acesso por papel.

**Por quê:** as outras seis features partem daqui. A estrutura de pastas, o formato de erro, o contrato da API, os testes e os gates definidos nesta feature são o padrão do projeto.

**Scope**

**Included:**
- Projetos `backend/` e `frontend/`, imagem única do produto e Compose com dois serviços: `web` e `db`.
- `scripts/up.sh`, `down.sh`, `seed.sh` e `gates.sh`.
- Contexto `accounts`: conta, papel, cadastro, autenticação por sessão e logout.
- Área de organizador com acesso restrito, ainda sem eventos.
- Chave de parceiro gravada pela seed.
- Contrato da API interna em `api/accounts.yaml`, com tipos gerados para o Angular.
- Estilo base da interface, reutilizado pelas demais features.
- README e AGENTS.md atualizados.

**Excluded:**
- Gateway simulado e qualquer código do contexto `ticketing`.
- Rotas `/api/partner/**` e a verificação da chave de parceiro em requisições.
- Lista e gestão de eventos, vitrine e "Meus ingressos".

**Output contracts (Provides):**

| Saída | Forma |
|---|---|
| Sessão autenticada com identificador e papel | principal de segurança com `accountId` (UUID) e `role`, disponível a qualquer controller |
| Contas da seed | dois organizadores e um participante na tabela `accounts` |
| Chave de parceiro | hash SHA-256 na tabela `partner_keys`, valor em texto só no README |

## 2. Architecture Impact

Dois contextos de domínio: `accounts`, criado aqui, e `ticketing`, criado pela próxima feature. Nenhum acessa o modelo do outro; a ligação é o identificador da conta.

```mermaid
graph TD
    U[Navegador] --> S["web: Spring Boot, porta 8080 no container"]
    S --> NG["Angular compilado (arquivos estáticos)"]
    S --> SEC["platform: sessão, CSRF, papéis"]
    SEC --> API["accounts/api"]
    API --> APP["accounts/application"]
    APP --> DOM["accounts/domain"]
    INF["accounts/infrastructure"] --> DOM
    APP --> INF
    INF --> DB["db: Postgres 18"]
    SEED["scripts/seed.sh"] --> APP
    OAS["api/accounts.yaml"] -.->|gera tipos| NG
    OAS -.->|valida respostas nos testes| API
```

A seta de `application` para `infrastructure` é de execução: em código, `application` só conhece as interfaces do domínio, e o Spring injeta a implementação.

**Regras de dependência, verificadas por teste de arquitetura:**
- `domain` não depende de Spring, JDBC nem das outras camadas.
- `application` depende de `domain`; não depende de `api` nem de `infrastructure`.
- `api` chama `application`, nunca `infrastructure`.
- Nenhum contexto importa pacote `domain` ou `infrastructure` de outro.

## 3. Technical Decisions

Restrições já decididas em `docs/decisions/technical-decisions-fundacao.md`: TD-01 (stack), TD-06 (testes), TD-07 (portas), TD-08 (acesso ao banco) e TD-09 (DDD).

| Decision | Chosen Approach | Alternative Considered | Trade-off |
|---|---|---|---|
| Contextos | `accounts` e `ticketing` | três contextos, separando eventos e ingressos | `ticketing` fica maior, mas compra e cancelamento cabem em uma transação dentro de um contexto |
| Profundidade do DDD | quatro camadas, agregados mínimos, sem eventos de domínio | layered tradicional | mais classes que o layered, em troca de regras testáveis sem Spring |
| Contrato da API interna | OpenAPI escrito antes, um arquivo por contexto ou feature em `api/` | OpenAPI gerado do Java | um arquivo a mais para manter; divergência quebra os gates |
| Sessão | memória do servidor, cookie `HttpOnly` | Spring Session no Postgres; JWT | reiniciar o container encerra as sessões |
| Senha | bcrypt, sem tamanho mínimo, máximo de 72 bytes | exigir tamanho mínimo | senha fraca é aceita, porque o brief não pede a regra |
| Endereços do Angular | qualquer `GET` fora de `/api` e `/actuator` que não seja arquivo devolve `index.html` | lista de rotas no backend | endereço inexistente responde 200, e o Angular mostra a página de não encontrado |

**Decisões menores assumidas, para revisão:**
- Depois do cadastro, a pessoa vai para o login com um aviso de sucesso; não entra automaticamente.
- Depois do login, o organizador vai para `/organizer` e o participante para `/`. Se a pessoa tentou abrir um endereço interno antes, volta para ele.
- E-mail é comparado sem diferenciar maiúsculas, sem espaços nas pontas, com até 254 caracteres. Nome tem até 200.
- Campo `role` enviado no cadastro é ignorado.
- O Actuator expõe apenas `/actuator/health`, usado pelo healthcheck.
- O Node do host só é usado em worktree, para achar porta livre. No clone principal bastam Docker e Git.

**Fatos verificados em teste descartável** com Spring Boot 4.2.1, Java 25, Angular 22.3 e Postgres 18:
- `csrf.spa()` funciona com o suporte padrão do `HttpClient` do Angular.
- `swagger-request-validator-mockmvc` 3.0.0 e `archunit-junit5` 1.5.1 funcionam nessa stack e acusam erros propositais.
- `openapi-typescript` 7.13.0 só aceita TypeScript 5, e o Angular 22 usa o 6. Por isso ele fica em `tools/api-types/`, com dependências próprias.

## 4. Component Overview

**Raiz e ambiente:**

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `Dockerfile` | New | imagem do produto e dos gates | estágios de build do Angular, build do Java, checagens do frontend, testes do backend e execução |
| `.dockerignore` | New | contexto de build | excluir `.claude/`, `.agents/`, `.isys/`, `docs/`, `.git`, `node_modules`, `target`, `dist` |
| `compose.yaml` | New | ambiente do produto | `web` com porta `${WEB_PORT:-4123}`; `db` sem porta no host; healthchecks; sem `name` nem `container_name` |
| `compose.gates.yaml` | New | ambiente dos gates | banco próprio, sem porta no host |
| `scripts/up.sh` | New | subir | escolher porta, construir, esperar ficar saudável, imprimir endereços |
| `scripts/down.sh` | New | derrubar | remover containers, redes e volumes do produto e dos gates |
| `scripts/seed.sh` | New | repetir a seed | executar a seed contra o ambiente no ar |
| `scripts/gates.sh` | New | gates | executar todos e sair com erro se um falhar |
| `.gitignore` | Modified | arquivos locais | `.web-port`, `node_modules/`, `target/`, `dist/`, `.angular/` |
| `api/accounts.yaml` | New | contrato OpenAPI | rotas da seção 5 |
| `tools/api-types/package.json` | New | gerador de tipos | `openapi-typescript` isolado |
| `README.md`, `AGENTS.md` | Modified | documentação | comandos, endereços, credenciais, chave, mapa e situação atual |

**Backend**, em `backend/src/main/java/catraca/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `CatracaApplication.java` | New | entrada | iniciar a aplicação |
| `platform/SecurityConfig.java` | New | segurança | sessão, CSRF, login, logout e papéis por caminho |
| `platform/SpaConfig.java` | New | frontend | servir arquivos e devolver `index.html` nos endereços do Angular |
| `platform/ApiErrorHandler.java` | New | erros | converter exceções no formato único de erro |
| `accounts/domain/Account.java` | New | agregado | conta com papel; a fábrica de cadastro só cria participante |
| `accounts/domain/Email.java` | New | objeto de valor | formato e normalização |
| `accounts/domain/Role.java` | New | papel | `ORGANIZER` e `PARTICIPANT` |
| `accounts/domain/RawPassword.java` | New | objeto de valor | não vazia, até 72 bytes em UTF-8, nunca impressa |
| `accounts/domain/Accounts.java` | New | repositório (interface) | buscar por e-mail e incluir |
| `accounts/domain/PasswordHasher.java` | New | interface | gerar hash |
| `accounts/application/RegisterParticipant.java` | New | caso de uso | validar, recusar e-mail repetido, gravar |
| `accounts/application/SeedAccounts.java` | New | caso de uso | garantir contas e chave, sem alterar as existentes |
| `accounts/infrastructure/JdbcAccounts.java` | New | repositório | SQL com `JdbcClient`; violação de unicidade vira e-mail repetido |
| `accounts/infrastructure/JdbcPartnerKeys.java` | New | chave de parceiro | gravar o hash |
| `accounts/infrastructure/BcryptPasswordHasher.java` | New | hash | bcrypt |
| `accounts/infrastructure/AccountUserDetailsService.java` | New | login | ligar a conta ao Spring Security |
| `accounts/infrastructure/SeedRunner.java` | New | seed | rodar na subida e no modo só seed |
| `accounts/api/AccountController.java` | New | HTTP | cadastro |
| `accounts/api/SessionController.java` | New | HTTP | consulta da sessão |
| `accounts/api/OrganizerProfileController.java` | New | HTTP | perfil do organizador |

**Frontend**, em `frontend/src/app/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `app.routes.ts` | New | rotas | uma linha por feature, com carregamento sob demanda |
| `../styles.css` | New | estilo base | variáveis e classes da tabela de estilo abaixo |
| `core/session.service.ts` | New | sessão | carregar, entrar, sair e expor usuário e papel |
| `core/organizer.guard.ts` | New | acesso | levar visitante ao login e participante ao aviso de acesso restrito |
| `core/unauthenticated.interceptor.ts` | New | sessão encerrada | limpar a sessão local e levar ao login em resposta 401 |
| `core/shell.component.ts` | New | moldura | nome da pessoa e ações de entrar, criar conta e sair |
| `api/accounts.api.ts` | New, gerado | tipos | saída do gerador; versionado e nunca editado à mão |
| `features/accounts/login.page.ts` | New | `/login` | formulário e mensagem de erro |
| `features/accounts/register.page.ts` | New | `/register` | formulário e erros por campo |
| `features/home/home.page.ts` | New | `/` | página inicial; a vitrine a substitui depois |
| `features/organizer/organizer.page.ts` | New | `/organizer` | área de organizador, com o nome vindo da API |
| `features/not-found/not-found.page.ts` | New | endereço inexistente | aviso de página não encontrada |

**Estilo base**, desenhado em `docs/design/catraca.pen`. Os valores abaixo bastam para implementar sem abrir o desenho. Se o desenho divergir do enunciado ou do contrato, vale o enunciado, depois o contrato. Aparência não é critério de aceite.

| Variável CSS | Valor | Uso |
|---|---|---|
| `--bg` | `#F6F7F9` | fundo da página e cabeçalho de tabela |
| `--surface` | `#FFFFFF` | topo, painéis, campos e linhas de tabela |
| `--text` | `#1F2937` | texto |
| `--text-muted` | `#4B5563` | texto secundário |
| `--line` | `#D9DEE5` | divisórias e borda de painel |
| `--field-border` | `#768294` | borda de campo e de botão secundário |
| `--accent` / `--on-accent` | `#0F6B63` / `#FFFFFF` | botão principal e links / texto do botão |
| `--danger` / `--danger-bg` | `#B42318` / `#FDECEA` | erro e recusado |
| `--success` / `--success-bg` | `#166534` / `#E3F6E9` | sucesso, confirmado e publicado |
| `--pending` / `--pending-bg` | `#854D0E` / `#FEF3C7` | pendente e rascunho |
| `--neutral` / `--neutral-bg` | `#374151` / `#E5E7EB` | cancelado |
| `--info` / `--info-bg` | `#1E40AF` / `#DFEAFE` | estornado |
| `--radius` | `6px` | cantos |

| Elemento | Medidas |
|---|---|
| Fonte | `Inter, system-ui, sans-serif`, sem baixar fonte externa; altura de linha 1,5 |
| Título de página, título de seção, texto, apoio | 28, 20, 16 e 14 px; títulos com peso 600 |
| Topo | 64 px de altura, 32 px de margem lateral, divisória embaixo |
| Painel de formulário | 400 px de largura, 32 px de espaço interno, 20 px entre itens, centralizado |
| Campo | rótulo de 14 px acima, caixa de 44 px; com erro, borda `--danger` de 2 px e mensagem de 14 px abaixo |
| Botão principal e secundário | 44 e 40 px de altura |
| Aviso | 12 px de espaço interno, texto de 14 px |
| Etiqueta de status | 3 px por 10 px de espaço interno, texto de 14 px com peso 600 |
| Tabela | cabeçalho de 44 px, linhas de 60 px, 16 px de margem lateral |

Todo campo tem `label` associado, e a mensagem de erro é ligada ao campo para leitores de tela. O foco do teclado fica visível.

**Database**, em `backend/src/main/resources/db/migration/`:

| Migration File | Tables Affected | Operation | Notes |
|---|---|---|---|
| `V202701010900__accounts.sql` | `accounts`, `partner_keys` | CREATE | versão no formato `VAAAAMMDDHHMM`, para evitar nomes repetidos na wave paralela |

**Comportamento dos scripts:**
- **Porta:** no clone principal, `up.sh` usa 4123. Em worktree, quando `git rev-parse --git-dir` difere de `--git-common-dir`, usa a porta guardada em `.web-port` ou pede uma livre ao sistema e a guarda. Se ela for ocupada antes da subida, escolhe outra. Uma variável `WEB_PORT` definida por quem chama vence.
- **Falha na subida:** porta ocupada no clone principal, erro de build ou serviço que não fica saudável terminam com código diferente de zero e a causa na tela.
- **Endereços:** `up.sh` imprime `Produto:` e `API de parceiros:`, ambos `http://localhost:<porta>`.
- **Gates:** rodam em um projeto Compose próprio, com o nome da pasta mais o sufixo `-gates`, e são removidos ao final, com sucesso ou falha. Não tocam no ambiente que está no ar.
- **Sem montagem de pastas do host** nos gates: o código entra na imagem, o que evita arquivos de outro dono no Linux.

## 5. API Contracts

Todas as rotas ficam sob `/api/internal`. Métodos que alteram estado exigem o cabeçalho `X-XSRF-TOKEN` com o valor do cookie `XSRF-TOKEN`, entregue em qualquer resposta. O cookie de sessão se chama `catraca_session` e é `HttpOnly` e `SameSite=Lax`.

**Formato único de erro:**

```json
{ "error": "invalid_request", "fields": [{ "field": "email", "code": "malformed" }] }
```

`fields` só aparece em `invalid_request`. Códigos de campo: `required`, `malformed`, `too_long`.

**Erros comuns:**

| Code | HTTP Status | Description |
|---|---|---|
| `unauthenticated` | 401 | rota restrita sem sessão |
| `forbidden` | 403 | papel sem permissão, ou token CSRF ausente ou inválido |
| `not_found` | 404 | rota `/api/**` inexistente; nunca devolve o `index.html` |

**Endpoint: Consultar a sessão**
- **Method:** GET
- **Path:** `/api/internal/session`
- **Authentication:** nenhuma

**Response (200):** `authenticated` (boolean) e `user` (objeto, ausente para visitante).

```json
{
  "authenticated": true,
  "user": {
    "id": "0f0c1a52-6a0e-4a53-9a65-0b6f3c1d2e10",
    "name": "organizador1",
    "email": "organizador1@example.com",
    "role": "ORGANIZER"
  }
}
```

**Endpoint: Cadastrar participante**
- **Method:** POST
- **Path:** `/api/internal/accounts`
- **Authentication:** nenhuma

| Field | Type | Required | Validation | Description |
|---|---|---|---|---|
| `name` | string | Yes | não vazio, até 200 caracteres | nome |
| `email` | string | Yes | um `@`, domínio com ponto, sem espaços, até 254 | e-mail de login |
| `password` | string | Yes | não vazia, até 72 bytes | senha |

**Request Example:** objeto JSON com os três campos acima.

**Response (201):** os campos `id`, `name`, `email` e `role` na raiz do JSON, sempre com `role` igual a `PARTICIPANT`. Não inicia sessão.

| Code | HTTP Status | Description |
|---|---|---|
| `invalid_request` | 422 | campo inválido, com a lista em `fields` |
| `email_already_registered` | 409 | já existe conta com o e-mail |

**Endpoint: Entrar**
- **Method:** POST
- **Path:** `/api/internal/session`
- **Authentication:** nenhuma
- **Corpo:** `application/x-www-form-urlencoded` com `email` e `password`, o formato do login do Spring Security

**Response (200):** `authenticated` e `user`, como na consulta. O identificador da sessão é trocado no login.

| Code | HTTP Status | Description |
|---|---|---|
| `invalid_credentials` | 401 | e-mail inexistente ou senha incorreta, sem distinção |

**Endpoint: Sair**
- **Method:** DELETE
- **Path:** `/api/internal/session`
- **Authentication:** nenhuma; sem sessão, responde igual

**Response (204):** sem corpo. A sessão é invalidada no servidor.

**Endpoint: Perfil do organizador**
- **Method:** GET
- **Path:** `/api/internal/organizer/profile`
- **Authentication:** papel `ORGANIZER`

**Response (200):**

```json
{ "id": "0f0c1a52-6a0e-4a53-9a65-0b6f3c1d2e10", "name": "organizador1", "email": "organizador1@example.com" }
```

Todo caminho `/api/internal/organizer/**` exige o papel `ORGANIZER`. As próximas features colocam suas rotas de organizador nesse prefixo e, além dele, conferem o dono do evento.

## 6. Data Model

**Table: `accounts`**

| Column | Type | Nullable | Default | Description |
|---|---|---|---|---|
| `id` | `uuid` | No | `gen_random_uuid()` | chave primária |
| `name` | `varchar(200)` | No | - | nome |
| `email` | `varchar(254)` | No | - | e-mail normalizado |
| `password_hash` | `varchar(100)` | No | - | hash bcrypt |
| `role` | `varchar(20)` | No | - | `ORGANIZER` ou `PARTICIPANT` |
| `created_at` | `timestamptz` | No | `now()` | criação |

**Table: `partner_keys`**

| Column | Type | Nullable | Default | Description |
|---|---|---|---|---|
| `id` | `uuid` | No | `gen_random_uuid()` | chave primária |
| `name` | `varchar(100)` | No | - | nome do parceiro |
| `key_hash` | `char(64)` | No | - | SHA-256 da chave, em hexadecimal |
| `created_at` | `timestamptz` | No | `now()` | criação |

**Constraints:**

| Constraint | Type | Definition | Purpose |
|---|---|---|---|
| `uq_accounts_email` | UNIQUE | `email` | um e-mail, uma conta, também em cadastros simultâneos |
| `ck_accounts_email_lower` | CHECK | `email = lower(email)` | impedir duplicata por maiúscula |
| `ck_accounts_role` | CHECK | `role IN ('ORGANIZER','PARTICIPANT')` | papéis válidos |
| `uq_partner_keys_hash` | UNIQUE | `key_hash` | chave única, com índice para a consulta |

As restrições `UNIQUE` já criam os índices necessários.

**Migration:**

```sql
CREATE TABLE accounts (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name          varchar(200) NOT NULL,
    email         varchar(254) NOT NULL,
    password_hash varchar(100) NOT NULL,
    role          varchar(20)  NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_accounts_email UNIQUE (email),
    CONSTRAINT ck_accounts_email_lower CHECK (email = lower(email)),
    CONSTRAINT ck_accounts_role CHECK (role IN ('ORGANIZER', 'PARTICIPANT'))
);

CREATE TABLE partner_keys (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name       varchar(100) NOT NULL,
    key_hash   char(64)     NOT NULL,
    created_at timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT uq_partner_keys_hash UNIQUE (key_hash)
);
```

**Seed:** roda na subida e por `scripts/seed.sh`. Conta ou chave que já existe é mantida como está. No log, nunca aparecem senha nem chave.

| Nome | E-mail | Senha | Papel | No enunciado |
|---|---|---|---|---|
| `organizador1` | `organizador1@example.com` | igual ao nome | `ORGANIZER` | organizador A |
| `organizador2` | `organizador2@example.com` | igual ao nome | `ORGANIZER` | organizador B |
| `participante1` | `participante1@example.com` | igual ao nome | `PARTICIPANT` | participante da seed |

A chave de parceiro é `parceiro1`, com o nome de parceiro `Parceiro de demonstração`. O nome fica em texto no banco, então nunca repete a chave.

O modo só seed não pode iniciar o servidor HTTP nem tarefas agendadas que outras features venham a criar.

## 7. Error Handling and Testing Strategy

**Error handling:**

| Situação | Backend | Tela |
|---|---|---|
| Campo inválido no cadastro | 422 com `fields` | mensagem junto de cada campo |
| E-mail já cadastrado, inclusive em cadastros simultâneos | 409 | "Este e-mail já tem uma conta." no campo de e-mail |
| E-mail ou senha incorretos | 401 | "E-mail ou senha incorretos." |
| Sessão encerrada ou ausente | 401 | ida para o login |
| Participante na área de organizador | 403 | "Acesso restrito a organizadores.", sem conteúdo da área |
| Falha inesperada | 500 com `internal_error`, causa só no log | "Algo deu errado. Tente de novo." |

O endereço de retorno após o login só é aceito se for um caminho interno, para não redirecionar a outro site.

**Test File Structure:**

| Test File | Test Type | Target |
|---|---|---|
| `backend/src/test/java/catraca/ArchitectureTest.java` | Arquitetura | regras de dependência da seção 2 |
| `backend/src/test/java/catraca/accounts/domain/EmailTest.java` | Unit | `Email` |
| `backend/src/test/java/catraca/accounts/domain/RawPasswordTest.java` | Unit | `RawPassword` |
| `backend/src/test/java/catraca/accounts/domain/AccountTest.java` | Unit | `Account` |
| `backend/src/test/java/catraca/accounts/api/RegisterApiTest.java` | Integration, Postgres real | cadastro |
| `backend/src/test/java/catraca/accounts/api/SessionApiTest.java` | Integration, Postgres real | login, consulta e logout |
| `backend/src/test/java/catraca/accounts/api/OrganizerAccessApiTest.java` | Integration, Postgres real | acesso por papel |
| `backend/src/test/java/catraca/accounts/SeedAccountsTest.java` | Integration, Postgres real | seed |
| `backend/src/test/java/catraca/platform/SpaConfigTest.java` | Integration | endereços do Angular e de `/api` |
| `frontend/src/app/core/organizer.guard.spec.ts` | Unit | guarda |
| `frontend/src/app/features/accounts/login.page.spec.ts` | Unit | login |
| `frontend/src/app/features/accounts/register.page.spec.ts` | Unit | cadastro |

**Test functions:**

| Test Function | Description | Assertions |
|---|---|---|
| `domainHasNoFrameworkDependency` | camada de domínio | nenhuma dependência de Spring, JDBC ou outra camada |
| `contextsDoNotShareInternals` | contextos | nenhum import de `domain` ou `infrastructure` alheio |
| `normalizesCaseAndSpaces` | e-mail | valor em minúsculas e sem espaços |
| `rejectsMalformed` | e-mail | sem `@`, sem domínio, com espaço |
| `rejectsEmptyAndOver72Bytes` | senha | limites em bytes, com caracteres acentuados |
| `registrationAlwaysCreatesParticipant` | conta | papel `PARTICIPANT` |
| `registersAndMatchesContract` | cadastro válido | 201 e resposta conforme `api/accounts.yaml` |
| `ignoresRequestedRole` | `role` no corpo | conta criada como `PARTICIPANT` |
| `rejectsInvalidFields` | cadastro inválido | 422, campos apontados, nenhuma linha criada |
| `concurrentDuplicatesCreateOneAccount` | 10 cadastros simultâneos do mesmo e-mail | um 201, nove 409, uma linha |
| `sameResponseForUnknownEmailAndWrongPassword` | login inválido | status e corpo idênticos |
| `rotatesSessionIdOnLogin` | login | identificador diferente do anterior |
| `logoutInvalidatesSession` | logout | cookie antigo recebe 401 |
| `rejectsMutationWithoutCsrfToken` | CSRF | 403 |
| `organizerAreaByRole` | acesso | 200, 403 e 401 por perfil |
| `seedIsIdempotent` | seed repetida | mesma contagem e mesmos hashes |
| `seedStoresOnlyHashes` | seed | nenhuma senha ou chave em texto |
| `deepLinkReturnsIndexAndApiReturnsNotFound` | endereços | HTML no primeiro, JSON 404 no segundo |

**Gates, todos em `./scripts/gates.sh`:** tipos gerados iguais aos versionados, ESLint, testes e compilação do Angular, e testes do backend, que incluem arquitetura e conferência das respostas contra o OpenAPI.

**Cenários de navegador a exercitar durante a implementação:** cadastro seguido de login, logout com volta ao endereço restrito, abertura direta e recarga de `/organizer` por cada perfil.

## PRD Traceability

| PRD block | Onde está nesta spec |
|---|---|
| Provides | seção 1, Output contracts |
| Capabilities | seções 3, 4 e 6 |
| Experience | seções 4 e 5 |
| Error Handling | seção 7 |
