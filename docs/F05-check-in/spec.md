# Spec: Check-in

## 1. Technical Overview

**O quê:** o check-in de um ingresso pelo código, na página de gestão do evento, com as cinco mensagens da R10.

**Por quê:** a entrada é decidida uma única vez por ingresso, mesmo com duas tentativas ao mesmo tempo, e nunca contra a situação real do evento. Por isso a decisão é tomada no servidor, com a linha do evento bloqueada, a mesma que o cancelamento bloqueia (TD-04).

**Scope**

**Included:**
- Rota que recebe um código e devolve uma das cinco situações da R10, na ordem do brief.
- Marca de check-in no ingresso, na coluna `checked_in`, que já existe.
- Bloco "Check-in" na página de gestão, em componente próprio.
- Contrato `api/check-in.yaml`, com tipos gerados para o Angular.

**Excluded:**
- Ação de cancelar. O evento cancelado é preparado no banco nos testes desta feature.
- Números do painel e o campo `checkedIn` na API de parceiros.
- Desfazer check-in, limite de horário, leitura por câmera e histórico de tentativas.

**Input contracts (Consumes):**

| Entrada | Forma |
|---|---|
| Sessão com identificador e papel | `AccountPrincipal`, recebido no controller |
| Contas da seed | `organizador1` e `organizador2` |
| Evento, dono e situação | agregado `Event`, carregado por `Events.findForUpdate` |
| Página de gestão | `/organizer/events/:id`, `ManageEventPage` |
| Ingresso com código, evento, status e check-in | tabela `tickets` |

**Output contracts (Provides):**

| Saída | Forma |
|---|---|
| Ingresso que passou pelo check-in | `tickets.checked_in` igual a `true`, com o status inalterado |
| Campo de check-in e mensagens | componente `CheckInComponent`, na página de gestão |

## 2. Architecture Impact

```mermaid
graph TD
    P["Gestão: /organizer/events/:id"] --> C["CheckInComponent"]
    C --> R["POST /api/internal/organizer/events/{id}/check-ins"]
    R --> SEC["SecurityConfig: papel ORGANIZER, pelo prefixo"]
    SEC --> A["application: CheckInTicket"]
    A --> D["domain: Event, Events, CheckIns, CheckInResult, TypedCode"]
    J["infrastructure: JdbcCheckIns, JdbcEvents"] --> D
    J --> DB["events e tickets (Postgres 18)"]
```

**Check-in, em uma transação:**
1. Bloquear a linha do evento e conferir o dono. Evento alheio ou inexistente para aqui.
2. Validar o código digitado.
3. Em outro comando, buscar o ingresso pelo código **e** pelo evento.
4. Decidir o resultado no domínio, na ordem da R10.
5. Só no resultado `ADMITTED`, marcar o ingresso. A resposta sai depois de a transação ser gravada.

## 3. Technical Decisions

Restrições de `docs/decisions/technical-decisions-fundacao.md`, que não são reabertas aqui: TD-02 (bloqueio do evento), TD-04 (cancelamento em uma transação), TD-06 (testes e gates), TD-08 (`JdbcClient`) e TD-09 (DDD).

| Decision | Chosen Approach | Alternative Considered | Trade-off |
|---|---|---|---|
| Uma só entrada por ingresso | bloquear a linha do evento e, ao marcar, repetir no `UPDATE` as condições "confirmado" e "ainda não marcado" | só o `UPDATE` condicional, sem bloqueio | check-ins e compras do mesmo evento entram em fila; em troca, um cancelamento simultâneo nunca se mistura com a decisão |
| Resposta das cinco situações | 200 com `result`, um valor por situação | 4xx para as quatro recusas | o status HTTP não diz se a entrada foi liberada; em troca, erro HTTP fica só para pedido que não pôde ser avaliado |
| Leitura do ingresso | interface própria, `CheckIns`, que lê só identificador, status e marca | buscar o agregado `Ticket` completo | um segundo caminho de leitura da mesma tabela; em troca, o check-in não depende de quem comprou |
| Evento cancelado | a mensagem ocupa o lugar do campo, como no desenho | manter o campo | a lista da R10 em evento cancelado só é vista na API ou em página aberta antes do cancelamento |

### Assumptions

Não houve entrevista. Os padrões abaixo vêm da Auto-Accept Policy do `spec-writer`, na linha indicada entre parênteses, e estão aqui para revisão.

