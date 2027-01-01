# Spec: Compra e gateway

## 1. Technical Overview

**O quê:** o ingresso, a compra pela vitrine, o gateway simulado que responde depois e a página "Meus ingressos".

**Por quê:** é aqui que a lotação é disputada. A operação de compra e a contagem de vagas nascem independentes do canal, porque a API de parceiros vai usá-las sem mudança, e a resposta do gateway só altera ingresso pendente, porque o cancelamento depende disso.

**Scope**

**Included:**
- Ingresso com código único, evento, comprador, status, valor pago e indicador de check-in.
- Compra de um ingresso por participante logado, com bloqueio da linha do evento (TD-02).
- Contagem real das vagas ocupadas, que passa a valer também na edição de lotação e na vitrine.
- Gateway simulado e laço que aplica as respostas no prazo (TD-03 e TD-05).
- Ação de compra na vitrine, página de compra e "Meus ingressos".
- Contrato `api/tickets.yaml`, com tipos gerados para o Angular.
- As seções do README sobre a garantia de R07 e a resposta assíncrona do gateway.

**Excluded:**
- Rotas `/api/partner/**` e o e-mail do comprador que vem por elas.
- Marcar check-in e cancelar evento. A coluna do check-in e os status `CANCELLED` e `REFUNDED` já existem, mas nenhuma ação desta feature os grava.
- Painel.

**Input contracts (Consumes):**

| Entrada | Forma |
|---|---|
| Sessão com identificador e papel | `AccountPrincipal`, recebido no controller |
| Conta da seed | `participante1` |
| Evento | agregado `Event`, carregado por `Events.findForUpdate` |
| Vagas ocupadas | interface `OccupiedSeats`, cuja implementação provisória é substituída |
| Vitrine | página `/`, com lugar para a ação de compra na última coluna |

**Output contracts (Provides):**

| Saída | Forma |
|---|---|
| Ingresso | tabela `tickets` e agregado `Ticket` |
| Operação de compra | caso de uso `PurchaseTicket`, que recebe comprador, evento e cartão, sem conhecer HTTP nem sessão |
| Vagas ocupadas e disponíveis | `OccupiedSeats` contando ingressos pendentes e confirmados |
| Resposta do gateway | caso de uso `ApplyGatewayAnswers`, que só altera ingresso `PENDING` |

## 2. Architecture Impact

```mermaid
graph TD
    V["Vitrine: /"] --> C["Compra: /events/:id/purchase"]
    C --> POST["POST /api/internal/events/{id}/purchases"]
    M["Meus ingressos: /tickets"] --> GET["GET /api/internal/tickets"]
    POST --> SEC["SecurityConfig: papel PARTICIPANT"]
    GET --> SEC
    SEC --> P["application: PurchaseTicket, MyTickets"]
    P --> D["domain: Event, Ticket, Tickets, OccupiedSeats, PaymentGateway"]
    G["infrastructure: SimulatedGateway"] --> D
    L["Laço a cada 250 ms"] --> A["application: ApplyGatewayAnswers"]
    A --> D
    J["infrastructure: JdbcTickets"] --> D
    J --> DB["events e tickets (Postgres 18)"]
```

**Compra, em uma transação:**
1. Bloquear a linha do evento e confirmar que está publicado.
2. Em outro comando, contar as vagas ocupadas. Sem vaga, recusar.
3. Pedir a cobrança ao gateway, que devolve a resposta futura e o momento dela.
4. Gravar o ingresso pendente com o preço vigente, o código e a resposta agendada.

**Resposta do gateway:** o laço busca ingressos pendentes com prazo vencido e aplica a resposta. Ingresso e resposta foram gravados juntos, então uma queda do processo não perde nenhum: o laço continua de onde parou.

## 3. Technical Decisions

Restrições de `docs/decisions/technical-decisions-fundacao.md`, que não são reabertas aqui: TD-02 (bloqueio e contagem), TD-03 (laço no Postgres), TD-04 (cancelamento em uma transação), TD-05 (sorteio dos atrasos), TD-06 (rajada nos gates), TD-08 (`JdbcClient` e Flyway) e TD-09 (DDD).

