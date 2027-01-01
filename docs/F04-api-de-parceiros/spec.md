# Spec: API de parceiros

## 1. Technical Overview

**O quê:** as três rotas de `/api/partner`, com o contrato fixo do brief: listar eventos à venda, comprar um ingresso e consultar um ingresso, todas protegidas pela chave de parceiro.

**Por quê:** é o segundo canal de venda sobre as mesmas vagas. A reserva, a contagem e a resposta do gateway já existem e não têm versão própria aqui: esta feature só acrescenta a autenticação por chave, o comprador sem conta e a tradução para os campos e erros do brief.

**Scope**

**Included:**
- Verificação do cabeçalho `X-Api-Key` em tudo sob `/api/partner`, separada da sessão e do CSRF da interface.
- Listagem, compra e consulta, com campos, status HTTP e códigos de erro do brief, letra por letra.
- Comprador identificado só por e-mail, gravado no ingresso, sem vínculo com conta.
- Consulta de ingresso de qualquer canal.
- Contrato `api/partner.yaml`.
- Atualização do README e do guia dos agentes.

**Excluded:**
- Telas novas ou alteradas.
- Ações de check-in e de cancelamento. A API lê `checked_in` e os cinco status como estão no banco.
- Painel.
- Cadastro, troca ou revogação de chave, limite de requisições e registro de qual parceiro vendeu: nada disso está no brief.

**Input contracts (Consumes):**

| Entrada | Forma |
|---|---|
| Chave de parceiro | tabela `partner_keys`, que guarda só o SHA-256; valor em texto no README |
| Eventos à venda, com vagas | caso de uso `Showcase`, que lê eventos e vagas no mesmo instante |
| Operação de compra | caso de uso `PurchaseTicket`, sem mudança na reserva da vaga |
| Ingresso | agregado `Ticket` e repositório `Tickets` |

**Output contracts (Provides):**

| Saída | Forma |
|---|---|
| Ingresso vendido por parceiro | linha de `tickets` com `buyer_email` preenchido e `buyer_account_id` vazio |
| Estado de eventos e ingressos | as três rotas da seção 5 |

## 2. Architecture Impact

```mermaid
graph TD
    P["Parceiro: X-Api-Key"] --> SEC["accounts/infrastructure: cadeia de segurança de /api/partner/**"]
    SEC --> AUTH["accounts/application: AuthenticatePartner"]
    AUTH --> K["partner_keys"]
    SEC --> C["ticketing/api: PartnerController"]
    C --> L["application: Showcase"]
    C --> B["application: PurchaseTicket"]
    C --> T["application: FindTicket"]
    L --> D["domain: Event, Ticket, Buyer, Tickets, OccupiedSeats"]
    B --> D
    T --> D
    J["infrastructure: JdbcTickets"] --> D
    J --> DB["events e tickets (Postgres 18)"]
    V["Vitrine: TicketController"] --> B
```

**Ordem das verificações na compra:**
1. Chave, na cadeia de segurança, antes de a requisição chegar ao controller.
2. Corpo: e-mail e cartão.
3. Evento, já com a linha bloqueada.
4. Vaga, contada depois do bloqueio.

Os passos 3 e 4 são os de `PurchaseTicket`. A vitrine e a API entram na mesma fila do mesmo evento, e por isso a garantia de R07 vale para os dois canais juntos.

## 3. Technical Decisions

Restrições de `docs/decisions/technical-decisions-fundacao.md`, que não são reabertas aqui: TD-01 (API de parceiros fora do CSRF), TD-02 (bloqueio e contagem), TD-03 (laço no Postgres), TD-05 (prazos do gateway), TD-06 (rajada nos gates), TD-08 (`JdbcClient` e Flyway) e TD-09 (DDD).

| Decision | Chosen Approach | Alternative Considered | Trade-off |
|---|---|---|---|
| Onde conferir a chave | cadeia de segurança própria para `/api/partner/**`, com prioridade sobre a atual, no contexto `accounts`, dono da chave | regra a mais em `SecurityConfig` | há duas cadeias no projeto; em troca, sessão e CSRF não se misturam com a chave, e `SecurityConfig` não muda |
| Comprador sem conta | `Buyer` passa a ter a conta ou o e-mail, nunca os dois | tipo próprio de comprador por canal | um objeto com campo opcional; em troca, `new Buyer(conta)` continua valendo em todo o código existente |
| Garantia do comprador | restrição no banco: exatamente um entre conta e e-mail | só conferir no código | preparar um ingresso direto no banco exige informar um dos dois |
| Formato do e-mail | uma só regra, movida para `catraca.shared` e usada pela conta e pelo comprador | repetir a expressão em `ticketing` | mexe em `accounts/domain/Email.java`, sem mudar o comportamento dele |
| Contrato OpenAPI | `api/partner.yaml`, ao lado dos demais | pasta separada, fora do gerador | o gerador cria `partner.api.ts`, que o Angular não usa; em troca, gerador e conferência das respostas não mudam |