**Com efeito no produto:**
- **Código digitado:** espaços nas pontas são descartados, e minúscula vale como maiúscula. Os códigos sorteados só têm maiúsculas e algarismos, então isso nunca aponta para outro ingresso. *(partial PRD specifications)*
- **Código vazio:** é erro do campo, "Informe o código do ingresso.", e não uma das cinco mensagens. A R10 não trata desse caso. *(partial PRD specifications)*
- **Rascunho:** a página não mostra o bloco, como no desenho. A API não tem recusa própria para rascunho: sem ingressos, responde `INVALID_TICKET`. *(technical decisions)*
- **Página aberta antes do cancelamento:** o campo continua até recarregar, e vale a lista da R10. O check-in não recarrega o evento sozinho. *(technical decisions)*
- **Posição na página:** o bloco fica abaixo das seções atuais, em uma coluna só. O desenho o põe em uma segunda coluna; ela fica para quando a página tiver todas as seções, e até lá a tela difere do desenho. *(technical decisions)*
- **Depois do resultado,** o código continua no campo, como no desenho. *(technical decisions)*
- **Resposta perdida na rede:** se o check-in foi gravado e a resposta não chegou, a tela mostra o erro geral, e a nova tentativa mostra "Ingresso já utilizado". Distinguir os dois casos exigiria registrar as tentativas, o que o brief não pede. *(technical decisions)*

**Técnicas:**
- **O check-in não lê o comprador.** `buyer_account_id` aceita nulo, para venda sem conta. Montar `Buyer` ou `Ticket` a partir dessa coluna funcionaria com os ingressos da vitrine e falharia com os demais, então a consulta nem a seleciona. *(technical decisions)*
- **Sem dependência nova e sem migração.** Se a implementação precisar de uma, a versão reservada é `V202701011905`, para não repetir número na wave paralela. *(technical decisions)*
- **Escopo completo:** o PRD não separa Core e Full nesta feature. *(scope)*
- **Superfícies do contrato:** `HTTP API`, `UI` e `E2E`, as que têm sinal no PRD. Não há processamento em segundo plano. *(contract surface set)*
- **Gate:** o único detectado é `./scripts/gates.sh`, que já reúne os demais. *(quality gates)*

**Cuidados de implementação:**
- **Ordem dos bloqueios (TD-02):** sempre o evento e, depois, o ingresso, que só é bloqueado pelo `UPDATE` da marcação. Na ordem inversa, o check-in e o cancelamento, que bloqueia o evento e muda os ingressos, poderiam travar um ao outro.
- **Leitura depois do bloqueio:** buscar o ingresso em comando posterior. Uma leitura no mesmo comando poderia trazer o ingresso como estava antes de outro check-in ou do cancelamento.
- **Marcação que não altera nenhuma linha** é falha inesperada: a transação é desfeita, e a resposta é 500. Nunca vira `ADMITTED`.
- **Ingresso de outro evento** não é lido: a busca filtra pelos dois valores, e o resultado é igual ao de código inexistente.
- **Texto que o banco recusa**, como o caractere nulo, não chega à consulta: `Text.isStorable` decide, e o resultado é `INVALID_TICKET`.
- **Log:** registra o resultado e o identificador do ingresso, nunca o código, que vale como entrada.
- **Dois cliques:** o botão fica desabilitado até a resposta. Sem isso, a segunda requisição trocaria "Entrada liberada" por "Ingresso já utilizado" na tela.
- **Testes que incluem ingresso direto no banco** sempre preenchem `buyer_account_id` com uma conta existente.

## 4. Component Overview

**Backend**, em `backend/src/main/java/catraca/ticketing/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `domain/CheckInResult.java` | New | regra da R10 | as cinco situações e a decisão, na ordem do brief, a partir da situação do evento e do ingresso encontrado |
| `domain/TypedCode.java` | New | objeto de valor | código como foi digitado: obrigatório, texto, sem espaços nas pontas, em maiúsculas |
| `domain/CheckIns.java` | New | repositório (interface) | buscar, por evento e código, identificador, status e marca do ingresso; marcar o ingresso |
| `application/CheckInTicket.java` | New | caso de uso | os cinco passos da seção 2, em uma transação |
| `infrastructure/JdbcCheckIns.java` | New | repositório | SQL da busca, só com as colunas necessárias, e do `UPDATE` condicional |
| `api/CheckInController.java` | New | HTTP | rota da seção 5 e a tradução de `EventNotFound` |

`SecurityConfig` não muda: a rota fica sob `/api/internal/organizer/`, que já exige o papel. `Event`, `Ticket`, `Tickets`, `JdbcTickets` e `OrganizerEventController` também não mudam.

**Contrato e tipos:**

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `api/check-in.yaml` | New | contrato OpenAPI | rota da seção 5; arquivo separado de `events.yaml` |
| `frontend/src/app/api/check-in.api.ts` | New, gerado | tipos | saída do gerador |

**Frontend**, em `frontend/src/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `app/features/organizer/check-in.component.ts` | New | bloco "Check-in" | recebe o identificador do evento e se ele está cancelado; envia o código e mostra o resultado |
| `app/features/organizer/manage-event.page.ts` | Modified | página de gestão | inclui o componente, fora do rascunho; trata 403 e 404 dele como os da própria página |