| Decision | Chosen Approach | Alternative Considered | Trade-off |
|---|---|---|---|
| Organizador na vitrine | não vê "Comprar"; vê "Ingressos esgotados" nos eventos lotados | botão igual para todos, com aviso ao clicar | a vitrine passa a olhar o papel de quem está logado |
| Depois da compra aceita | ir para "Meus ingressos" | ficar na página, com aviso e código | comprar outro ingresso exige voltar à vitrine |
| Dados da página de compra | buscar o evento na lista da vitrine, pelo identificador | rota pública de detalhe do evento | carrega a lista inteira para mostrar um evento; em troca, não há rota nova nem regra de visibilidade repetida |
| Comprador do ingresso | conta opcional na tabela | conta obrigatória | o banco aceita ingresso sem conta; o canal de parceiros precisa disso e acrescenta o e-mail |
| Código do ingresso | 8 caracteres sorteados, com restrição `UNIQUE` e novo sorteio se repetir | sequência numérica | um código adivinhável permitiria entrar com o ingresso de outra pessoa |
| Gateway acelerado | variável `GATEWAY_SPEEDUP`, definida só em `compose.gates.yaml` | atrasos configuráveis um a um | um fator só não permite testar cada prazo isolado; isso fica para o teste unitário dos sorteios |

As duas primeiras foram escolhidas pelo usuário na entrevista.

**Decisões menores, tomadas sem entrevista, para revisão:**
- **Evento que já começou continua à venda.** A R02 diz que evento publicado e não cancelado aceita compras, e nada no brief limita pela data.
- **Textos que o brief e o desenho não definem:** "Evento não disponível para compra." e "Acesso restrito a participantes.", no mesmo formato do aviso de organizador que já existe.
- **Alfabeto do código:** `23456789ABCDEFGHJKLMNPQRSTUVWXY`. Ficam de fora `0`, `1`, `I` e `O`, que se confundem, e `Z`, para que `ZZZZZZZZ`, usado pelo avaliador como código inexistente, nunca seja sorteado.
- **"Meus ingressos"** vai da compra mais recente para a mais antiga. Sem ingressos, a tabela mostra "Nenhum registro", como as demais.
- **Cartão** é aceito só como texto com 16 dígitos de `0` a `9`. Espaço, hífen ou número em JSON são recusados, e a tela envia o texto como foi digitado.
- **Ordem das verificações** igual à do brief para a API de parceiros: corpo, evento e, por fim, vaga.

**Cuidados de implementação:**
- **Ordem do bloqueio (TD-02):** contar as vagas em comando posterior ao bloqueio. Um comando único leria uma contagem antiga.
- **Prazo do gateway:** calculado depois de obter o bloqueio, para que a espera na fila nunca encurte o mínimo de 2 segundos.
- **Código repetido:** a inclusão ignora o conflito de código e informa que nada foi gravado, e o caso de uso sorteia outro. Deixar a restrição estourar abortaria a transação inteira.
- **Laço:** lotes de 100, cada um em sua transação, repetidos até vir um lote incompleto. A consulta usa `FOR UPDATE SKIP LOCKED`, e a atualização repete a condição `status = 'PENDING'`, que é o que protege um evento cancelado no mesmo instante.
- **Falha no laço:** é registrada no log, e a próxima volta tenta de novo.
- **Laço e seed:** a configuração do agendamento usa `@ConditionalOnWebApplication`, para não rodar no `seed.sh`.
- **Cartão nunca é gravado nem registrado em log.** O objeto que o representa não o mostra ao virar texto.
- **Modo padrão protegido:** `compose.yaml` não repassa `GATEWAY_SPEEDUP`, então exportá-la no host não muda o produto. Com a variável ausente, o fator é 1.

## 4. Component Overview

