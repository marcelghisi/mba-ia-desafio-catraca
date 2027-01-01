# Spec: Eventos e vitrine

## 1. Technical Overview

**O quê:** o contexto `ticketing`, com o evento e seu ciclo de rascunho a publicado, a área de organizador com lista, criação e página de gestão, e a vitrine pública na página inicial.

**Por quê:** compra, API de parceiros, check-in, cancelamento e painel operam sobre o evento. O bloqueio de linha, a conferência do dono e a conta de vagas definidos aqui são reutilizados por todas elas.

**Scope**

**Included:**
- Evento com dono, nome, data e hora de início, local, lotação, preço e situação.
- Criação, edição e publicação, só pelo dono.
- Lista dos eventos do organizador e página de gestão com endereço próprio.
- Vitrine pública com vagas disponíveis.
- Regra de lotação mínima (R03) no domínio, com a quantidade de vagas ocupadas vinda de uma interface.
- Situação `CANCELLED` no modelo, respeitada pela vitrine, pela edição e pela publicação.
- Contrato `api/events.yaml`, com tipos gerados para o Angular.

**Excluded:**
- Tabela de ingressos e contagem real das vagas ocupadas: até lá, são zero.
- Botão "Comprar", "Ingressos esgotados" e "Meus ingressos".
- Painel, check-in e cancelamento, que o desenho já mostra na página de gestão.
- Rotas `/api/partner/**`.
- Eventos na seed.

**Input contracts (Consumes):**

| Entrada | Forma |
|---|---|
| Sessão com identificador e papel | `AccountPrincipal`, de `catraca.platform`, recebido no controller |
| Contas da seed | `organizador1`, `organizador2` e `participante1` |

**Output contracts (Provides):**

| Saída | Forma |
|---|---|
| Evento | tabela `events` e agregado `Event`, com dono, lotação, preço vigente e situação |
| Carga com bloqueio | operação do repositório que bloqueia a linha do evento (TD-02); compra, edição e cancelamento começam por ela |
| Vagas ocupadas | interface `OccupiedSeats`, cuja implementação passa a contar ingressos quando eles existirem |
| Vitrine | página `/`, em tabela, com lugar para a ação de compra na última coluna |
| Página de gestão | `/organizer/events/:id`, com lugar para painel, check-in e cancelamento |

## 2. Architecture Impact

```mermaid
graph TD
    V["Vitrine: /"] --> PUB["GET /api/internal/events"]
    G["Área de organizador: /organizer/**"] --> SEC["SecurityConfig: papel ORGANIZER"]
    SEC --> ORG["/api/internal/organizer/events/**"]
    PUB --> APP["ticketing/application"]
    ORG --> APP
    APP --> DOM["ticketing/domain: Event, Events, OccupiedSeats"]
    INF["ticketing/infrastructure"] --> DOM
    INF --> DB["events (Postgres 18)"]
    OAS["api/events.yaml"] -.->|gera tipos| G
    OAS -.->|valida respostas nos testes| ORG
```

- `ticketing` segue as quatro camadas e as regras de dependência da F01, já conferidas pelo `ArchitectureTest`.
- `ticketing` não importa `accounts`. O dono do evento é só o `accountId` da sessão.
- O papel é exigido pelo prefixo `/api/internal/organizer/**`, que já existe. O dono é conferido no caso de uso, em toda operação sobre um evento.

## 3. Technical Decisions

Restrições de `docs/decisions/technical-decisions-fundacao.md`: TD-01 (stack), TD-02 (bloqueio da linha do evento), TD-06 (testes), TD-08 (`JdbcClient` e Flyway) e TD-09 (DDD).