**Ponto de inclusão em `manage-event.page.ts`:** uma única tag, `app-check-in`, dentro do bloco que exibe o evento carregado e logo depois do fechamento do `@if`/`@else` que alterna "Dados do evento" e "Editar evento". Fica fora dos dois ramos, com a própria condição de não ser rascunho. Não vem antes do formulário de edição, porque os testes atuais enviam o primeiro formulário da página. Além da tag, a página só ganha o `import` e a ligação com o tratamento de recusas que já existe. O layout geral e o `styles.css` não mudam.

**Tela**, conforme `docs/design/catraca.pen`, com o "Estilo base" da spec da F01:

| Situação do evento | Conteúdo do bloco |
|---|---|
| Rascunho | o bloco não aparece |
| Publicado | título "Check-in", campo "Código do ingresso", botão "Fazer check-in" e, depois do envio, o resultado |
| Cancelado | título "Check-in" e o aviso "Evento cancelado", sem campo nem botão |

| `result` | Mensagem | Aviso |
|---|---|---|
| `INVALID_TICKET` | Ingresso inválido para este evento | erro |
| `EVENT_CANCELLED` | Evento cancelado | erro |
| `NOT_CONFIRMED` | Ingresso não confirmado | erro |
| `ALREADY_USED` | Ingresso já utilizado | erro |
| `ADMITTED` | Entrada liberada | sucesso |

O resultado anterior some quando um novo código é enviado. Assim, a mesma mensagem duas vezes seguidas é anunciada de novo por leitores de tela.

**Documentação:** `README.md` e `AGENTS.md` passam a dizer que o check-in existe, e o `AGENTS.md` aponta `CheckInTicket` como único lugar que marca ingresso.

**Database:** nenhuma migração.

## 5. API Contracts

Valem as regras da F01: prefixo `/api/internal`, CSRF em métodos que alteram estado, formato único de erro e erros comuns `unauthenticated` (401) e `forbidden` (403).

**Endpoint: Fazer check-in**
- **Method:** POST
- **Path:** `/api/internal/organizer/events/{eventId}/check-ins`
- **Authentication:** papel `ORGANIZER`, dono do evento

| Field | Type | Required | Validation | Error codes |
|---|---|---|---|---|
| `code` | string | Yes | texto não vazio | `required`, `malformed` |

```json
{ "code": "K7M2Q9XA" }
```

**Response (200):** a primeira situação verdadeira, nesta ordem.

| Ordem | `result` | Quando | Marca o ingresso |
|---|---|---|---|
| 1 | `INVALID_TICKET` | o código não existe ou é de outro evento | não |
| 2 | `EVENT_CANCELLED` | o evento está cancelado | não |
| 3 | `NOT_CONFIRMED` | o ingresso não está confirmado | não |
| 4 | `ALREADY_USED` | o ingresso já passou pelo check-in | não |
| 5 | `ADMITTED` | nenhuma das anteriores | sim |

```json
{ "result": "ADMITTED" }
```

**Ordem das verificações:** sessão (401), papel (403), evento (404) e código (422), como nas demais rotas do organizador. Um corpo que não é JSON válido responde 422 antes de o evento ser consultado.

| Code | HTTP Status | Description |
|---|---|---|
| `event_not_found` | 404 | evento inexistente, de outro organizador ou com identificador mal formado, sem distinção |
| `invalid_request` | 422 | código vazio, ausente ou que não é texto, com `code` em `fields` |

## 6. Data Model

Nenhuma tabela, coluna ou índice novo. Colunas de `tickets` usadas:

| Column | Uso |
|---|---|
| `id` | marcação |
| `code` | busca, pelo índice de `uq_tickets_code` |
| `event_id` | busca, junto com o código |
| `status` | decisão; nunca é alterado aqui |
| `checked_in` | decisão e marcação |

A marcação é um `UPDATE` pelo identificador, com as condições `status = 'CONFIRMED'` e `checked_in = false`.

## 7. Error Handling and Testing Strategy

**Error handling:**

