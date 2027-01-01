# Spec: Cancelamento

## 1. Technical Overview

**O quê:** a ação de cancelar um evento publicado, na página de gestão, que encerra a venda e, na mesma transação, estorna os ingressos confirmados e cancela os pendentes.

**Por quê:** a situação `CANCELLED` já existe e já é respeitada pela vitrine, pela edição, pela publicação e pela compra. Falta a transição que leva o evento até ela sem deixar, nem por um instante, um evento cancelado com ingresso que ainda vale.

**Scope**

**Included:**
- Cancelamento de evento publicado, só pelo dono, irreversível.
- Mudança dos ingressos: confirmado para estornado, pendente para cancelado. Os recusados não mudam.
- Seção "Cancelar evento" na página de gestão de evento publicado.
- Rota nova em `api/events.yaml`, com tipos regenerados.
- Prova, nos gates, da disputa do cancelamento com compras e com respostas do gateway.

**Excluded:**
- Painel, check-in e rotas `/api/partner/**`.
- Encontro do cancelamento com o check-in e com a API de parceiros. Aqui, um ingresso que já passou pelo check-in é preparado no banco.
- Motivo do cancelamento, data do cancelamento, aviso ao participante e desfazer.
- Estorno em gateway: o estorno é só o status do ingresso.

**Input contracts (Consumes):**

| Entrada | Forma |
|---|---|
| Sessão com identificador e papel | `AccountPrincipal`, recebido no controller |
| Contas da seed | `organizador1` e `organizador2` |
| Evento com dono e situação | agregado `Event`, carregado por `Events.findForUpdate` |
| Página de gestão | `/organizer/events/:id`, que já mostra o evento cancelado só para leitura |
| Ingresso com evento e status | tabela `tickets`, alterada pelo repositório `Tickets`, sem carregar os ingressos |
| Resposta do gateway | `ApplyGatewayAnswers`, que só altera ingresso `PENDING` |

**Output contracts (Provides):**

| Saída | Forma |
|---|---|
| Evento cancelado de forma irreversível | `events.status` igual a `CANCELLED`, sem ação que o tire dessa situação |
| Ingressos do evento cancelado | nenhum `PENDING` ou `CONFIRMED`: viram `CANCELLED` e `REFUNDED` na mesma transação. `price_paid_cents` e `checked_in` não mudam |

## 2. Architecture Impact

```mermaid
graph TD
    P["Gestão: /organizer/events/:id"] --> C["app-cancel-event"]
    C --> POST["POST /api/internal/organizer/events/{id}/cancellation"]
    POST --> SEC["SecurityConfig: papel ORGANIZER, pelo prefixo"]
    SEC --> U["application: CancelEvent"]
    U --> D["domain: Event, TicketStatus, Events, Tickets"]
    JE["infrastructure: JdbcEvents"] --> D
    JT["infrastructure: JdbcTickets"] --> D
    JE --> DB["events e tickets (Postgres 18)"]
    JT --> DB
    L["Laço do gateway, sem mudança"] --> DB
```

**Cancelamento, em uma transação dentro da requisição (TD-04):**
1. Bloquear a linha do evento com `Events.findForUpdate` e conferir o dono.
2. O domínio confirma que o evento está publicado e o leva a cancelado.
3. Gravar o evento.
4. Mudar todos os ingressos pendentes e confirmados do evento em um único `UPDATE`.

A resposta só sai depois da confirmação da transação, com tudo concluído. Qualquer falha desfaz os quatro passos.

**O que cada disputa encontra:**

| Disputa | Quem chega primeiro | Resultado |
|---|---|---|
| Compra | compra | o cancelamento espera o bloqueio do evento e alcança o ingresso recém-criado |
| Compra | cancelamento | a compra espera, encontra o evento cancelado e recebe `event_not_available` |
| Resposta do gateway | resposta | o `UPDATE` espera a linha do ingresso e a reavalia: confirmado vira estornado; recusado fica como está |
| Resposta do gateway | cancelamento | o laço pula a linha bloqueada e depois não a encontra mais como pendente |
| Edição ou publicação | cancelamento | esperam o bloqueio e recebem `event_cancelled` |
| Edição | edição | o cancelamento vale sobre os dados já editados |