| Decision | Chosen Approach | Alternative Considered | Trade-off |
|---|---|---|---|
| Vagas ocupadas antes de existirem ingressos | regra completa no domínio; `OccupiedSeats` devolve zero por enquanto | criar já a tabela de ingressos, vazia | a recusa por lotação baixa só é provada de ponta a ponta quando houver compra |
| Fuso horário | São Paulo (`America/Sao_Paulo`), fixo para todos | fuso do navegador de cada pessoa | quem está em outro fuso precisa pensar no horário de São Paulo |
| Publicar rascunho com data já passada | permitido, porque o brief só valida a data ao criar e ao editar | recusar e pedir correção | um rascunho esquecido pode ir à venda vencido |
| Evento alheio | 404 igual ao de evento inexistente | 403 | quem errou de conta não descobre o motivo |
| Edição | `PUT` com os cinco campos; vale a última gravação | versão do registro e recusa de edição simultânea | duas abas podem sobrescrever uma à outra |
| Preço | centavos, em inteiro | decimal em reais | a tela converte o texto digitado |

**Decisões menores, aceitas pelo usuário na entrevista:**
- Qualquer edição exige data futura, mesmo que o evento já tenha começado e só o preço mude.
- Nome e local têm até 200 caracteres; a lotação vai até 1.000.000, e o preço, até R$ 1.000.000,00, com no máximo duas casas decimais.
- Publicar de novo um evento publicado não muda nada e responde com sucesso. Evento cancelado não pode ser editado nem publicado.
- Vitrine e lista do organizador são ordenadas da data mais próxima para a mais distante. Empate é resolvido pelo identificador.
- Depois de criar, a pessoa vai para a página de gestão do evento.
- "Publicar" não salva o que estiver digitado no formulário de edição, e o que foi digitado continua na tela.

**Decisões do usuário em 2027-01-01, depois da primeira implementação:**
- Sem eventos, a tabela da vitrine e a da área de organizador mostram uma única linha, que ocupa todas as colunas, com o texto "Nenhum registro". A linha não aparece enquanto os dados carregam nem quando a consulta falha.
- Depois de "Salvar" com sucesso, a página de gestão mostra "Alterações salvas.", com `role="status"`. A mensagem não aparece ao abrir a página, some quando uma nova tentativa de salvar é enviada e nunca fica na tela junto de um erro. "Publicar" e "Criar evento" não ganham mensagem.

**Cuidados de implementação:**
- **Número fracionário:** a leitura padrão de JSON em Java pode truncar `2.5` para `2`. A lotação e o preço são lidos como valor bruto e conferidos, para que `2.5` e texto virem erro do campo.
- **Ordem do bloqueio (TD-02):** primeiro bloqueia a linha do evento; só em um comando seguinte consulta as vagas ocupadas. Um comando único leria uma contagem antiga.
- **Transação:** o caso de uso abre a transação e é chamado de outra classe, porque `@Transactional` não age em chamada interna.
- **Relógio:** os casos de uso recebem um `Clock` injetado, para os testes controlarem o "agora".

## 4. Component Overview