| Situação | Backend | Tela |
|---|---|---|
| Código vazio | 422; nada é marcado | "Informe o código do ingresso.", junto do campo |
| Mesmo código duas vezes ao mesmo tempo | a segunda espera o bloqueio e recebe `ALREADY_USED` | uma "Entrada liberada" e uma "Ingresso já utilizado" |
| Cancelamento em andamento | o check-in espera e recebe `EVENT_CANCELLED` | "Evento cancelado" |
| Falha ao gravar | 500 `internal_error`; a transação é desfeita | "Algo deu errado. Tente de novo.", sem "Entrada liberada" |
| Evento de outro organizador | 404 `event_not_found`; nada é marcado | "Evento não encontrado." no lugar da página |
| Sessão com outro papel | 403 `forbidden` | "Acesso restrito a organizadores." no lugar da página |
| Sessão encerrada | 401 | ida para o login, com volta à página de gestão |

**Test File Structure:**

| Test File | Test Type | Target |
|---|---|---|
| `backend/src/test/java/catraca/ticketing/domain/CheckInResultTest.java` | Unit | ordem da R10 |
| `backend/src/test/java/catraca/ticketing/domain/TypedCodeTest.java` | Unit | código digitado |
| `backend/src/test/java/catraca/ticketing/application/CheckInTicketTest.java` | Integration, Postgres real | bloqueio, falha e cancelamento simultâneo |
| `backend/src/test/java/catraca/ticketing/api/CheckInApiTest.java` | Integration, Postgres real | rota, acesso, resultados e tentativas simultâneas |
| `frontend/src/app/features/organizer/check-in.component.spec.ts` | Unit | mensagens, erros e envio |
| `frontend/src/app/features/organizer/manage-event.page.spec.ts` | Modified, Unit | bloco por situação do evento |

Os testes atuais da página de gestão que listam títulos e botões são atualizados para o bloco novo, não removidos.

**Test functions:**

| Test Function | Description | Assertions |
|---|---|---|
| `firstTrueSituationDecides` | combinações de situação do evento, status e marca, e código não encontrado | resultado conforme a ordem da R10 |
| `ignoresCaseAndSurroundingSpaces` | `" k7m2q9xa "` | `K7M2Q9XA` |
| `refusesEmptyAndNonTextCodes` | vazio, espaços, ausente, número | `required` ou `malformed` |
| `marksTicketAndKeepsStatus` | ingresso confirmado | `ADMITTED`; marcado; continua `CONFIRMED` |
| `refusalsMarkNothing` | cada uma das outras situações | linhas de `tickets` iguais às de antes |
| `locksEventBeforeReadingTicket` | leitura observada durante o check-in | a linha do evento já está bloqueada para outra transação |
| `waitsForWhoCancelsTheEvent` | outra transação bloqueia, cancela e estorna enquanto o check-in espera | `EVENT_CANCELLED`; ingresso não marcado |
| `failureToStoreAdmitsNobody` | falha provocada depois do `UPDATE` | erro; ingresso não marcado; nova tentativa dá `ADMITTED` |
| `simultaneousAttemptsAdmitExactlyOne` | 10 ingressos, 2 tentativas simultâneas em cada um | uma `ADMITTED` e uma `ALREADY_USED` por ingresso |
| `otherEventsTicketIsInvalid` | ingresso confirmado de outro evento | `INVALID_TICKET`; ingresso não marcado |
| `unstorableCodeIsInvalid` | código com o caractere nulo | `INVALID_TICKET`, não 500 |
| `restrictedToTheOwner` | outro organizador, participante, visitante e sem CSRF | 404, 403, 401 e 403; ingresso não marcado |
| `foreignEventAnswersNotFoundEvenWithEmptyCode` | evento alheio e código vazio | 404 |
| `codeStaysOutOfTheLog` | um check-in aceito | log sem o código |

**No frontend:** uma mensagem por `result`; campo vazio; erro geral; botão desabilitado durante o envio; resultado anterior some no envio seguinte; 404 e 403 trocam a página inteira; bloco ausente no rascunho; aviso no lugar do campo em evento cancelado.

**Gates:** os mesmos de `./scripts/gates.sh`, sem gate novo.

**Cenários de navegador a exercitar durante a implementação:** comprar e fazer o check-in com o código copiado de "Meus ingressos"; repetir o código; cancelar o evento no banco com a página aberta, tentar de novo e recarregar.

## PRD Traceability

| PRD block | Onde está nesta spec |
|---|---|
| Consumes | seção 1, Input contracts |
| Provides | seção 1, Output contracts |
| Capabilities | seções 2, 3 e 5 |
| Experience | seção 4, Tela |
| Error Handling | seção 7 |
