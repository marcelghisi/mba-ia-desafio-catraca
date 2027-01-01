# Spec: Painel e encontros finais

## 1. Technical Overview

**O quê:** o painel do evento na página de gestão, com os seis números da R12, e a prova, com check-in e cancelamento reais, de que as features anteriores funcionam juntas.

**Por quê:** na primeira tentativa do produto, o painel somava estorno como receita. Aqui nenhum número é guardado: todos são calculados a partir dos ingressos, em uma leitura só, com as definições da R12 escritas em um único lugar do domínio.

**Scope**

**Included:**
- Rota de consulta do painel, só para o dono do evento.
- Faixa com os seis números na página de gestão, em qualquer situação do evento, inclusive rascunho.
- Nova busca dos números depois de cada ação do organizador na página: salvar, publicar, cancelar e fazer check-in.
- Disposição final da página de gestão, em duas colunas, como no desenho.
- Testes dos encontros entre compra, API de parceiros, check-in, cancelamento e painel.
- Contrato `api/dashboard.yaml`, com tipos gerados para o Angular.

**Excluded:**
- Atualização em tempo real. Vendas e respostas do gateway aparecem quando a página é recarregada ou depois de uma ação do organizador.
- Lista de ingressos ou de compradores, gráficos, filtros, exportação e botão de atualizar.
- Painel que some vários eventos.
- Mudança nas regras de compra, check-in e cancelamento. Se um encontro falhar, a correção é feita na regra que falhou, e a feature dona dela passa por nova avaliação.

**Input contracts (Consumes):**

| Entrada | Forma |
|---|---|
| Sessão com identificador e papel | `AccountPrincipal`, recebido no controller |
| Contas da seed | `organizador1`, `organizador2` e `participante1` |
| Evento com dono, lotação e situação | agregado `Event`, por `OrganizerEvents.get`, que já confere o dono |
| Página de gestão | `/organizer/events/:id`, `ManageEventPage` |
| Ingressos de todos os canais | tabela `tickets`: `status`, `price_paid_cents` e `checked_in` |
| Vagas disponíveis | `Event.availableSeats`, que já responde zero em evento cancelado |
| Check-in e cancelamento reais | `CheckInTicket`, `CancelEvent` e seus componentes na página de gestão |
| Rotas de parceiros | `/api/partner/**`, sem mudança |

**Output contracts (Provides):** nenhum. Nenhuma feature depende desta.

## 2. Architecture Impact

```mermaid
graph TD
    P["Gestão: /organizer/events/:id"] --> C["DashboardComponent"]
    C --> R["GET /api/internal/organizer/events/{id}/dashboard"]
    R --> SEC["SecurityConfig: papel ORGANIZER, pelo prefixo"]
    SEC --> A["application: EventDashboard"]
    A --> D["domain: Dashboard, TicketGroups, Event, TicketStatus"]
    JG["infrastructure: JdbcTicketGroups"] --> D
    JG --> DB["events e tickets (Postgres 18)"]
```

**Consulta, em uma transação só de leitura com isolamento `REPEATABLE READ`:**
1. Ler o evento e conferir o dono.
2. Ler os ingressos do evento já agrupados por status e check-in, com quantidade e soma do valor pago.
3. O domínio monta os seis números a partir do evento e dos grupos.

As duas leituras enxergam o mesmo instante. Sem isso, um cancelamento entre elas produziria um evento ainda publicado, sem nenhum ingresso e com todas as vagas livres, situação que nunca existiu. A vitrine já usa o mesmo isolamento pelo mesmo motivo. Nada é bloqueado: consultar o painel não atrasa compra, check-in nem cancelamento.

## 3. Technical Decisions

Restrições de `docs/decisions/technical-decisions-fundacao.md`, que não são reabertas aqui: TD-02 (vagas contadas a partir dos ingressos, sem contador), TD-04 (cancelamento em uma transação), TD-06 (testes), TD-08 (`JdbcClient`) e TD-09 (DDD).