**Assumptions.** Não houve entrevista: cada linha abaixo é um padrão aplicado pela Auto-Accept Policy da skill, para revisão do usuário.

| # | Suposição | Regra da política |
|---|---|---|
| 1 | Erro 422 da API de parceiros traz só `{"error":"invalid_request"}`, sem a lista `fields` da API interna. O brief fixa o corpo | recomendação clara |
| 2 | Corpo ausente, JSON quebrado, corpo que não é objeto e `Content-Type` ausente ou diferente de JSON também respondem 422 `invalid_request`. O brief não cita esses casos, e 415 seria um código fora do contrato dele | detalhe omitido |
| 3 | E-mail segue a regra do cadastro: sem espaços nas pontas, em minúsculas, até 254 caracteres e com ponto no domínio. `ana@exemplo` é recusado | padrão do código |
| 4 | `cardNumber` só é aceito como texto com 16 dígitos; número em JSON é recusado, como na vitrine | padrão do código |
| 5 | E-mail igual ao de uma conta existente não vincula o ingresso: ele não aparece em "Meus ingressos" | recomendação clara |
| 6 | Qualquer chave válida lista tudo e consulta qualquer ingresso, com o código, inclusive os da vitrine. O brief pede a consulta "de qualquer canal de venda" e há uma só chave. O ingresso não registra o parceiro que vendeu | recomendação clara |
| 7 | IDs são os UUID já existentes, em texto. Identificador mal formado responde como inexistente: `event_not_available` ou `ticket_not_found` | padrão do código |
| 8 | Evento publicado que já começou continua na listagem e à venda, como na vitrine | padrão do código |
| 9 | A listagem vai da data mais próxima para a mais distante, e `startsAt` sai no horário de São Paulo, com `-03:00` | padrão do código |
| 10 | A chave é exigida também em endereço inexistente sob `/api/partner`: sem ela, 401; com ela, 404 `not_found`. A sessão da interface não substitui a chave | recomendação clara |
| 11 | Falha inesperada responde 500 `{"error":"internal_error"}`, como no restante do produto; método não previsto responde 405 `method_not_allowed` | padrão do código |
| 12 | Superfícies do contrato: HTTP API, Worker e E2E. Não há UI, porque nenhuma tela muda; o encontro com a vitrine está em E2E | superfícies com sinal no PRD |
| 13 | Gate do contrato: `./scripts/gates.sh`, que reúne todos os demais | gates detectados |

**Cuidados de implementação:**
- **Filtro fora do alcance global:** o filtro da chave é criado dentro da cadeia, e não como componente do Spring. Como componente, ele seria registrado para todas as rotas e bloquearia a interface.
- **Só no servidor web:** a configuração usa `@ConditionalOnWebApplication`, como `SecurityConfig`, para não quebrar o `seed.sh`.
- **Sem estado:** a cadeia de parceiros não cria nem lê sessão e não exige nem entrega token CSRF.
- **Falha não vira recusa:** se a consulta da chave falhar, a resposta é 500 `internal_error`, nunca 401. Essa falha ocorre antes do controller, fora do alcance de `ApiErrorHandler`.
- **Nada sensível no log:** nem a chave recebida, nem o e-mail do comprador, nem o cartão. A recusa de chave é registrada sem o valor.
- **Erros locais:** `PartnerController` traduz `InvalidFields` e `Content-Type` recusado por conta própria. O tratador global incluiria `fields` ou responderia 415.
- **Status em minúsculas:** os valores do brief são uma tradução de saída. O enum do domínio e a coluna `status` continuam em maiúsculas.
- **Um só mapeamento de ingresso:** `JdbcTickets` passa a ler `buyer_email` em um único mapeador, usado por toda consulta que devolve `Ticket`. Um mapeador que leia só `buyer_account_id` falha com ingresso de parceiro.
- **Conexões:** a consulta da chave termina antes de a transação da compra começar, para que a rajada não segure duas conexões por requisição.

## 4. Component Overview

