# Catraca — guia dos agentes

Venda de ingressos para eventos pequenos. O brief, com as regras R01 a R13 e o contrato fixo da API de parceiros, está em `docs/ENUNCIADO.md` e vence qualquer outro documento.

**Situação:** a F01 entregou o ambiente, os gates, as contas e o acesso por papel; a F02, os eventos e a vitrine; a F03, a compra, o gateway simulado e "Meus ingressos"; a F04, a API de parceiros; a F05, o check-in; a F06, o cancelamento; a F07, o painel e os testes dos encontros entre elas. O andamento de cada uma está em `docs/prd_progress.json`.

## Comandos


| Comando                                                      | O que faz                                                                 |
| ------------------------------------------------------------ | ------------------------------------------------------------------------- |
| `./scripts/up.sh`                                            | sobe tudo a partir de um clone limpo, com a seed, e imprime os endereços |
| `./scripts/down.sh`                                          | derruba tudo que a subida iniciou, inclusive volumes                      |
| `./scripts/seed.sh`                                          | repete a seed com o produto no ar, sem alterar o que já existe            |
| `./scripts/gates.sh`                                         | roda todos os gates, testes automatizados incluídos                      |
| `npm ci --prefix tools/api-types && npm run generate --prefix tools/api-types` | gera os tipos do Angular depois de mudar um arquivo de `api/` |
| `python3 .claude/skills/follow-fcworkflow/scripts/status.py` | mostra a etapa atual e o próximo comando                                 |

## Regras do ambiente

- Tudo roda em Docker. Na máquina só se pode contar com Docker, Git e Node LTS.
- Não fixe `name:` nem `container_name` no compose. O nome do projeto vem da pasta, e é isso que isola as worktrees.
- As portas do host são variáveis com valor padrão. Em worktree, o `up.sh` escolhe portas livres; no clone principal, usa sempre as documentadas no README.
- O gateway simulado é o modo padrão e segue a tabela de cartões do brief. O atraso só é configurável para testes.
- `.claude/` e `docs/` ficam fora do contexto de build, do lint e dos testes do produto.
- A interface é exercitada em navegador de verdade; `playwright-cli` serve para isso.
- Nenhuma chave real no repositório. As credenciais da seed são fictícias e ficam no README.

## Estrutura do código

- `backend/src/main/java/catraca/<contexto>/{domain,application,infrastructure,api}`: contextos `accounts` e `ticketing`. O `ArchitectureTest` confere as dependências.
- `catraca/platform`: segurança, erros e entrega do Angular. `catraca/shared`: validação em Java puro, que o domínio pode usar.
- Rota de organizador fica sob `/api/internal/organizer/`, que já exige o papel. Qualquer outra rota restrita, como as de participante, precisa de regra própria em `SecurityConfig`, porque o padrão é público. A exceção é `/api/partner/**`, que tem cadeia própria em `PartnerSecurityConfig`: tudo ali exige a chave, sem sessão nem CSRF, e nada muda em `SecurityConfig`. Quem está na sessão chega ao controller com `@AuthenticationPrincipal AccountPrincipal`.
- Operação sobre um evento começa por `Events.findForUpdate`, confere o dono e só depois, em outro comando, consulta `OccupiedSeats` (TD-02), que conta os ingressos pendentes e confirmados.
- Toda compra, de qualquer canal, passa por `PurchaseTicket`, que recebe comprador, evento e cartão e não conhece HTTP nem sessão. Ninguém mais inclui linha em `tickets`. Cada canal traduz `InvalidFields`, `EventNotAvailable` e `SoldOut` para a própria resposta. `Buyer` tem a conta ou, em venda de parceiro, só o e-mail, nunca os dois, e `ck_tickets_buyer` garante isso no banco: quem preparar ingresso direto em `tickets` informa um deles. Todo ingresso é lido pelo mapeador único de `JdbcTickets`.
- `CancelEvent` cancela o evento e, na mesma transação, muda os ingressos dele em um só `UPDATE`, com os status definidos em `TicketStatus.afterEventCancellation`. **Ordem dos bloqueios: sempre o evento e, depois, os ingressos.** Quem bloqueia um ingresso antes do evento abre caminho para deadlock com o cancelamento.
- A resposta do gateway nasce gravada no ingresso e é aplicada por `ApplyGatewayAnswers`, só em ingresso `PENDING`. Quem mudar o status de um ingresso por outro motivo não precisa avisar o laço. `GATEWAY_SPEEDUP` existe só em `compose.gates.yaml`; o produto roda sempre nos prazos do brief.
- Só `CheckInTicket` marca `tickets.checked_in`. Ele bloqueia o evento antes de ler o ingresso, nunca muda o status e não lê o comprador. O código vale como entrada: não vai para o log.
- Número de painel só sai de `Dashboard`, no domínio, que define o que cada um conta a partir dos grupos de `TicketGroups`. Nenhum é guardado nem somado em SQL por status. `EventDashboard` lê evento e ingressos em uma transação `REPEATABLE READ`, sem bloquear nada. Na tela, toda ação que muda o evento ou os ingressos pede os números de novo.
- "Agora" vem do `Clock` injetado, e toda data de evento é lida e mostrada no horário de São Paulo.
- Tarefa agendada vai em configuração com `@ConditionalOnWebApplication`, para não rodar no `seed.sh`.
- `api/*.yaml` é escrito antes do código. Os testes do backend conferem as respostas contra ele, e os tipos do Angular saem dele; `frontend/src/app/api/` nunca é editado à mão.
- `frontend/src/app/features/<feature>/`: uma pasta por feature e rotas em `app.routes.ts`. Página restrita usa `organizerGuard` ou `participantGuard`, seguida da mesma rota com o aviso de `RestrictedComponent`. O estilo base está em `styles.css`.
- Migração: `backend/src/main/resources/db/migration/VAAAAMMDDHHMM__descricao.sql`.