## 3. Technical Decisions

Restrições de `docs/decisions/technical-decisions-fundacao.md`, que não são reabertas aqui: TD-02 (bloqueio da linha do evento), TD-03 (só pendente recebe resposta), TD-04 (uma transação na requisição), TD-06 (testes), TD-08 (`JdbcClient`) e TD-09 (DDD, sem evento de domínio assíncrono).

| Decision | Chosen Approach | Alternative Considered | Trade-off |
|---|---|---|---|
| Mudança dos ingressos | um só `UPDATE` por evento, que escolhe o status novo pelo atual | um comando para confirmados e outro para pendentes; ou carregar cada ingresso e gravá-lo | o SQL fica um pouco menos direto; com dois comandos, um ingresso confirmado pelo gateway entre eles escaparia dos dois |
| Cancelar de novo | recusar com 409 `event_cancelled`, como na edição e na publicação | responder 200 sem mudar nada, como ao publicar de novo | quem repete o pedido recebe um erro; a tela o trata recarregando o evento |
| Cancelar rascunho | 409 com código novo, `event_not_published` | 422 | mais um código na API interna |
| Seção na tela | componente próprio, com um único ponto de inclusão na página | escrever tudo na página de gestão | um arquivo a mais; em troca, a página, que outras features também mudam, recebe poucas linhas |

**Premissas aplicadas sem entrevista (política de aceite automático), para revisão:**

| # | Premissa | Origem |
|---|---|---|
| 1 | **Sem confirmação antes de cancelar.** Um clique cancela, e não há volta. O desenho mostra só o aviso "O cancelamento é irreversível." e o `AGENTS.md` proíbe janela de confirmação | desenho e regras do projeto |
| 2 | **Evento publicado que já começou pode ser cancelado.** O brief não limita o cancelamento pela data | detalhe omitido no PRD |
| 3 | **Ingresso estornado mantém `checked_in` e o valor pago.** São o registro do que aconteceu; quem conta check-ins e receita considera só os confirmados, como define R12 | detalhe omitido no PRD |
| 4 | **O cancelamento não carrega ingressos nem compradores.** Os status mudam por evento, direto no SQL, e o caso de uso recebe só a quantidade alterada. Assim ele vale para qualquer ingresso do evento, inclusive sem conta, que a coluna `buyer_account_id` já admite | coordenação da wave |
| 5 | **Cancelar duas vezes responde 409**, e a tela passa a mostrar o evento cancelado, sem mensagem de erro | recomendação técnica |
| 6 | **Texto do erro:** "Não foi possível cancelar o evento. Tente de novo.", o do desenho, no lugar do aviso geral usado nas demais ações | desenho |
| 7 | **O aviso de erro fica onde a página já mostra os seus**, acima do título. O desenho o põe abaixo | padrão do código |
| 8 | **Seção abaixo de "Editar evento".** O desenho a põe em uma segunda coluna, junto do check-in; as duas colunas ficam para quando a página tiver todas as seções | redução de conflito na wave |
| 9 | **Sem mensagem de sucesso.** A etiqueta "cancelado" e os dados só para leitura já indicam o resultado | desenho |
| 10 | **Nenhuma migração.** As colunas e os status já existem. A irreversibilidade é garantida no domínio, sob o bloqueio do evento, sem gatilho no banco | padrão do código |
| 11 | **Escopo completo.** O PRD não separa Core e Full para esta feature | política de escopo |
| 12 | **Gate único,** `./scripts/gates.sh`, que já reúne todos | gates detectados |
| 13 | **Superfícies do contrato:** HTTP API, UI, Worker e E2E. O Worker cobre só o efeito do laço do gateway sobre evento cancelado | política de superfícies |