| Decision | Chosen Approach | Alternative Considered | Trade-off |
|---|---|---|---|
| De onde vêm os números | calculados a cada consulta, a partir dos ingressos | contadores gravados no evento | cada consulta soma os ingressos do evento; em troca, não há número guardado que possa divergir |
| Onde ficam as definições da R12 | no domínio, sobre grupos por status e check-in | seis somas condicionais no SQL | um tipo a mais; em troca, as regras são testadas sem banco e reutilizam `TicketStatus` e `Event.availableSeats` |
| Rota | própria, `/dashboard` | acrescentar os números à resposta do evento | uma requisição a mais ao abrir a página; em troca, as respostas de editar, publicar e cancelar não mudam, e o painel pode ser buscado sozinho |
| Atualização na tela | buscar de novo depois de cada ação do organizador | só ao recarregar; ou consulta periódica | uma requisição por ação; evita mostrar "cancelado" ao lado da receita antiga. Decidido pelo usuário em 2027-01-01 |

**Premissas, para revisão:**

| # | Premissa | Origem |
|---|---|---|
| 1 | **O painel aparece também em rascunho**, com vagas iguais à lotação e os demais números em zero | desenho "Gestão, rascunho" |
| 2 | **Ordem dos números:** Confirmados, Pendentes, Check-ins, Vagas disponíveis, Receita e Estornados | desenho e brief |
| 3 | **O painel não tem título próprio.** É uma faixa logo abaixo do título da página | desenho |
| 4 | **Duas colunas:** à esquerda, "Editar evento" ou "Dados do evento"; à direita, "Check-in" e, abaixo dele, "Cancelar evento". A spec da F06 deixou essa disposição para quando a página tivesse todas as seções | desenho |
| 5 | **Falha ao buscar os números:** no lugar deles aparece "Algo deu errado. Tente de novo.", o aviso geral do produto, e o resto da página continua funcionando. Números antigos não ficam na tela | padrão do código |
| 6 | **Nenhum índice e nenhuma migração.** O volume por evento é pequeno | porte do produto |
| 7 | **Todo resultado de check-in provoca nova busca**, não só "Entrada liberada": "Ingresso já utilizado" pode indicar uma entrada registrada em outra aba | recomendação técnica |
| 8 | **Gate único,** `./scripts/gates.sh`, que já reúne todos | gates detectados |
| 9 | **Superfícies do contrato:** HTTP API, UI, Worker e E2E | sinais do PRD |

**Cuidados de implementação:**
- **Evento alheio responde 404 sem ler os ingressos.** A resposta não pode depender de nada do evento.
- **Ordem das respostas na tela:** com duas buscas em andamento, vale a última pedida. Uma resposta atrasada não pode trazer de volta os números de antes do cancelamento.
- **Números grandes:** quantidades e valores somados em 64 bits, sempre em centavos inteiros. A soma nunca passa por ponto flutuante.
- **Comprador:** a consulta não lê conta nem e-mail. Ingresso de parceiro e de participante contam igual.

## 4. Component Overview