**Backend**, em `backend/src/main/java/catraca/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `accounts/domain/PartnerKey.java` | Modified | chave | expor o cálculo do hash para uma chave recebida |
| `accounts/domain/PartnerKeys.java` | Modified | repositório (interface) | dizer se um hash é de uma chave cadastrada |
| `accounts/application/AuthenticatePartner.java` | New | caso de uso | aceitar ou recusar a chave recebida, inclusive ausente ou vazia |
| `accounts/infrastructure/JdbcPartnerKeys.java` | Modified | repositório | busca por `key_hash` |
| `accounts/infrastructure/PartnerSecurityConfig.java` | New | acesso | cadeia de `/api/partner/**`, filtro da chave, 401 `unauthorized` |
| `accounts/domain/Email.java` | Modified | objeto de valor | usar a regra compartilhada, com o mesmo comportamento |
| `shared/EmailFormat.java` | New | validação | normalizar e conferir um e-mail, apontando o campo recebido |
| `ticketing/domain/BuyerEmail.java` | New | objeto de valor | e-mail do comprador, recebido sem tipo definido, para recusar o que não é texto |
| `ticketing/domain/Buyer.java` | Modified | objeto de valor | conta ou e-mail, exatamente um |
| `ticketing/domain/Tickets.java` | Modified | repositório (interface) | buscar um ingresso pelo identificador |
| `ticketing/domain/TicketNotFound.java` | New | erro | ingresso inexistente |
| `ticketing/application/FindTicket.java` | New | consulta | um ingresso, de qualquer canal |
| `ticketing/infrastructure/JdbcTickets.java` | Modified | repositório | gravar e ler o e-mail; busca pelo identificador |
| `ticketing/api/PartnerController.java` | New | HTTP | as três rotas da seção 5 e seus erros |

`PurchaseTicket`, `Showcase`, `Event`, `OccupiedSeats`, `SecurityConfig` e `ApiErrorHandler` não mudam.

**Contrato e tipos:**

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `api/partner.yaml` | New | contrato OpenAPI | rotas da seção 5 |
| `frontend/src/app/api/partner.api.ts` | New, gerado | tipos | saída do gerador, exigida pelo gate; nenhuma tela usa |

**Frontend:** nenhuma outra mudança.

**Database**, em `backend/src/main/resources/db/migration/`:

| Migration File | Tables Affected | Operation | Notes |
|---|---|---|---|
| `V202701011847__partner_purchases.sql` | `tickets` | ALTER | coluna e restrição da seção 6 |

Depois do merge de outra feature da wave, o banco é recriado com `down.sh` e `up.sh` (TD-08).

**Documentação:**
- `README.md`: o aviso de rotas pendentes sai da tabela de endereços, e "O que já funciona" ganha a API, com um exemplo de cada chamada.
- `AGENTS.md`: a situação cita a F04; a regra de rotas restritas cita a cadeia de `/api/partner/**`; a frase sobre `Buyer` exigir conta é corrigida; o mapa diz que `api/` tem também o contrato de parceiros.

## 5. API Contracts

O contrato é o do brief. Não há versão no endereço, sessão nem CSRF.

**Comum às três rotas:**
- **Authentication:** cabeçalho `X-Api-Key` com a chave de parceiro. Ausente ou inválida: 401 com `{"error":"unauthorized"}`, antes de qualquer outra verificação.
- **Erros:** corpo com o único campo `error`.

**Endpoint: Eventos à venda**
- **Method:** GET
- **Path:** `/api/partner/events`

**Response (200):** lista com os eventos publicados e não cancelados. Sem nenhum, `[]`.

| Field | Type | Description |
|---|---|---|
| `id` | string | evento |
| `name` | string | nome |
| `startsAt` | string | início, em ISO 8601 com deslocamento |
| `priceCents` | integer | preço vigente, em centavos |
| `availableSeats` | integer | lotação menos pendentes e confirmados |

```json
[
  {
    "id": "d091c6cf-3a5a-4164-9dfe-6be7565a5fc8",
    "name": "Jazz no Porão",
    "startsAt": "2027-02-05T21:00:00-03:00",
    "priceCents": 10000,
    "availableSeats": 2
  }
]
```

**Endpoint: Comprar um ingresso**
- **Method:** POST
- **Path:** `/api/partner/events/{eventId}/purchases`

| Field | Type | Required | Validation |
|---|---|---|---|
| `buyerEmail` | string | Yes | e-mail bem formado, conforme a suposição 3 |
| `cardNumber` | string | Yes | exatamente 16 dígitos de `0` a `9` |

Campos a mais são ignorados.

```json
{ "buyerEmail": "ana@example.com", "cardNumber": "4000000000000001" }
```

**Response (202):** o ingresso criado, sempre pendente. A resposta não espera o gateway.

| Field | Type | Description |
|---|---|---|
| `ticketId` | string | ingresso |
| `code` | string | código de 8 caracteres |
| `status` | string | sempre `pending` |

```json
{ "ticketId": "1c9d3a52-6f0e-4b8e-8f43-0b6a5f1f7e21", "code": "K7Q2M9XA", "status": "pending" }
```

Os erros, na ordem em que são verificados:

| Code | HTTP Status | Description |
|---|---|---|
| `unauthorized` | 401 | chave ausente ou inválida |
| `invalid_request` | 422 | campo faltando, e-mail mal formado, cartão sem 16 dígitos ou corpo que não é um objeto JSON |
| `event_not_available` | 404 | evento inexistente, em rascunho ou cancelado, sem distinção |
| `sold_out` | 409 | sem vaga disponível |

**Endpoint: Consultar um ingresso**
- **Method:** GET
- **Path:** `/api/partner/tickets/{ticketId}`

**Response (200):** ingresso de qualquer canal de venda.

| Field | Type | Description |
|---|---|---|
| `ticketId` | string | ingresso |
| `code` | string | código do check-in |
| `eventId` | string | evento |
| `status` | string | `pending`, `confirmed`, `declined`, `cancelled` ou `refunded` |
| `checkedIn` | boolean | passou pelo check-in |

```json
{
  "ticketId": "1c9d3a52-6f0e-4b8e-8f43-0b6a5f1f7e21",
  "code": "K7Q2M9XA",
  "eventId": "d091c6cf-3a5a-4164-9dfe-6be7565a5fc8",
  "status": "confirmed",
  "checkedIn": false
}
```

| Code | HTTP Status | Description |
|---|---|---|
| `unauthorized` | 401 | chave ausente ou inválida |
| `ticket_not_found` | 404 | ingresso inexistente ou identificador mal formado |

## 6. Data Model

**Table: `tickets`**, colunas e restrições novas:

| Column | Type | Nullable | Default | Description |
|---|---|---|---|---|
| `buyer_email` | `varchar(254)` | Yes | - | e-mail do comprador em venda por parceiro; vazio em venda da vitrine |

| Constraint | Type | Definition | Purpose |
|---|---|---|---|
| `ck_tickets_buyer` | CHECK | exatamente um entre `buyer_account_id` e `buyer_email` | todo ingresso tem um comprador, e venda de parceiro não se vincula a conta |

**Migration:**

```sql
ALTER TABLE tickets
    ADD COLUMN buyer_email varchar(254),
    ADD CONSTRAINT ck_tickets_buyer CHECK (num_nonnulls(buyer_account_id, buyer_email) = 1);
```

Nenhum índice novo: a consulta usa a chave primária, e a busca da chave de parceiro usa `uq_partner_keys_hash`. Ninguém procura ingresso por e-mail.

## 7. Error Handling and Testing Strategy

**Error handling:**

| Situação | Resposta | Efeito |
|---|---|---|
| Sem chave, chave vazia ou errada | 401 `unauthorized` | nada é lido nem gravado além da própria chave |
| Corpo inválido, inclusive em evento inexistente ou esgotado | 422 `invalid_request` | nenhum ingresso |
| Evento inexistente, rascunho ou cancelado | 404 `event_not_available` | nenhum ingresso |
| Sem vaga, inclusive por compra pendente de outro canal | 409 `sold_out` | nenhum ingresso |
| Pagamento recusado | consulta mostra `declined` | a vaga volta à listagem |
| Ingresso inexistente | 404 `ticket_not_found` | - |
| Banco fora do ar | 500 `internal_error` | nada é gravado; a causa vai só para o log |

**Test File Structure:**

| Test File | Test Type | Target |
|---|---|---|
| `backend/src/test/java/catraca/accounts/AuthenticatePartnerTest.java` | Integration, Postgres real | chave da seed, errada, vazia e ausente |
| `backend/src/test/java/catraca/platform/UnexpectedFailureTest.java` | Modified, Integration | falha ao consultar a chave |
| `backend/src/test/java/catraca/ticketing/domain/BuyerTest.java` | Unit | `Buyer` e `BuyerEmail` |
| `backend/src/test/java/catraca/ticketing/api/PartnerApiTest.java` | Integration, Postgres real | as três rotas, erros e ordem |
| `backend/src/test/java/catraca/ticketing/api/PartnerBurstTest.java` | Integration, Postgres real | rajadas pela API e divididas entre canais |
| `backend/src/test/java/catraca/support/ApiClient.java` | Modified, apoio | cliente que envia `X-Api-Key`, sem cookies, com a resposta conferida contra `api/partner.yaml` |
| `backend/src/test/java/catraca/ticketing/application/ApplyGatewayAnswersTest.java` | Modified, Integration | o auxiliar que grava ingresso direto no banco passa a informar `buyer_account_id`, porque hoje grava sem comprador e `ck_tickets_buyer` o recusaria |
| `backend/src/test/java/catraca/support/Burst.java` | New, apoio | disparo simultâneo, hoje privado em `PurchaseBurstTest`, que passa a usá-lo |

Os testes existentes de `Email`, da compra e do acesso continuam iguais: são eles que mostram que a interface não mudou.

**Test functions:**

| Test Function | Description | Assertions |
|---|---|---|
| `onlyTheSeededKeyIsAccepted` | chave da seed, outra caixa, vazia e ausente | só a primeira é aceita |
| `keyThatCannotBeCheckedIsNotAWrongKey` | repositório de chaves falhando | 500 `internal_error` |
| `buyerIsEitherAnAccountOrAnEmail` | as quatro combinações | só as duas com um único dado são aceitas |
| `buyerEmailFollowsTheAccountRule` | sem arroba, sem domínio, sem ponto, longo, número, vazio e ausente | recusados; válido sai sem espaços e em minúsculas |
| `everyRouteRequiresTheKey` | três rotas e um endereço inexistente, sem chave, com chave errada e com sessão | 401 com o corpo exato |
| `keyIsCheckedBeforeEverythingElse` | sem chave, com corpo inválido e evento inexistente | 401 |
| `interfaceStillNeedsSessionAndCsrf` | chave de parceiro enviada a rotas internas | 401 e 403, como antes |
| `listsOnlyEventsOnSale` | rascunho, publicado e cancelado | só o publicado, com exatamente cinco campos |
| `listingFollowsPriceCapacityAndSeats` | edição e compras | valores novos na listagem seguinte |
| `purchaseAnswersPendingWithoutCsrfOrCookies` | compra com final 0003 | 202 com exatamente três campos, sem cookie na resposta |
| `partnerTicketHasEmailAndNoAccount` | e-mail igual ao de uma conta | `buyer_email` gravado; "Meus ingressos" da conta não muda |
| `invalidBodiesAnswerWithTheBriefErrorOnly` | cada campo inválido, JSON quebrado, vazio, `null`, lista e sem `Content-Type` | 422 com o corpo exato, sem `fields`; nenhum ingresso |
| `checksBodyThenEventThenSeat` | combinações de erros | a ordem do brief |
| `refusesEventsNotOnSale` | rascunho, cancelado, inexistente e mal formado | 404 `event_not_available`; nenhum ingresso |
| `showsEveryStatusWithTheBriefValue` | um ingresso em cada status e um com check-in | valores em minúsculas e `checkedIn` correto |
| `findsTicketsOfAnyChannel` | compra pela vitrine | mesmo código e `eventId` |
| `unknownTicketIsNotFound` | inexistente e mal formado | 404 `ticket_not_found` |
| `bothChannelsShareTheLastSeat` | final 0004 pela API na última vaga | 409 nos dois canais; depois da recusa, a vaga volta |
| `partnerDataStaysOutOfTheLog` | compra e recusa de chave | sem chave, e-mail nem cartão no log |
| `thirtySimultaneousPartnerPurchasesSellExactlyFive` | 10 eventos novos, lotação 5 | 5 respostas 202 e 25 respostas 409 em cada um |
| `bothChannelsTogetherSellExactlyFive` | 10 eventos novos, 15 compras por canal, embaralhadas | 5 ingressos em cada um; 25 recusas |

**Gates:** os mesmos de `./scripts/gates.sh`, sem gate novo. As rajadas rodam dentro dos testes do backend.

**Cenários a exercitar com o produto no ar, durante a implementação:** os comandos `curl` dos passos 2, 6, 7, 8, 15 e 16 do Fluxo do avaliador, copiados do enunciado.

## PRD Traceability

| PRD block | Onde está nesta spec |
|---|---|
| Consumes | seção 1, Input contracts |
| Provides | seção 1, Output contracts |
| Capabilities | seções 2, 3, 5 e 6 |
| Experience | seção 5 |
| Error Handling | seções 5 e 7 |