**Backend**, em `backend/src/main/java/catraca/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `ticketing/domain/Ticket.java` | New | agregado | nascer pendente, com preço vigente, sem check-in e com a resposta agendada |
| `ticketing/domain/TicketStatus.java` | New | status | `PENDING`, `CONFIRMED`, `DECLINED`, `CANCELLED` e `REFUNDED`; quais ocupam vaga |
| `ticketing/domain/TicketCode.java` | New | objeto de valor | sorteio seguro no alfabeto da seção 3 |
| `ticketing/domain/CardNumber.java` | New | objeto de valor | exatamente 16 dígitos; final do cartão; não se revela em texto |
| `ticketing/domain/Buyer.java` | New | objeto de valor | quem comprou: por ora, a conta do participante |
| `ticketing/domain/Tickets.java` | New | repositório (interface) | incluir, listar por comprador, aplicar respostas vencidas só em pendentes |
| `ticketing/domain/PaymentGateway.java` | New | interface | receber o cartão e devolver a resposta e o momento dela |
| `ticketing/domain/EventNotAvailable.java`, `SoldOut.java` | New | erros | evento inexistente, rascunho ou cancelado; sem vaga |
| `ticketing/domain/Event.java` | Modified | agregado | vender uma vaga: exige publicado e vaga disponível |
| `ticketing/application/PurchaseTicket.java` | New | caso de uso | os quatro passos da seção 2, em uma transação |
| `ticketing/application/MyTickets.java` | New | consulta | ingressos de um participante, com o nome do evento |
| `ticketing/application/ApplyGatewayAnswers.java` | New | caso de uso | aplicar um lote de respostas vencidas |
| `ticketing/infrastructure/JdbcTickets.java` | New | repositório | SQL de ingressos |
| `ticketing/infrastructure/JdbcOccupiedSeats.java` | New | vagas ocupadas | contar pendentes e confirmados, de um evento ou de vários |
| `ticketing/infrastructure/NoOccupiedSeats.java` | Removed | implementação provisória | substituída pela anterior |
| `ticketing/infrastructure/SimulatedGateway.java` | New | gateway | tabela de finais, sorteio dos prazos e fator de aceleração |
| `ticketing/infrastructure/GatewayAnswerLoop.java` | New | agendamento | a cada 250 ms, repetir os lotes até esvaziar |
| `ticketing/api/TicketController.java` | New | HTTP | rotas da seção 5 |
| `platform/SecurityConfig.java` | Modified | acesso | papel `PARTICIPANT` nas duas rotas novas |
| `backend/src/main/resources/application.yaml` | Modified | configuração | fator do gateway, com padrão 1 |

**Contrato, tipos e ambiente:**

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `api/tickets.yaml` | New | contrato OpenAPI | rotas da seção 5 |
| `frontend/src/app/api/tickets.api.ts` | New, gerado | tipos | saída do gerador |
| `compose.gates.yaml` | Modified | gates | `GATEWAY_SPEEDUP` igual a 10 |

**Frontend**, em `frontend/src/app/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `app.routes.ts` | Modified | rotas | `/events/:id/purchase` e `/tickets` |
| `core/participant.guard.ts` | New | acesso | visitante vai ao login, com volta ao endereço pedido; organizador recebe o aviso |
| `features/organizer/restricted.component.ts` → `core/restricted.component.ts` | Moved | aviso | o texto passa a depender da área: organizadores ou participantes |
| `core/shell.component.ts` | Modified | topo | participante vê o link "Meus ingressos" |
| `core/ticket-status.ts` | New | rótulos | rótulo do brief e etiqueta de cada status |
| `features/showcase/showcase.page.ts` | Modified | `/` | coluna da compra |
| `features/tickets/purchase.page.ts` | New | `/events/:id/purchase` | dados do evento, cartão, erros e ida para "Meus ingressos" |
| `features/tickets/my-tickets.page.ts` | New | `/tickets` | tabela de ingressos |

**Documentação:** `README.md` passa a descrever a compra e preenche as decisões de R07 e da resposta do gateway; `AGENTS.md` deixa de citar `NoOccupiedSeats` e explica por onde passa uma compra.

**Telas**, conforme `docs/design/catraca.pen`, com o "Estilo base" da spec da F01.

| Tela | Conteúdo |
|---|---|
| Vitrine | nova última coluna, sem título: link "Comprar" com vaga, "Ingressos esgotados" sem vaga. Organizador com vaga: célula vazia |
| Compra | título "Comprar ingresso"; nome do evento; data, hora e local; preço; campo "Número do cartão"; botão "Comprar" |
| Compra, sem vaga | os dados do evento e "Ingressos esgotados" no lugar do campo e do botão |
| Compra, evento fora da vitrine | "Evento não disponível para compra.", sem mais nada no conteúdo |
| Meus ingressos | título "Meus ingressos"; tabela com Evento, Status e Código |

- **Visitante** vê "Comprar" na vitrine, e o link o leva ao login. Depois de entrar, volta à página de compra.
- **Etiquetas:** pendente usa `--pending`; confirmado, `--success`; recusado, `--danger`; cancelado, `--neutral`; estornado, `--info`.
- **Envio:** o botão fica desabilitado enquanto a resposta não chega, para que dois cliques não comprem dois ingressos.