**Backend**, em `backend/src/main/java/catraca/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `ticketing/domain/Event.java` | New | agregado | criar como rascunho, editar, publicar, calcular vagas disponíveis, recusar mudança em cancelado |
| `ticketing/domain/EventDetails.java` | New | objeto de valor | nome, início, local, lotação e preço; formato e limites de cada campo |
| `ticketing/domain/EventStatus.java` | New | situação | `DRAFT`, `PUBLISHED` e `CANCELLED` |
| `ticketing/domain/Events.java` | New | repositório (interface) | incluir, buscar, buscar com bloqueio, gravar, listar por dono e listar publicados |
| `ticketing/domain/OccupiedSeats.java` | New | interface | vagas ocupadas de um evento e de vários eventos de uma vez |
| `ticketing/domain/EventNotFound.java`, `EventCancelled.java` | New | erros | evento inexistente ou alheio; evento cancelado |
| `ticketing/application/CreateEvent.java` | New | caso de uso | validar e gravar o rascunho |
| `ticketing/application/EditEvent.java` | New | caso de uso | bloquear, conferir dono, contar ocupadas, editar |
| `ticketing/application/PublishEvent.java` | New | caso de uso | bloquear, conferir dono, publicar |
| `ticketing/application/OrganizerEvents.java` | New | consulta | lista do dono e detalhe de um evento do dono |
| `ticketing/application/Showcase.java` | New | consulta | eventos à venda com vagas disponíveis |
| `ticketing/infrastructure/JdbcEvents.java` | New | repositório | SQL com `JdbcClient`, incluindo `FOR UPDATE` |
| `ticketing/infrastructure/NoOccupiedSeats.java` | New | vagas ocupadas | devolver zero; substituída quando houver ingressos |
| `ticketing/api/OrganizerEventController.java` | New | HTTP | rotas do organizador |
| `ticketing/api/ShowcaseController.java` | New | HTTP | rota pública da vitrine |
| `platform/TimeConfig.java` | New | relógio | `Clock` da aplicação |
| `shared/FieldError.java` | Modified | códigos de campo | `NOT_IN_FUTURE`, `TOO_SMALL`, `TOO_LARGE` e `BELOW_OCCUPIED` |

**Contrato e tipos:**

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `api/events.yaml` | New | contrato OpenAPI | rotas da seção 5; o gerador de tipos já lê todos os arquivos de `api/` |
| `frontend/src/app/api/events.api.ts` | New, gerado | tipos | saída do gerador |

**Frontend**, em `frontend/src/app/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `app.routes.ts` | Modified | rotas | `/`, `/organizer`, `/organizer/events/new` e `/organizer/events/:id`; a guarda e o aviso de acesso restrito valem para tudo sob `/organizer` |
| `core/shell.component.ts` | Modified | topo | organizador vê o link "Meus eventos", para `/organizer`, no lugar de "Área de organizador" |
| `core/event-format.ts` | New | formato | data, preço e situação em texto; texto digitado para centavos |
| `features/showcase/showcase.page.ts` | New | `/` | tabela da vitrine |
| `features/home/home.page.ts` | Removed | página provisória | substituída pela vitrine |
| `features/organizer/organizer.page.ts` | Modified | `/organizer` | lista de eventos e "Criar evento" |
| `features/organizer/event-form.component.ts` | New | formulário | cinco campos e erros, comum à criação e à edição |
| `features/organizer/create-event.page.ts` | New | `/organizer/events/new` | criar e ir para a gestão |
| `features/organizer/manage-event.page.ts` | New | `/organizer/events/:id` | situação, publicar e editar; dados só para leitura em evento cancelado |

A rota `/api/internal/organizer/profile` continua existindo, porque o contrato da F01 a exercita, mas a página deixa de usá-la.

**Documentação:** `README.md` e `AGENTS.md` passam a dizer que eventos e vitrine existem.

**Telas**, conforme `docs/design/catraca.pen`. O estilo é o "Estilo base" da spec da F01, sem cor nem componente novo.

| Tela | Conteúdo |
|---|---|
| Vitrine | título "Eventos"; tabela com Evento, Data e hora, Local, Preço e Vagas disponíveis. A coluna da compra, no desenho, ainda não existe |
| Área de organizador | título "Área de organizador"; botão "Criar evento"; tabela com Evento, Data e hora, Situação e o link "Gerenciar" |
| Criar evento | título "Criar evento"; campos Nome, Data e hora de início, Local, Lotação e Preço (R$); botão "Criar evento" |
| Gestão, rascunho | nome do evento como título, etiqueta "rascunho", botão "Publicar" e a seção "Editar evento" com os cinco campos e "Salvar" |
| Gestão, publicado | igual, com etiqueta "publicado" e sem "Publicar" |
| Gestão, cancelado | etiqueta "cancelado" e a seção "Dados do evento", com os cinco dados em texto, sem formulário nem botão |
| Evento inexistente ou alheio | "Evento não encontrado.", sem mais nada no conteúdo |