**Cuidados de implementação:**
- **Ordem dos bloqueios:** sempre o evento e, depois, os ingressos. Quem bloquear um ingresso antes do evento abre caminho para deadlock com o cancelamento.
- **Regra no domínio, comando no repositório:** qual status cada ingresso recebe é definido em `TicketStatus`, e o SQL é montado a partir dele, como `JdbcOccupiedSeats` já faz com as vagas.
- **Sem leitura de ingresso:** nada de mapeador de linha novo nem de `Buyer` nesta feature.
- **Índice:** os status aparecem no texto do comando, não como parâmetro, para que `ix_tickets_occupied` possa ser usado.
- **Transação:** `CancelEvent` é chamado pelo controller, de outra classe, porque `@Transactional` não age em chamada interna.
- **Log:** uma linha com o identificador do evento e a quantidade de ingressos alterados, sem código de ingresso nem dado de comprador.
- **Se surgir necessidade de migração**, apesar da premissa 10, a versão reservada para esta feature é `V202701011915`, para não colidir com as da mesma wave.

## 4. Component Overview

**Backend**, em `backend/src/main/java/catraca/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `ticketing/application/CancelEvent.java` | New | caso de uso | os quatro passos da seção 2, em uma transação |
| `ticketing/domain/EventNotPublished.java` | New | erro | rascunho não pode ser cancelado |
| `ticketing/domain/Event.java` | Modified | agregado | cancelar: só publicado; recusar rascunho e evento já cancelado |
| `ticketing/domain/TicketStatus.java` | Modified | status | status que cada ingresso recebe quando o evento é cancelado |
| `ticketing/domain/Tickets.java` | Modified | repositório (interface) | mudar os ingressos de um evento cancelado, pelo identificador do evento, e informar quantos mudaram |
| `ticketing/infrastructure/JdbcTickets.java` | Modified | repositório | o `UPDATE` único |
| `ticketing/api/OrganizerEventController.java` | Modified | HTTP | rota da seção 5 e tradução de `EventNotPublished` |

`SecurityConfig` não muda: a rota fica sob `/api/internal/organizer/`, que já exige o papel. A vitrine, a edição, a publicação e a compra também não mudam.

**Contrato e tipos:**

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `api/events.yaml` | Modified | contrato OpenAPI | rota da seção 5, logo depois da publicação |
| `frontend/src/app/api/events.api.ts` | Modified, gerado | tipos | saída do gerador; em conflito de merge, gerar de novo |

**Frontend**, em `frontend/src/app/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `features/organizer/cancel-event.component.ts` | New | seção "Cancelar evento" | título, aviso e botão; botão desabilitado enquanto a resposta não chega |
| `features/organizer/manage-event.page.ts` | Modified | `/organizer/events/:id` | incluir a seção em evento publicado, enviar o pedido e mostrar o evento devolvido ou o erro |

**Documentação:** `README.md` passa a citar o cancelamento em "O que já funciona". `AGENTS.md` atualiza a situação do projeto e registra a ordem dos bloqueios.

**Tela**, conforme `docs/design/catraca.pen`, com o "Estilo base" da spec da F01 e sem cor nem componente novo.

| Situação | Conteúdo |
|---|---|
| Publicado | abaixo de "Editar evento", um painel com o título "Cancelar evento", o texto "O cancelamento é irreversível." e o botão secundário "Cancelar evento" |
| Rascunho | sem o painel |
| Cancelado | como já é hoje: etiqueta "cancelado" e "Dados do evento" em texto, sem campo nem botão |
| Falha | aviso "Não foi possível cancelar o evento. Tente de novo."; o painel continua disponível |

- **Ao acionar:** somem o aviso de erro anterior e "Alterações salvas.".
- **Texto digitado e não salvo** em "Editar evento" é perdido quando o cancelamento dá certo, porque o formulário deixa de existir. Em caso de falha, permanece.

## 5. API Contracts

Valem as regras da F01: prefixo `/api/internal`, CSRF em métodos que alteram estado, formato único de erro e erros comuns `unauthenticated` (401) e `forbidden` (403).