## Regras do trabalho

- Leia a spec, o plano e o contrato da feature antes de codar, e as decisões em `docs/decisions/`.
- Quem implementou não avalia. A avaliação roda em sessão ou subagente novo.
- Relatório de avaliação commitado não muda nunca. Veredito novo é arquivo novo.
- Regra que envolve lotação, status de ingresso ou acesso é garantida no servidor e no banco, não na tela.
- Textos de interface, mensagens de check-in e códigos de erro são os do brief, letra por letra.
- Não apague nem desligue teste para um gate passar.
- PR entra na `main` por merge commit, com aval do usuário. Sem squash e sem rebase.
- Documentos em português; código e identificadores em inglês.

## Regras de layout

O desenho aprovado está em `docs/design/catraca.pen`; cores e medidas em texto, na seção "Estilo base" de `docs/F01-base-contas-e-acesso/spec.md`.

- **Não crie nada além do pedido:** nem tela, nem funcionalidade, nem campo, nem botão. As telas do produto são as do desenho, mais a de endereço não encontrado. Se parecer que falta algo, não implemente: registre a dúvida no relatório e deixe a decisão para o usuário.
- A tela tem só o que o enunciado, o PRD ou a spec pedem. Sem busca, filtro, paginação, "esqueci a senha", janela de confirmação, menu lateral ou imagem decorativa.
- Visual claro e simples, com uma única cor de ação. Não crie cor, fonte ou componente novo se o estilo base já resolve.
- Rótulos de status, mensagens de check-in e "Ingressos esgotados" são os do brief, letra por letra.
- A vitrine é pública e é a página inicial. Comprar, "Meus ingressos" e a área de organizador exigem login.
- Nenhuma fonte, imagem ou script é carregado de fora: o produto funciona sem internet depois de construído.
- Não precisa de versão mobile nem de atualização em tempo real; recarregar a página basta.
- Todo campo tem rótulo, e o erro aparece junto do campo.
- Aparência não é critério de aceite e não vira item de contrato. O desenho nunca vence o enunciado.
- Não altere o `.pen` durante a implementação de uma feature.

## Precedência entre regras

- O enunciado vence sempre.
- Nas camadas, vale a regra de DDD (`.agents/rules/architecture-ddd.md`): a infraestrutura depende do domínio, nunca o contrário. Isso prevalece sobre a frase oposta em "Architecture principles".
- As rotas da API de parceiros não são versionadas: o contrato do enunciado é fixo.
- Os agentes das skills do fluxo fazem commit e push na branch da feature e abrem o PR. Push e merge na `main`, só com aval do usuário.

## Mapa dos artefatos