- **Tabela sem eventos:** uma linha só, com "Nenhum registro", na vitrine e na área de organizador.
- **Edição salva:** aviso de sucesso do estilo base, com "Alterações salvas.", na seção "Editar evento".
- **Formato:** data `06/02/2027, 14:00`; preço `R$ 80,00`; no campo de preço, `80,00`.
- **Etiquetas:** rascunho usa as cores de pendente; publicado, as de sucesso; cancelado, as neutras.
- **Sem conversão de fuso na tela:** a data exibida sai do texto devolvido pela API, cortado, nunca do relógio do navegador.
- **Campo de data:** `datetime-local`, que envia o horário digitado sem fuso.
- **Lotação e preço:** campos de texto, para que um valor inválido chegue ao servidor e receba o erro certo. O preço aceita vírgula ou ponto antes de uma ou duas casas decimais, e ponto como separador de milhar: `80`, `80,5`, `80.50` e `1.500,00`. Texto que não puder ser convertido é enviado como está, e o servidor aponta o campo.

**Database**, em `backend/src/main/resources/db/migration/`:

| Migration File | Tables Affected | Operation | Notes |
|---|---|---|---|
| `V202701011400__events.sql` | `events` | CREATE | tabela da seção 6 |

## 5. API Contracts

Valem as regras da F01: prefixo `/api/internal`, CSRF em métodos que alteram estado, formato único de erro e erros comuns `unauthenticated` (401) e `forbidden` (403).

**Novos códigos de campo:** `not_in_future`, `too_small`, `too_large` e `below_occupied`.

**Ordem das verificações:** sessão (401), papel (403), evento existente e do próprio organizador (404), evento não cancelado (409) e campos (422). Assim, um corpo inválido enviado a evento alheio recebe 404.

**Endpoint: Vitrine**
- **Method:** GET
- **Path:** `/api/internal/events`
- **Authentication:** nenhuma

**Response (200):** eventos publicados, da data mais próxima para a mais distante.

| Field | Type | Description |
|---|---|---|
| `id` | uuid | evento |
| `name` | string | nome |
| `startsAt` | string, data e hora com fuso | início, no horário de São Paulo |
| `venue` | string | local |
| `priceCents` | integer | preço vigente |
| `availableSeats` | integer | lotação menos vagas ocupadas |

```json
[
  {
    "id": "7b0f6c1e-4a57-4f0e-9a55-2f4f8d7a1c33",
    "name": "Workshop de cerâmica",
    "startsAt": "2027-02-06T14:00:00-03:00",
    "venue": "Ateliê Central",
    "priceCents": 8000,
    "availableSeats": 4
  }
]
```

**Endpoint: Listar os próprios eventos**
- **Method:** GET
- **Path:** `/api/internal/organizer/events`
- **Authentication:** papel `ORGANIZER`

**Response (200):** só eventos do organizador da sessão, em qualquer situação.

```json
[
  { "id": "7b0f6c1e-4a57-4f0e-9a55-2f4f8d7a1c33", "name": "Workshop de cerâmica", "startsAt": "2027-02-06T14:00:00-03:00", "status": "PUBLISHED" }
]
```

**Endpoint: Criar evento**
- **Method:** POST
- **Path:** `/api/internal/organizer/events`
- **Authentication:** papel `ORGANIZER`

| Field | Type | Required | Validation | Error codes |
|---|---|---|---|---|
| `name` | string | Yes | não vazio, até 200 caracteres | `required`, `malformed`, `too_long` |
| `startsAt` | string | Yes | `AAAA-MM-DDTHH:mm`, sem fuso, no horário de São Paulo; depois do momento atual | `required`, `malformed`, `not_in_future` |
| `venue` | string | Yes | não vazio, até 200 caracteres | `required`, `malformed`, `too_long` |
| `capacity` | integer | Yes | de 1 a 1.000.000; número fracionário ou texto é `malformed` | `required`, `malformed`, `too_small`, `too_large` |
| `priceCents` | integer | Yes | de 1 a 100.000.000; número fracionário ou texto é `malformed` | `required`, `malformed`, `too_small`, `too_large` |