**Backend**, em `backend/src/main/java/catraca/ticketing/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `domain/Dashboard.java` | New | objeto de valor | os seis números e as definições da R12, a partir do evento e dos grupos |
| `domain/TicketGroups.java` | New | repositório (interface) | grupos de ingressos de um evento: status, check-in, quantidade e soma do valor pago |
| `application/EventDashboard.java` | New | caso de uso | os três passos da seção 2, na mesma transação |
| `infrastructure/JdbcTicketGroups.java` | New | repositório | uma consulta agrupada |
| `api/DashboardController.java` | New | HTTP | rota da seção 5 |

`SecurityConfig` não muda: a rota fica sob `/api/internal/organizer/`, que já exige o papel.

**Contrato e tipos:**

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `api/dashboard.yaml` | New | contrato OpenAPI | rota da seção 5 |
| `frontend/src/app/api/dashboard.api.ts` | New, gerado | tipos | saída do gerador; nunca editado à mão |

**Frontend**, em `frontend/src/`:

| File Path | New/Modified | Purpose | Key Responsibilities |
|---|---|---|---|
| `app/features/organizer/dashboard.component.ts` | New | painel | buscar os números quando aparece e quando a página pede; mostrar números ou aviso de falha |
| `app/features/organizer/manage-event.page.ts` | Modified | `/organizer/events/:id` | incluir o painel, pedir nova busca depois de cada ação e adotar as duas colunas |
| `app/features/organizer/check-in.component.ts` | Modified | check-in | avisar a página quando um resultado chega |
| `styles.css` | Modified | estilo base | faixa do painel e duas colunas, só com as variáveis existentes |

**Documentação:** `README.md` passa a citar o painel em "O que já funciona" e perde o aviso de que ele ainda não existe. `AGENTS.md` atualiza a situação do projeto e registra que número de painel só sai de `Dashboard`.

**Tela**, conforme `docs/design/catraca.pen`, sem cor nem componente novo.

| Situação | Abaixo do título | Coluna da esquerda | Coluna da direita |
|---|---|---|---|
| Rascunho, com "Publicar" no título | painel | "Editar evento" | vazia |
| Publicado | painel | "Editar evento" | "Check-in" e "Cancelar evento" |
| Cancelado | painel | "Dados do evento", só para leitura | "Check-in", com "Evento cancelado" no lugar do campo |

- Cada número tem o rótulo em cima, com 14 px, e o valor embaixo, com 20 px e peso 600. Rótulo e valor são ligados para leitores de tela.
- A receita usa o formato já existente de preço, como `R$ 350,00`.
- **Quando os números são buscados:** ao abrir ou recarregar a página e depois de salvar, publicar, cancelar e receber resultado de check-in. Também quando a página se recarrega por ter descoberto que o evento foi cancelado em outra aba.
- **Enquanto a nova busca não termina,** os números anteriores continuam visíveis; se ela falhar, saem.
- **O que foi digitado e não salvo** não se perde quando o painel é atualizado.
- **Ação recusada** (dado inválido ou falha no envio) não provoca nova busca.

## 5. API Contracts

Valem as regras da F01: prefixo `/api/internal`, formato único de erro e erros comuns `unauthenticated` (401) e `forbidden` (403).

**Endpoint: Consultar o painel do evento**
- **Method:** GET
- **Path:** `/api/internal/organizer/events/{eventId}/dashboard`
- **Authentication:** papel `ORGANIZER`, dono do evento

**Response (200):**

| Field | Type | Description |
|---|---|---|
| `confirmed` | inteiro | ingressos confirmados, com ou sem check-in |
| `pending` | inteiro | ingressos pendentes |
| `checkIns` | inteiro | ingressos confirmados que já passaram pelo check-in |
| `availableSeats` | inteiro | lotação menos pendentes e confirmados; zero em evento cancelado |
| `revenueCents` | inteiro, 64 bits | soma do valor pago pelos confirmados, em centavos |
| `refunded` | inteiro | ingressos estornados, com ou sem check-in |

```json
{
  "confirmed": 3,
  "pending": 0,
  "checkIns": 1,
  "availableSeats": 0,
  "revenueCents": 35000,
  "refunded": 0
}
```

**Ordem das verificações:** sessão (401), papel (403) e evento existente e do próprio organizador (404).

| Code | HTTP Status | Description |
|---|---|---|
| `event_not_found` | 404 | inexistente, de outro organizador ou com identificador mal formado, sem distinção |

```json
{ "error": "event_not_found" }
```

Nenhuma outra rota muda.

## 6. Data Model

Nenhuma tabela, coluna, índice ou restrição nova, e nenhuma migração. A feature só lê.

| Status do ingresso | Confirmados | Pendentes | Check-ins | Ocupa vaga | Receita | Estornados |
|---|---|---|---|---|---|---|
| `PENDING` | | conta | | sim | | |
| `CONFIRMED`, sem check-in | conta | | | sim | soma | |
| `CONFIRMED`, com check-in | conta | | conta | sim | soma | |
| `DECLINED` | | | | não | | |
| `CANCELLED` | | | | não | | |
| `REFUNDED`, com ou sem check-in | | | | não | | conta |

O ingresso estornado mantém `checked_in` e o valor pago, como registro. Por isso Check-ins e Receita olham primeiro o status: é a diferença entre o painel certo e o da primeira tentativa.

## 7. Error Handling and Testing Strategy

**Error handling:**

| Situação | Backend | Tela |
|---|---|---|
| Evento alheio, inexistente ou com identificador mal formado | 404 `event_not_found` | "Evento não encontrado.", sem painel |
| Participante | 403 `forbidden` | "Acesso restrito a organizadores.", sem painel |
| Visitante ou sessão encerrada | 401 `unauthenticated` | ida para o login |
| Falha ao buscar os números | 500 `internal_error` | "Algo deu errado. Tente de novo." no lugar dos números; o resto da página funciona |
| Ação gravada, mas a nova busca falha | a ação vale | o resultado da ação continua visível, com o mesmo aviso no painel |
| Cancelamento durante a consulta | os números são os de antes ou os de depois, nunca uma mistura | idem |

**Test File Structure:**

| Test File | Test Type | Target |
|---|---|---|
| `backend/src/test/java/catraca/ticketing/domain/DashboardTest.java` | New, Unit | definições da R12 |
| `backend/src/test/java/catraca/ticketing/application/EventDashboardTest.java` | New, Integration, Postgres real | leitura de um único instante |
| `backend/src/test/java/catraca/ticketing/api/DashboardApiTest.java` | New, Integration, Postgres real | rota, acesso e encontros com ações reais |
| `backend/src/test/java/catraca/ticketing/api/PartnerBurstTest.java` | Modified, Integration, Postgres real | painel depois da rajada |
| `backend/src/test/java/catraca/support/StoredTicket.java` | Modified, apoio | aceitar o valor pago |
| `frontend/src/app/features/organizer/dashboard.component.spec.ts` | New, Unit | números, falha e ordem das respostas |
| `frontend/src/app/features/organizer/manage-event.page.spec.ts` | Modified, Unit | painel por situação e nova busca depois de cada ação |
| `frontend/src/app/features/organizer/check-in.component.spec.ts` | Modified, Unit | aviso de resultado |

Os testes de tela existentes passam a responder também à busca do painel. Os que conferem a ordem das seções ou leem todos os dados da página são ajustados à nova disposição; nenhum é removido.

**Test functions:**

| Test Function | Description | Assertions |
|---|---|---|
| `countsEachTicketByItsStatus` | todos os status, com e sem check-in, e valores diferentes | tabela da seção 6, coluna a coluna |
| `eventWithoutTicketsHasOnlyFreeSeats` | nenhum grupo | vagas iguais à lotação; o resto em zero |
| `refundedTicketIsNeitherRevenueNorCheckIn` | estornado com check-in | receita e check-ins em zero; estornados em um |
| `cancelledEventHasNoSeats` | evento cancelado | vagas em zero |
| `neverMixesBeforeAndAfterCancellation` | consultas repetidas durante o cancelamento, em 10 eventos novos | cada resposta é igual à de antes ou à de depois |
| `dashboardIsOnlyForTheOwner` | outro organizador, participante, visitante e identificador inválido | 404, 403, 401 e 404; corpo só com o erro |
| `bothChannelsAddUpWithThePriceOfEachPurchase` | vitrine e API a R$ 100,00 e API a R$ 150,00, lotação 3 | 3, 0, 0, 0, 35000, 0 |
| `pendingHoldsSeatAndDeclinedGivesItBack` | compra recusada, antes e depois da resposta | pendente ocupa vaga e não é receita; recusado não conta |
| `editingChangesSeatsButNotRevenue` | lotação e preço maiores | vagas sobem na mesma quantidade; receita igual |
| `realCheckInCountsOnce` | mesmo código duas vezes | check-ins em um; confirmados e receita iguais |
| `realCancellationClearsTheDashboard` | confirmado com check-in, confirmado e pendente | tudo em zero, menos estornados, em dois |
| `partnerSeesCheckInAndCancellation` | ingressos da API | `checkedIn` verdadeiro; depois, `refunded` e `cancelled`; fora da listagem; compra com 404 |
| `thirtySimultaneousPartnerPurchasesSellExactlyFive` | rajada existente | também: painel com 5 confirmados e nenhuma vaga |

**Testes da tela:** os seis números em rascunho, publicado e cancelado; nova busca depois de salvar, publicar, cancelar e receber resultado de check-in; nenhuma depois de ação recusada; resposta atrasada descartada; falha mostra o aviso e tira os números; texto digitado continua no formulário; nenhum pedido de painel quando o evento não é encontrado ou o acesso é restrito.

**Gates:** os mesmos de `./scripts/gates.sh`, sem gate novo.

**Cenários de navegador a exercitar durante a implementação:** os passos 4 a 15 do Fluxo do avaliador, na ordem, em ambiente recém-criado.

## PRD Traceability

| PRD block | Onde está nesta spec |
|---|---|
| Consumes | seção 1, Input contracts |
| Capabilities | seções 2, 3, 5 e 6 |
| Experience | seção 4, Tela |