| Artefato                                                | Caminho                                     |
| ------------------------------------------------------- | ------------------------------------------- |
| Enunciado e brief                                       | `docs/ENUNCIADO.md`                         |
| Plano de entrega                                        | `docs/plano-de-entrega.md`                  |
| PRD                                                     | `docs/PRD.md`                               |
| Arquivo de estado                                       | `docs/prd_progress.json`                    |
| Decisões técnicas                                     | `docs/decisions/`                           |
| Desenho das telas (Pencil); o enunciado vence o desenho | `docs/design/catraca.pen`                   |
| Feature: spec, plano e contrato                         | `docs/F<ID>-<slug>/{spec,plan,contract}.md` |
| Feature: relatórios de avaliação                     | `docs/F<ID>-<slug>/eval-report-<data>.md`   |
| Feature: diário da orquestração                      | `docs/F<ID>-<slug>/orchestration-<data>.md` |
| Contratos das APIs interna e de parceiros               | `api/`                                      |
| Backend e frontend                                      | `backend/` e `frontend/`                    |
| Skills                                                  | `.claude/skills/`                           |

## Fluxo

`/prd-writer` → `/research` → por wave: `/spec-writer` → `/implement-and-evaluate` (uma feature) ou `/implement-and-evaluate-tmux` (wave paralela) → PRs e merge. Em dúvida, `/follow-fcworkflow`.

<!-- isys:begin fragment/architecture/architecture-ddd@v1 -->

<!-- Managed by the Isys Catalog plugin from Fragment/architecture/architecture-ddd@v1. Change it in the GitOps catalog, not here. -->

## Project rules

Read and follow every rule file below before you change code; they are part of these instructions.

- [Architecture — Domain-Driven Design (DDD)](.agents/rules/architecture-ddd.md)

<!-- isys:end fragment/architecture/architecture-ddd -->

<!-- isys:begin fragment/architecture/architecture-principles@v1 -->

<!-- Managed by the Isys Catalog plugin from Fragment/architecture/architecture-principles@v1. Change it in the GitOps catalog, not here. -->

## Architecture principles

Objectives: maintainability, scalability, testability, observability, security.

- **Respect existing architectural boundaries**; do not bypass established layers; no circular dependencies.
- Dependency direction: **Domain → Application → Infrastructure**. Infrastructure must NOT depend on Domain.
- **API design**: explicit contracts; version external APIs; keep backward compatibility whenever possible.
- **Error handling**: fail fast; log meaningful information; return actionable errors.
- **Observability**: provide logging and metrics (and tracing when applicable).
- Security requirements take precedence over convenience.

<!-- isys:end fragment/architecture/architecture-principles -->

<!-- isys:begin fragment/practices/rules-tdd@v1 -->

<!-- Managed by the Isys Catalog plugin from Fragment/practices/rules-tdd@v1. Change it in the GitOps catalog, not here. -->

## Project rules

Read and follow every rule file below before you change code; they are part of these instructions.

- [TDD discipline (RED -> GREEN -> slice)](.agents/rules/rules-tdd.md)

<!-- isys:end fragment/practices/rules-tdd -->

<!-- isys:begin fragment/conduct/quality-gate@v1 -->

<!-- Managed by the Isys Catalog plugin from Fragment/conduct/quality-gate@v1. Change it in the GitOps catalog, not here. -->

## Quality gate (before declaring the change complete)

> **Run it, don't claim it.** The build and tests MUST be ACTUALLY executed and GREEN — not asserted.
> Never use `-DskipTests`, `-Dmaven.test.skip`, `--no-verify`, or deleting/commenting tests to make a
> build pass; **test sources MUST compile** too. The only exception is building the product image, because
> the tests run in `./scripts/gates.sh`. Do not mark a task `[x]` on code you did not compile and run.
> The review re-runs `./scripts/gates.sh` and **blocks the change on any failure**. Everything runs in
> Docker: do not require Maven on the host.

1. Code compiles (main AND test sources).
2. Unit tests pass.
3. `./scripts/gates.sh` passes — executed, green, no skip flags.
4. Business requirements have test or implementation evidence.
5. Security requirements have test or implementation evidence.
6. No secrets are hardcoded.
7. No JPA entity is exposed by a REST endpoint; controllers contain no business rules.

<!-- isys:end fragment/conduct/quality-gate -->