Texto vazio conta como campo não informado. Todos os campos inválidos saem na mesma resposta.

**Request Example:**

```json
{ "name": "Workshop de cerâmica", "startsAt": "2027-02-06T14:00", "venue": "Ateliê Central", "capacity": 4, "priceCents": 8000 }
```

**Response (201):** o evento criado, sempre com `status` igual a `DRAFT`. Esse formato é o mesmo do detalhe, da edição e da publicação. Campo extra no corpo, como `status`, é ignorado.

```json
{
  "id": "7b0f6c1e-4a57-4f0e-9a55-2f4f8d7a1c33",
  "name": "Workshop de cerâmica",
  "startsAt": "2027-02-06T14:00:00-03:00",
  "venue": "Ateliê Central",
  "capacity": 4,
  "priceCents": 8000,
  "status": "DRAFT"
}
```

| Code | HTTP Status | Description |
|---|---|---|
| `invalid_request` | 422 | campos inválidos, com a lista em `fields` |

**Endpoint: Consultar um evento próprio**
- **Method:** GET
- **Path:** `/api/internal/organizer/events/{eventId}`
- **Authentication:** papel `ORGANIZER`, dono do evento

**Response (200):** o evento, no formato acima.

| Code | HTTP Status | Description |
|---|---|---|
| `event_not_found` | 404 | inexistente, de outro organizador ou com identificador mal formado, sem distinção |

**Endpoint: Editar evento**
- **Method:** PUT
- **Path:** `/api/internal/organizer/events/{eventId}`
- **Authentication:** papel `ORGANIZER`, dono do evento
- **Corpo:** o mesmo da criação, com os cinco campos

**Response (200):** o evento atualizado. A situação não muda.

| Code | HTTP Status | Description |
|---|---|---|
| `event_not_found` | 404 | como na consulta |
| `event_cancelled` | 409 | evento cancelado |
| `invalid_request` | 422 | campos inválidos; lotação menor que as vagas ocupadas aponta `capacity` com `below_occupied`. Nada é gravado |

**Endpoint: Publicar evento**
- **Method:** POST
- **Path:** `/api/internal/organizer/events/{eventId}/publication`
- **Authentication:** papel `ORGANIZER`, dono do evento
- **Corpo:** nenhum

**Response (200):** o evento com `status` igual a `PUBLISHED`, também se já estava publicado.

| Code | HTTP Status | Description |
|---|---|---|
| `event_not_found` | 404 | como na consulta |
| `event_cancelled` | 409 | evento cancelado |

## 6. Data Model

**Table: `events`**

| Column | Type | Nullable | Default | Description |
|---|---|---|---|---|
| `id` | `uuid` | No | `gen_random_uuid()` | chave primária |
| `organizer_id` | `uuid` | No | - | conta dona do evento |
| `name` | `varchar(200)` | No | - | nome |
| `starts_at` | `timestamptz` | No | - | início, como instante |
| `venue` | `varchar(200)` | No | - | local |
| `capacity` | `integer` | No | - | lotação |
| `price_cents` | `bigint` | No | - | preço vigente, em centavos |
| `status` | `varchar(20)` | No | `'DRAFT'` | `DRAFT`, `PUBLISHED` ou `CANCELLED` |
| `created_at` | `timestamptz` | No | `now()` | criação |

**Indexes:**

| Index Name | Columns | Type | Purpose |
|---|---|---|---|
| `ix_events_organizer` | `organizer_id`, `starts_at` | btree | lista do organizador, já na ordem |

**Constraints:**

| Constraint | Type | Definition | Purpose |
|---|---|---|---|
| `fk_events_organizer` | FOREIGN KEY | `organizer_id REFERENCES accounts(id)` | dono existente; é a única ligação entre os contextos |
| `ck_events_capacity` | CHECK | `capacity >= 1` | R01 |
| `ck_events_price` | CHECK | `price_cents > 0` | R01 |
| `ck_events_status` | CHECK | `status IN ('DRAFT','PUBLISHED','CANCELLED')` | situações válidas |