**Endpoint: Cancelar evento**
- **Method:** POST
- **Path:** `/api/internal/organizer/events/{eventId}/cancellation`
- **Authentication:** papel `ORGANIZER`, dono do evento
- **Corpo:** nenhum

**Response (200):** o evento no formato do detalhe, com `status` igual a `CANCELLED` e os demais dados sem mudança. Quando a resposta sai, os ingressos já mudaram.

```json
{
  "id": "7b0f6c1e-4a57-4f0e-9a55-2f4f8d7a1c33",
  "name": "Workshop de cerâmica",
  "startsAt": "2027-02-06T14:00:00-03:00",
  "venue": "Ateliê Central",
  "capacity": 4,
  "priceCents": 8000,
  "status": "CANCELLED"
}
```

**Ordem das verificações:** sessão (401), papel (403), evento existente e do próprio organizador (404) e situação do evento (409).

| Code | HTTP Status | Description |
|---|---|---|
| `event_not_found` | 404 | inexistente, de outro organizador ou com identificador mal formado, sem distinção |
| `event_not_published` | 409 | evento em rascunho; nada muda |
| `event_cancelled` | 409 | evento já cancelado; nada muda |

```json
{ "error": "event_not_published" }
```

Nenhuma outra rota muda de formato. `PUT /api/internal/organizer/events/{eventId}` e a publicação já respondem 409 `event_cancelled`, e a compra, 404 `event_not_available`.

## 6. Data Model

Nenhuma tabela, coluna, índice ou restrição nova, e nenhuma migração.

| Table | Column | Uso nesta feature |
|---|---|---|
| `events` | `status` | `PUBLISHED` passa a `CANCELLED` |
| `tickets` | `status` | muda conforme a tabela abaixo |
| `tickets` | `gateway_answer`, `gateway_answer_at` | não mudam; deixam de ter efeito, porque o laço só lê pendentes |
| `tickets` | `price_paid_cents`, `checked_in` | não mudam |

| Status do ingresso | Depois do cancelamento |
|---|---|
| `PENDING` | `CANCELLED` |
| `CONFIRMED`, com ou sem check-in | `REFUNDED` |
| `DECLINED` | `DECLINED` |

O índice parcial `ix_tickets_occupied` já cobre a busca por evento em `PENDING` e `CONFIRMED`.

## 7. Error Handling and Testing Strategy

**Error handling:**

| Situação | Backend | Tela |
|---|---|---|
| Rascunho, por requisição direta | 409 `event_not_published` | a ação não existe |
| Evento já cancelado em outra aba | 409 `event_cancelled` | a página recarrega o evento e o mostra só para leitura |
| Edição ou publicação por página aberta antes do cancelamento | 409 `event_cancelled`; nada é gravado | idem |
| Compra que disputa com o cancelamento | 404 `event_not_available`, ou o ingresso criado também é cancelado ou estornado | "Evento não disponível para compra." |
| Resposta do gateway depois do cancelamento | ignorada | nada muda |
| Falha no meio do cancelamento | 500 `internal_error`; evento e ingressos ficam como estavam | "Não foi possível cancelar o evento. Tente de novo." |
| Resposta perdida depois de gravada | o evento está cancelado | o mesmo aviso; a nova tentativa recebe 409, e a página mostra o evento cancelado |
| Evento alheio ou inexistente | 404 `event_not_found` | "Evento não encontrado." |
| Participante; visitante ou sessão encerrada | 403; 401 | "Acesso restrito a organizadores."; ida para o login |

**Test File Structure:**