**Database**, em `backend/src/main/resources/db/migration/`:

| Migration File | Tables Affected | Operation | Notes |
|---|---|---|---|
| `V202701011600__tickets.sql` | `tickets` | CREATE | tabela da seção 6 |

## 5. API Contracts

Valem as regras da F01: prefixo `/api/internal`, CSRF em métodos que alteram estado, formato único de erro e erros comuns `unauthenticated` (401) e `forbidden` (403).

**Endpoint: Comprar um ingresso**
- **Method:** POST
- **Path:** `/api/internal/events/{eventId}/purchases`
- **Authentication:** papel `PARTICIPANT`

| Field | Type | Required | Validation | Error codes |
|---|---|---|---|---|
| `cardNumber` | string | Yes | exatamente 16 dígitos de `0` a `9` | `required`, `malformed` |

```json
{ "cardNumber": "4000000000000001" }
```

**Response (201):** o ingresso criado, sempre `PENDING`. A resposta não espera o gateway.

| Field | Type | Description |
|---|---|---|
| `id` | uuid | ingresso |
| `eventName` | string | nome do evento |
| `status` | string | `PENDING`, `CONFIRMED`, `DECLINED`, `CANCELLED` ou `REFUNDED` |
| `code` | string | código de 8 caracteres |

```json
{ "id": "1c9d3a52-6f0e-4b8e-8f43-0b6a5f1f7e21", "eventName": "Workshop de cerâmica", "status": "PENDING", "code": "K7M2Q9XA" }
```

**Ordem das verificações:** sessão (401), papel (403), cartão (422), evento (404) e vaga (409).

| Code | HTTP Status | Description |
|---|---|---|
| `invalid_request` | 422 | cartão inválido, com `cardNumber` em `fields` |
| `event_not_available` | 404 | evento inexistente, em rascunho, cancelado ou com identificador mal formado, sem distinção |
| `sold_out` | 409 | sem vaga disponível |

**Endpoint: Meus ingressos**
- **Method:** GET
- **Path:** `/api/internal/tickets`
- **Authentication:** papel `PARTICIPANT`

**Response (200):** só os ingressos da conta da sessão, no formato acima, da compra mais recente para a mais antiga.

```json
[
  { "id": "1c9d3a52-6f0e-4b8e-8f43-0b6a5f1f7e21", "eventName": "Workshop de cerâmica", "status": "CONFIRMED", "code": "K7M2Q9XA" }
]
```

**Mudança de comportamento em rotas existentes, sem mudar o formato:** `availableSeats` em `GET /api/internal/events` desconta os ingressos pendentes e confirmados, e `PUT /api/internal/organizer/events/{eventId}` passa a recusar de verdade a lotação menor que as vagas ocupadas, com `below_occupied`.

## 6. Data Model

**Table: `tickets`**

| Column | Type | Nullable | Default | Description |
|---|---|---|---|---|
| `id` | `uuid` | No | - | chave primária |
| `event_id` | `uuid` | No | - | evento |
| `buyer_account_id` | `uuid` | Yes | - | conta do participante; vazia em venda sem conta |
| `code` | `varchar(8)` | No | - | código do check-in |
| `status` | `varchar(20)` | No | `'PENDING'` | status do ingresso |
| `price_paid_cents` | `bigint` | No | - | preço vigente no momento da compra, em centavos |
| `checked_in` | `boolean` | No | `false` | passou pelo check-in |
| `gateway_answer` | `varchar(20)` | No | - | resposta que o gateway dará: `CONFIRMED` ou `DECLINED` |
| `gateway_answer_at` | `timestamptz` | No | - | quando ela chega |
| `created_at` | `timestamptz` | No | `now()` | compra |

**Indexes:**

| Index Name | Columns | Type | Purpose |
|---|---|---|---|
| `ix_tickets_occupied` | `event_id`, só `PENDING` e `CONFIRMED` | btree parcial | contar vagas ocupadas |
| `ix_tickets_awaiting_gateway` | `gateway_answer_at`, só `PENDING` | btree parcial | respostas vencidas |
| `ix_tickets_buyer` | `buyer_account_id`, `created_at` | btree | "Meus ingressos" |

**Constraints:**