A data futura não é restrição do banco, porque um evento gravado passa a ter data no passado com o tempo.

**Migration:**

```sql
CREATE TABLE events (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organizer_id uuid         NOT NULL,
    name         varchar(200) NOT NULL,
    starts_at    timestamptz  NOT NULL,
    venue        varchar(200) NOT NULL,
    capacity     integer      NOT NULL,
    price_cents  bigint       NOT NULL,
    status       varchar(20)  NOT NULL DEFAULT 'DRAFT',
    created_at   timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT fk_events_organizer FOREIGN KEY (organizer_id) REFERENCES accounts (id),
    CONSTRAINT ck_events_capacity CHECK (capacity >= 1),
    CONSTRAINT ck_events_price CHECK (price_cents > 0),
    CONSTRAINT ck_events_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'CANCELLED'))
);

CREATE INDEX ix_events_organizer ON events (organizer_id, starts_at);
```

## 7. Error Handling and Testing Strategy

**Error handling:**

| Situação | Backend | Tela |
|---|---|---|
| Campo inválido ao criar ou editar | 422 com `fields`; nada é gravado | mensagem junto de cada campo; o que foi digitado permanece |
| Evento inexistente, alheio ou com identificador mal formado | 404 `event_not_found` | "Evento não encontrado." |
| Edição ou publicação de evento cancelado | 409 `event_cancelled` | a página recarrega o evento e mostra os dados só para leitura |
| Participante sob `/organizer` | 403 | "Acesso restrito a organizadores." |
| Visitante sob `/organizer`, ou sessão encerrada | 401 | ida para o login, com volta ao endereço pedido |
| Falha inesperada | 500 `internal_error` | "Algo deu errado. Tente de novo." |

**Mensagens por campo:**

| Campo | Código | Mensagem |
|---|---|---|
| Nome | `required` | "Informe o nome." |
| Nome e Local | `too_long` | "Use até 200 caracteres." |
| Nome e Local | `malformed` | "Este texto tem caracteres que não podem ser usados." |
| Data e hora de início | `required` | "Informe a data e a hora de início." |
| Data e hora de início | `malformed` | "Informe uma data e uma hora válidas." |
| Data e hora de início | `not_in_future` | "A data de início precisa estar no futuro." |
| Local | `required` | "Informe o local." |
| Lotação | `required`, `malformed`, `too_small` | "Informe um número inteiro a partir de 1." |
| Lotação | `too_large` | "Use uma lotação de até 1.000.000." |
| Lotação | `below_occupied` | "A lotação não pode ser menor que as vagas ocupadas." |
| Preço (R$) | `required`, `too_small` | "Informe um preço maior que zero." |
| Preço (R$) | `malformed` | "Informe o preço em reais, como 80,00." |
| Preço (R$) | `too_large` | "Use um preço de até R$ 1.000.000,00." |

**Test File Structure:**

| Test File | Test Type | Target |
|---|---|---|
| `backend/src/test/java/catraca/ticketing/domain/EventTest.java` | Unit | `Event` |
| `backend/src/test/java/catraca/ticketing/domain/EventDetailsTest.java` | Unit | `EventDetails` |
| `backend/src/test/java/catraca/ticketing/application/EditEventTest.java` | Integration, Postgres real | bloqueio e vagas ocupadas |
| `backend/src/test/java/catraca/ticketing/api/OrganizerEventApiTest.java` | Integration, Postgres real | criar, editar, publicar e listar |
| `backend/src/test/java/catraca/ticketing/api/EventAccessApiTest.java` | Integration, Postgres real | dono, outro organizador, participante e visitante |
| `backend/src/test/java/catraca/ticketing/api/ShowcaseApiTest.java` | Integration, Postgres real | vitrine |
| `backend/src/test/java/catraca/support/ApiClient.java` | Modified, apoio | `PUT` e conferência contra o arquivo OpenAPI de cada rota |
| `frontend/src/app/core/event-format.spec.ts` | Unit | datas e preços |
| `frontend/src/app/features/showcase/showcase.page.spec.ts` | Unit | vitrine |
| `frontend/src/app/features/organizer/organizer.page.spec.ts` | Unit | lista |
| `frontend/src/app/features/organizer/create-event.page.spec.ts` | Unit | criação e erros por campo |
| `frontend/src/app/features/organizer/manage-event.page.spec.ts` | Unit | gestão por situação |