| Test File | Test Type | Target |
|---|---|---|
| `backend/src/test/java/catraca/ticketing/domain/EventTest.java` | Modified, Unit | cancelar o evento |
| `backend/src/test/java/catraca/ticketing/domain/TicketTest.java` | Modified, Unit | status após o cancelamento |
| `backend/src/test/java/catraca/ticketing/application/CancelEventTest.java` | New, Integration, Postgres real | ingressos, falha no meio e disputa com o gateway |
| `backend/src/test/java/catraca/ticketing/api/CancelEventApiTest.java` | New, Integration, Postgres real | rota, recusas, acesso e efeitos na vitrine e na compra |
| `backend/src/test/java/catraca/ticketing/api/PurchaseBurstTest.java` | Modified, Integration, Postgres real | compras simultâneas ao cancelamento |
| `backend/src/test/java/catraca/ticketing/api/EventApiTest.java` | Modified, apoio | endereço do cancelamento; o preparo de evento cancelado no banco continua existindo |
| `frontend/src/app/features/organizer/manage-event.page.spec.ts` | Modified, Unit | seção por situação, sucesso, falha e conflito |

- Os testes existentes que listam os botões da página de evento publicado passam a incluir "Cancelar evento"; nenhum é removido.
- Todo teste novo que grava ingresso diretamente no banco informa `buyer_account_id`, com a conta de um participante.

**Test functions:**

| Test Function | Description | Assertions |
|---|---|---|
| `cancelsOnlyPublishedEvent` | rascunho, publicado e cancelado | só o publicado muda; os outros dão o erro certo |
| `cancelsPublishedEventAfterItsStart` | data passada | cancelado |
| `cancellationRefundsConfirmedAndCancelsPending` | os cinco status | conforme a tabela da seção 6; `CANCELLED` e `REFUNDED` não mudam |
| `cancelsEventAndItsTicketsTogether` | confirmado, confirmado com check-in, pendente e recusado | status novos; valor pago e check-in iguais |
| `leavesTicketsOfOtherEventsAlone` | dois eventos com ingressos | o outro evento não muda |
| `failureLeavesEverythingAsItWas` | erro ao mudar os ingressos | evento publicado, ingressos com o mesmo status; nova tentativa funciona |
| `gatewayAnswerBeingAppliedIsNotLost` | resposta aplicada em transação ainda aberta quando o cancelamento chega | aprovado termina `REFUNDED`; recusado continua `DECLINED` |
| `lateGatewayAnswerChangesNothing` | respostas vencidas depois do cancelamento, aprovada e recusada | continuam `CANCELLED` |
| `concurrentAnswersAndCancellationLeaveNothingAlive` | 10 eventos novos, laço e cancelamento ao mesmo tempo | nenhum `PENDING` nem `CONFIRMED`; nenhum deadlock |
| `cancelledEventLeavesTheShowcaseAndStopsSelling` | cancelamento pela rota | fora da vitrine; compra com 404 |
| `cancelledEventRefusesEveryChange` | editar, publicar e cancelar de novo | 409 `event_cancelled`; linha igual |
| `draftCannotBeCancelled` | rascunho | 409 `event_not_published`; continua rascunho |
| `cancellationByOthersIsRefused` | outro organizador, participante e visitante | 404, 403 e 401; evento e ingressos sem mudança |
| `purchasesDuringCancellationLeaveNothingAlive` | 10 eventos novos, 30 compras e um cancelamento embaralhados | nenhum pendente ou confirmado; há compras aceitas e recusadas no conjunto |

**Testes da tela:** a seção só aparece em evento publicado; o sucesso mostra o evento só para leitura; a falha mostra o texto do desenho e mantém a seção; o 409 recarrega o evento; "Alterações salvas." some ao cancelar; dois cliques enviam um pedido só.

**Gates:** os mesmos de `./scripts/gates.sh`, sem gate novo.

**Cenários de navegador a exercitar durante a implementação:** cancelar e recarregar; salvar por uma aba aberta antes do cancelamento; ver "Meus ingressos" com um ingresso confirmado e um pendente.

## PRD Traceability

| PRD block | Onde está nesta spec |
|---|---|
| Consumes | seção 1, Input contracts |
| Provides | seção 1, Output contracts |
| Capabilities | seções 2, 3, 5 e 6 |
| Experience | seção 4, Tela |
| Error Handling | seção 7 |