| Constraint | Type | Definition | Purpose |
|---|---|---|---|
| `fk_tickets_event` | FOREIGN KEY | `event_id REFERENCES events(id)` | evento existente |
| `fk_tickets_buyer` | FOREIGN KEY | `buyer_account_id REFERENCES accounts(id)` | conta existente |
| `uq_tickets_code` | UNIQUE | `code` | R09 |
| `ck_tickets_status` | CHECK | os cinco status | status válidos |
| `ck_tickets_price` | CHECK | `price_paid_cents > 0` | preço válido |
| `ck_tickets_gateway_answer` | CHECK | `CONFIRMED` ou `DECLINED` | respostas válidas |

**Migration:**

```sql
CREATE TABLE tickets (
    id                uuid PRIMARY KEY,
    event_id          uuid        NOT NULL,
    buyer_account_id  uuid,
    code              varchar(8)  NOT NULL,
    status            varchar(20) NOT NULL DEFAULT 'PENDING',
    price_paid_cents  bigint      NOT NULL,
    checked_in        boolean     NOT NULL DEFAULT false,
    gateway_answer    varchar(20) NOT NULL,
    gateway_answer_at timestamptz NOT NULL,
    created_at        timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT fk_tickets_event FOREIGN KEY (event_id) REFERENCES events (id),
    CONSTRAINT fk_tickets_buyer FOREIGN KEY (buyer_account_id) REFERENCES accounts (id),
    CONSTRAINT uq_tickets_code UNIQUE (code),
    CONSTRAINT ck_tickets_status CHECK (status IN ('PENDING', 'CONFIRMED', 'DECLINED', 'CANCELLED', 'REFUNDED')),
    CONSTRAINT ck_tickets_price CHECK (price_paid_cents > 0),
    CONSTRAINT ck_tickets_gateway_answer CHECK (gateway_answer IN ('CONFIRMED', 'DECLINED'))
);

CREATE INDEX ix_tickets_occupied ON tickets (event_id) WHERE status IN ('PENDING', 'CONFIRMED');
CREATE INDEX ix_tickets_awaiting_gateway ON tickets (gateway_answer_at) WHERE status = 'PENDING';
CREATE INDEX ix_tickets_buyer ON tickets (buyer_account_id, created_at);
```

**Gateway simulado, no modo padrão:**

| Final do cartão | Resposta | Prazo sorteado | Faixa do brief |
|---|---|---|---|
| 0001 | aprovado | 2 a 4 s | 2 a 5 s |
| 0002 | recusado | 2 a 4 s | 2 a 5 s |
| 0003 | aprovado | 30 a 38 s | 30 a 40 s |
| 0004 | recusado | 30 a 38 s | 30 a 40 s |
| qualquer outro | recusado | 2 a 4 s | 2 a 5 s |

`GATEWAY_SPEEDUP` divide o prazo sorteado. Com 10, nos gates, os cartões rápidos levam de 0,2 a 0,4 s, e os lentos, de 3 a 3,8 s.

## 7. Error Handling and Testing Strategy

**Error handling:**

| Situação | Backend | Tela |
|---|---|---|
| Cartão inválido | 422; nenhum ingresso, nenhuma vaga ocupada | "Informe os 16 dígitos do cartão.", junto do campo; o que foi digitado permanece |
| Última vaga tomada antes do envio | 409 `sold_out` | "Ingressos esgotados" no lugar do campo e do botão |
| Evento cancelado depois de aberta a página | 404 `event_not_available` | "Evento não disponível para compra." |
| Pagamento recusado | ingresso `DECLINED`; a vaga volta | "recusado" em "Meus ingressos" |
| Resposta para ingresso que não está pendente | ignorada | nada muda |
| Organizador em `/events/:id/purchase` ou `/tickets` | 403 | "Acesso restrito a participantes." |
| Visitante nos mesmos endereços, ou sessão encerrada | 401 | ida para o login, com volta ao endereço pedido |
| Falha inesperada | 500 `internal_error`; nada é gravado | "Algo deu errado. Tente de novo." |
| Processo cai com ingressos pendentes | na volta, o laço aplica as respostas vencidas | o status novo aparece ao recarregar |

**Test File Structure:**