Os testes da F01 que citam a página provisória, o texto do link no topo ou a consulta do perfil em `/organizer` são atualizados para o novo comportamento, não removidos.

**Test functions:**

| Test Function | Description | Assertions |
|---|---|---|
| `newEventIsDraft` | criação | situação `DRAFT` |
| `rejectsCapacityBelowOccupiedSeats` | 2 ocupadas, lotação para 1 | recusa com `below_occupied`; evento sem mudança |
| `acceptsCapacityEqualToOccupiedSeats` | 2 ocupadas, lotação para 2 | aceita |
| `availableSeatsSubtractOccupied` | lotação 5, 2 ocupadas | 3 |
| `cancelledEventHasNoAvailableSeats` | cancelado | zero |
| `cancelledEventRefusesEditAndPublish` | cancelado | erro nos dois |
| `publishingTwiceKeepsPublished` | publicação repetida | sem erro e sem mudança |
| `publishesDraftWhoseDateHasPassed` | rascunho vencido | publicado |
| `startMustBeAfterNow` | agora, um minuto antes e um minuto depois | só o último é aceito |
| `startIsReadInSaoPauloTime` | `14:00` digitado | instante 17:00 UTC |
| `rejectsInvalidFields` | vazios, zero, fracionário, texto e acima do limite | código de cada campo; todos na mesma resposta |
| `locksEventBeforeCountingSeats` | contagem observada durante a edição | a linha já está bloqueada para outra transação quando as vagas são contadas |
| `rejectedEditKeepsPreviousData` | edição inválida | linha idêntica à anterior |
| `listsOnlyOwnEvents` | dois organizadores | cada um vê os seus |
| `otherOrganizerGetsSameAnswerAsUnknownEvent` | alheio e inexistente | status e corpo idênticos, sem dado do evento |
| `mutationsByOthersAreRefused` | outro organizador, participante e visitante | 404, 403 e 401; evento sem mudança |
| `invalidBodyOnForeignEventStillAnswersNotFound` | corpo inválido em evento alheio | 404 |
| `showcaseListsOnlyPublished` | rascunho, publicado e cancelado | só o publicado |
| `showcaseKeepsPublishedEventAfterItsDate` | publicado com data passada | aparece |
| `showcaseDoesNotRevealOrganizer` | campos da vitrine | só os seis da seção 5 |
| `priceTextToCents` | `80`, `80,5`, `80.50`, `1.500,00` e `abc` | centavos certos; o último não é convertido |
| `dateTextIgnoresBrowserTimeZone` | navegador em outro fuso | mesma hora de São Paulo |

Os testes de integração gravam no banco a situação `CANCELLED` e datas passadas, porque nenhuma ação desta feature as produz.

**Gates:** os mesmos de `./scripts/gates.sh`, sem gate novo.

**Cenários de navegador a exercitar durante a implementação:** criar, publicar e ver na vitrine sem login; editar preço e lotação de evento publicado; abrir o endereço da gestão como outro organizador, participante e visitante.

## PRD Traceability

| PRD block | Onde está nesta spec |
|---|---|
| Consumes | seção 1, Input contracts |
| Provides | seção 1, Output contracts |
| Capabilities | seções 3, 5 e 6 |
| Experience | seção 4, Telas |
| Error Handling | seção 7 |