| Test File | Test Type | Target |
|---|---|---|
| `backend/src/test/java/catraca/ticketing/domain/TicketTest.java` | Unit | `Ticket`, `TicketCode` e `CardNumber` |
| `backend/src/test/java/catraca/ticketing/domain/EventTest.java` | Modified, Unit | venda de uma vaga |
| `backend/src/test/java/catraca/ticketing/infrastructure/SimulatedGatewayTest.java` | Unit | tabela e prazos |
| `backend/src/test/java/catraca/ticketing/application/PurchaseTicketTest.java` | Integration, Postgres real | bloqueio, preço e código repetido |
| `backend/src/test/java/catraca/ticketing/application/ApplyGatewayAnswersTest.java` | Integration, Postgres real | lotes e ingresso não pendente |
| `backend/src/test/java/catraca/ticketing/api/PurchaseApiTest.java` | Integration, Postgres real | compra, recusas, acesso e "Meus ingressos" |
| `backend/src/test/java/catraca/ticketing/api/PurchaseBurstTest.java` | Integration, Postgres real | rajadas |
| `frontend/src/app/features/showcase/showcase.page.spec.ts` | Modified, Unit | coluna da compra por papel |
| `frontend/src/app/features/tickets/purchase.page.spec.ts` | Unit | compra e erros |
| `frontend/src/app/features/tickets/my-tickets.page.spec.ts` | Unit | rótulos e tabela vazia |
| `frontend/src/app/core/participant.guard.spec.ts` | Unit | visitante e organizador |

Os testes existentes da vitrine, que contam cinco colunas, e os do topo são atualizados para o novo comportamento, não removidos.

**Test functions:**

| Test Function | Description | Assertions |
|---|---|---|
| `newTicketIsPendingWithCurrentPrice` | compra | `PENDING`, preço do evento, sem check-in |
| `codeUsesOnlyUnambiguousCharacters` | muitos sorteios | 8 caracteres do alfabeto, nunca `Z` |
| `acceptsOnlySixteenDigits` | 15, 17, letra, espaço, dígito não ASCII, número em JSON, vazio e ausente | recusa com o código certo |
| `cardNumberNeverShowsItself` | conversão em texto | sem os dígitos |
| `sellsOnlyPublishedEventWithFreeSeat` | rascunho, cancelado, lotado e com vaga | só o último vende |
| `sellsPublishedEventAfterItsStart` | data passada | vende |
| `answersFollowTheCardTable` | os quatro finais e outros | resposta da tabela |
| `delaysStayInsideTheBriefRange` | muitos sorteios, fator 1 | 2 a 4 s e 30 a 38 s |
| `speedupIsOneByDefault` | configuração sem a variável | fator 1 |
| `locksEventBeforeCountingSeats` | contagem observada durante a compra | a linha já está bloqueada para outra transação |
| `drawsAnotherCodeWhenTaken` | primeiro código já existente | ingresso gravado com o segundo |
| `priceChangeKeepsPricePaidBefore` | compra, mudança de preço e compra | valores pagos diferentes |
| `answerChangesOnlyPendingTickets` | resposta vencida em cada status | só o pendente muda |
| `repeatsUntilTheQueueIsEmpty` | 250 respostas vencidas | todas aplicadas em uma volta do laço |
| `concurrentLoopsApplyEachAnswerOnce` | duas execuções simultâneas | todas aplicadas, sem erro |
| `declinedPurchaseReleasesSeat` | final 0004 na última vaga | esgotado e, depois, compra aceita |
| `refusalsCreateNoTicket` | cartão, evento, vaga e papel | contagem de ingressos igual |
| `listsOnlyOwnTickets` | duas contas | cada uma vê os seus |
| `thirtySimultaneousPurchasesSellExactlyFive` | 10 eventos novos, lotação 5 | 5 aceitas e 25 recusadas em cada um; códigos distintos |
| `capacityNeverFallsBelowSeatsUnderConcurrency` | 10 eventos novos, 30 compras e 6 reduções embaralhadas | ocupadas até a lotação gravada; há compras e reduções aceitas no conjunto |

**Gates:** os mesmos de `./scripts/gates.sh`, sem gate novo. As rajadas rodam dentro dos testes do backend.

**Cenários de navegador a exercitar durante a implementação:** comprar a partir da vitrine como visitante, com login no meio; cartão inválido; última vaga tomada com a página aberta; recarregar "Meus ingressos" até a confirmação.

## PRD Traceability

| PRD block | Onde está nesta spec |
|---|---|
| Consumes | seção 1, Input contracts |
| Provides | seção 1, Output contracts |
| Capabilities | seções 2, 3, 5 e 6 |
| Experience | seção 4, Telas |
| Error Handling | seção 7 |
