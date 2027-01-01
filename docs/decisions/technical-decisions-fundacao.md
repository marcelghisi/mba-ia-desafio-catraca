# Technical Decisions — Fundação da Catraca

**Data:** 2026-12-31
**Escopo:** decisões que atravessam as features: stack, lotação sob concorrência, resposta do gateway, cancelamento, testes e portas.
**Regras do brief envolvidas:** R03, R05, R06, R07, R08, R11, R12, R13

**Ambiente dos testes descartáveis:** Docker 29.8.2 (18 CPUs, 8 GB) em macOS arm64, Postgres 18 (`postgres:18-alpine`), Node 24 (`node:24-alpine`), `pg` 8.23.1 e Fastify 5.12.10. Os testes rodaram fora do repositório, e os containers deles já foram removidos.

## TD-01: Stack do produto, da API e do banco

**Context:** a F01 cria a estrutura que todas as outras usam. A interface é de formulários e listas, qualidade visual está fora de escopo e recarregar a página basta. Na wave 4, três ambientes completos rodam ao mesmo tempo em uma máquina com 8 GB para o Docker. O banco é Postgres 18 em todas as opções: as garantias de R07 e R11 se apoiam em bloqueio de linha e de `SKIP LOCKED`. A versão 19 saiu em novembro de 2026 e ainda está na 19.0; a 18 tem suporte até novembro de 2030.

**Options:**

### Option A: Fastify 5 com HTML renderizado no servidor (Eta), Node 24 e TypeScript
- Como funciona: um só processo Node serve as páginas, a API de parceiros e o processamento do gateway. O Node 24 executa TypeScript direto, sem etapa de build. São 2 containers: `web` e `db`.
- A favor: menos peças. O HTML só contém o que o servidor decidiu mostrar, o que facilita provar R13. O Fastify 5 existe desde setembro de 2024 e permite testar rotas sem abrir porta. O Eta escapa HTML por padrão.
- Contra: formulários, cookies e proteção contra CSRF exigem plugins e atenção manual. A execução direta aceita só sintaxe TypeScript apagável (sem `enum`, por exemplo) e não verifica tipos, então o `tsc` precisa estar nos gates.
- Fonte: [Fastify 5.12 — testes](https://fastify.dev/docs/latest/Guides/Testing/), [Node — TypeScript](https://nodejs.org/api/typescript.html), [Eta 4 — configuração](https://eta.js.org/docs/4.x.x/api/configuration), [Postgres — versões](https://www.postgresql.org/support/versioning/)

### Option B: Next.js 16 com App Router
- Como funciona: páginas em React Server Components, ações no servidor e a API em route handlers. O processamento do gateway inicia em `instrumentation.ts`.
- A favor: estrutura conhecida, com muita documentação e exemplos.
- Contra: exige build em cada worktree. As props passadas a componentes de cliente são serializadas no HTML, um caminho fácil para vazar dado de evento alheio e reprovar R13. O `after()` perde o trabalho se o processo cair, então o gateway precisaria de outra peça do mesmo jeito.
- Fonte: [Next.js 16 — Server e Client Components](https://nextjs.org/docs/app/getting-started/server-and-client-components), [background jobs](https://nextjs.org/docs/app/guides/background-jobs), [instrumentation](https://nextjs.org/docs/app/guides/instrumentation)

### Option C: Spring Boot 4 com Thymeleaf e Java 25
- Como funciona: mesma arquitetura da Option A, em Java. Um processo serve as páginas, a API de parceiros e o laço do gateway (`@Scheduled`). Compilação e testes rodam em container Maven, porque a máquina do avaliador não tem JDK. São 2 containers no ar.
- A favor: é a stack que o usuário conhece melhor, junto com Angular. Transação, sessão, papéis, CSRF e migrações já vêm no ecossistema do Spring. O Thymeleaf escapa HTML com `th:text`, e o HTML também é montado no servidor.
- Contra: o primeiro build é lento, e cada ambiente usa mais memória que um processo Node pequeno tende a usar. Um `@Transactional` chamado dentro da própria classe não abre transação, erro silencioso que derrubaria R07.
- Fonte: [Spring Boot — requisitos](https://docs.spring.io/spring-boot/system-requirements.html), [aplicações web](https://docs.spring.io/spring-boot/reference/web/servlet.html), [agendamento](https://docs.spring.io/spring-framework/reference/integration/scheduling.html), [CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html)

### Option D: Spring Boot 4 com interface em Angular 22
- Como funciona: a mesma API em Java e uma SPA em Angular, compilada em container e servida pelo produto.
- A favor: também usa o que o usuário domina, com tela e servidor bem separados.
- Contra: exige uma API interna completa para a tela, além da de parceiros, com autorização em cada rota. Dois builds, e cada feature da wave paralela mexe em dois projetos. A tela rica não conta pontos: design está fora de escopo.
- Fonte: [Angular](https://angular.dev/overview), [Angular — build](https://angular.dev/tools/cli/build)

**Evidence:** os cenários críticos foram executados por HTTP nas opções A e C. A máquina, o banco e o SQL foram os mesmos.

| Cenário | A: Fastify 5 | C: Spring Boot 4.2.1, Java 25 |
|---|---|---|
| Rajada de 30 compras, lotação 5 | 1 de 1 exata | 100 de 100 exatas |
| Compras com edição de lotação simultânea | não testado por HTTP (ver TD-02) | 0 de 100 rodadas acima da lotação |
| `SIGKILL` com 40 pendentes | 40 confirmados | 40 confirmados |
| Evento cancelado com 20 pendentes lentos | 20 continuam cancelados | 20 continuam cancelados |
| `<script>` em um campo | escapado | escapado |
| Primeiro build, com download de imagens e dependências | não medido | 268 s |
| Build após mudar só o código | não há build | 3 s |
| Memória do processo sob teste | não medida | 197 MB, com limite de 512 MB |
| Início da aplicação | não medido | 1,2 s |

As opções B e D não foram testadas.

**Recommendation:** Option C, porque as garantias são comandos SQL que funcionam igual nas stacks testadas, e o que as diferencia é a revisão: o usuário domina Spring e consegue julgar transação e bloqueio nesse código. O custo é o primeiro build lento, que o README deve avisar. Três ambientes na wave 4 cabem nos 8 GB, pelo consumo medido.

**Decision:** Option D — Spring Boot 4 (Java 25) em `backend/` e Angular 22 em `frontend/`, com Postgres 18. O Spring serve o Angular compilado, no mesmo endereço. Cada feature entrega o contrato da API, a API e a tela juntas.

**Revisions:**
- **2027-01-01:** mudou de Option A para Option D, a pedido do usuário, antes de existir código ou spec. Motivo: ele conhece melhor Spring e Angular e nunca usou Thymeleaf; a recomendação da Option C supunha que usasse. Decisão anterior: "Option A — Fastify 5 com HTML renderizado no servidor (Eta), TypeScript em Node 24 e Postgres 18. Escolha do usuário em 2026-12-31, depois de comparar com Spring e com NestJS + React; ele não registrou um motivo. Difere da recomendação."
- **Evidência da mudança:** a Option D foi testada com Spring Boot 4.2.1 e Angular 22.3, em 2 containers, com navegador real e `curl`.

| Cenário | Resultado |
|---|---|
| Login com cookie de sessão; senha errada | entra; 401 |
| Dono abre direto o endereço da gestão, edita e recarrega (R04) | vê os dados, e a edição persiste |
| Outro organizador, participante e visitante no mesmo endereço (R13) | 404, 403 e 401, sem nome nem números do evento |
| `POST` com sessão e sem token CSRF | 403 |
| Comando do passo 15 do Fluxo do avaliador, 20 eventos novos | 5 respostas 202 e 25 respostas 409 em 20 de 20 |
| Acréscimo do Angular ao primeiro build | cerca de 32 s: 30 s de dependências e 2,2 s de compilação |
| Memória do processo sob teste | 198 MB, com limite de 512 MB |

- **Cuidados para a F01:** a autorização é conferida em cada rota da API interna, nunca só na tela. O Spring precisa devolver o `index.html` para os endereços do Angular, senão abrir a página de gestão direto falha. O CSRF usa `csrf.spa()` no Spring e o suporte padrão do Angular, e a API de parceiros fica fora dele. Cada feature tem pasta própria no Angular, para reduzir conflito na wave 4.
- **Fonte:** [Spring Security — CSRF em SPA](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html), [Angular — segurança](https://angular.dev/best-practices/security)

## TD-02: Garantia da lotação sob concorrência (R07 e R03)

**Context:** a mesma garantia serve à vitrine (F03), à API (F04), à edição de lotação (F02) e ao cancelamento (F06). Conferir as vagas e depois inserir, sem proteção, foi o que vendeu 112 ingressos em 100 lugares.

**Options:**

### Option A: bloquear a linha do evento e contar os ingressos
- Como funciona: a transação começa com `SELECT ... FROM events WHERE id = $1 FOR UPDATE`. Só depois, em outro comando, conta pendentes e confirmados e decide. Compra, edição e cancelamento começam pelo mesmo bloqueio.
- A favor: as vagas ocupadas são sempre contadas dos ingressos, como R05 define, sem número duplicado para divergir. A recusa do gateway libera a vaga só mudando o status.
- Contra: as compras do mesmo evento entram em fila. Uma operação nova que esqueça o bloqueio fura a garantia, então ele deve existir em um só lugar do código.
- Fonte: [Postgres 18 — Row-Level Locks](https://www.postgresql.org/docs/18/explicit-locking.html#LOCKING-ROWS)

### Option B: contador de vagas no evento, com atualização condicional
- Como funciona: `UPDATE events SET occupied = occupied + 1 WHERE id = $1 AND occupied < capacity`. Zero linhas alteradas significa esgotado.
- A favor: foi a opção correta mais rápida na rajada, e uma restrição `CHECK` no banco pode reforçar a regra.
- Contra: o contador duplica um dado e precisa ser corrigido em cada recusa e em cada cancelamento. A resposta do gateway passa a tocar ingresso e evento, e a ordem dos bloqueios vira uma regra a manter.
- Fonte: [Postgres 18 — Read Committed](https://www.postgresql.org/docs/18/transaction-iso.html#XACT-READ-COMMITTED)

### Option C: transações `SERIALIZABLE` com nova tentativa
- Como funciona: conta e insere sem bloqueio explícito. O banco aborta as transações que conflitam, e a aplicação tenta de novo.
- A favor: a garantia não depende de lembrar qual linha bloquear.
- Contra: toda operação envolvida precisa usar esse nível e repetir em caso de falha. A rajada gera milhares de repetições.
- Fonte: [Postgres 18 — Serializable](https://www.postgresql.org/docs/18/transaction-iso.html#XACT-SERIALIZABLE)

**Evidence:** `node r07.ts <estratégia>`, 100 rodadas por cenário, cada uma em um evento novo.
- **Rajada:** 30 compras simultâneas, lotação 5.
- **Edição:** 30 compras e 6 mudanças de lotação em ordem embaralhada.
- **Cancelamento:** 60 ingressos pendentes recebendo resposta, 20 compras novas e um cancelamento ao mesmo tempo.

| Estratégia | Rajada: rodadas com exatos 5 e 25 | Edição: rodadas acima da lotação | Edições aceitas / recusadas | Rajada, mediana / máximo | Observação |
|---|---|---|---|---|---|
| Sem proteção (controle) | 0 de 100, até 20 vendidos | 45 de 100 | 371 / 229 | 4 / 46 ms | reproduz o erro da primeira tentativa |
| A: bloqueio de linha | 100 de 100 | 0 | 315 / 285 | 13 / 67 ms | 0 deadlocks; cancelamento em até 5 ms |
| B: contador | 100 de 100 | 0 | 374 / 226 | 9 / 46 ms | 315 deadlocks; cancelamento em até 8 s |
| C: serializable | 100 de 100 | 0 | 381 / 219 | 25 / 68 ms | 3.542 repetições na rajada e 5.267 na edição |

- Os deadlocks de B vêm da ordem usada no teste, ingresso e depois evento, contrária à do cancelamento. Dá para evitar com ordem única; o número mostra o custo de errar.
- O cenário de cancelamento não foi rodado em C.
- Uma primeira versão do cenário de edição em A não aceitou nenhuma edição, porque tudo já estava vendido. Ela foi descartada e refeita com chegadas embaralhadas.

**Recommendation:** Option A, porque cumpre R07 e R03 sem contador para manter, sem repetição e sem deadlock no cancelamento. A diferença de 4 ms para B não importa para eventos pequenos.

**Decision:** Option A — bloquear a linha do evento com `FOR UPDATE` e contar os ingressos. Aprovada pelo usuário em 2026-12-31, conforme a recomendação.

## TD-03: Processamento da resposta do gateway

**Context:** R06 exige responder a compra sem esperar o gateway, que leva até 40 segundos. Se o container cair nesse intervalo, um ingresso não pode ficar pendente e ocupando vaga para sempre. R11 proíbe que uma resposta tardia mude ingresso de evento cancelado.

**Options:**

### Option A: resposta agendada no próprio ingresso e laço de consulta no Postgres
- Como funciona: a transação da compra grava no ingresso quando e qual será a resposta. Um laço no processo web, a cada 250 ms, aplica as vencidas em lotes de 100, com um `UPDATE ... WHERE status = 'pending'` que escolhe as linhas com `FOR UPDATE SKIP LOCKED`. Enquanto o lote vier cheio, repete sem esperar.
- A favor: ingresso e resposta são gravados juntos, então não há como perder um deles. Nenhuma biblioteca nova. A condição sobre `pending` cumpre R11 no próprio comando. Continua correto com mais de um processo.
- Contra: consulta o banco 4 vezes por segundo mesmo sem vendas. O desfecho simulado fica no banco antes da hora, e um gateway real exigiria uma tabela de solicitações.
- Fonte: [Postgres 18 — SKIP LOCKED](https://www.postgresql.org/docs/18/sql-select.html#SQL-FOR-UPDATE-SHARE)

### Option B: fila pg-boss
- Como funciona: a compra publica um job com `startAfter`, e um worker aplica a resposta.
- A favor: fila pronta no próprio Postgres, com repetição e histórico.
- Contra: o intervalo de consulta padrão é 2 s, e o mínimo é 0,5 s, o que consome a folga do cartão 0001. Um job ativo quando o processo cai só volta após a expiração, de 15 minutos por padrão. Traz um schema próprio e mais uma dependência.
- Fonte: [pg-boss 12 — workers](https://github.com/timgit/pg-boss/blob/master/docs/api/workers.md), [jobs](https://github.com/timgit/pg-boss/blob/master/docs/api/jobs.md)

### Option C: temporizador em memória, com varredura na subida
- Como funciona: `setTimeout` por compra. Ao iniciar, o processo procura ingressos pendentes e recria os temporizadores.
- A favor: não consulta o banco em repouso, e o código do caminho normal é simples.
- Contra: são dois caminhos para a mesma regra, e o da varredura só roda depois de uma queda, quando ninguém está olhando. Para recriar o prazo certo, precisa gravar os mesmos dados da Option A.
- Fonte: [Node 24 — timers](https://nodejs.org/docs/latest-v24.x/api/timers.html)

**Evidence:** servidor Fastify real em container, com compras por HTTP.

| Cenário | A: gravado no banco | Só memória (C sem a varredura) |
|---|---|---|
| 100 compras 0001: tempo até confirmar | 2,07 a 4,18 s | 2,06 a 4,00 s |
| `docker compose kill -s KILL` com 40 pendentes (20 com 0001 e 20 com 0003), religado após 2 s | 40 confirmados, o último aos 37,99 s | 40 pendentes para sempre |
| Evento cancelado com 20 pendentes lentos (10 com 0003 e 10 com 0004), conferido após 45 s | 20 continuam cancelados | 20 continuam cancelados |

**Fila acumulada:** a primeira versão do laço aplicava só um lote por ciclo e atrasava as confirmações quando havia fila. O teste foi refeito no servidor em Spring, com 100 compras 0001 e 2.000 respostas vencendo no mesmo intervalo.

| Laço | Sem fila, máximo | Com fila de 2.000, máximo | Compras acima de 5 s |
|---|---|---|---|
| Um lote por ciclo | 4,15 s | 7,22 s | 69 de 100 |
| Repete até esvaziar | 4,15 s | 4,03 s | 0 de 100 |

A resposta HTTP mais lenta, com 100 compras simultâneas no mesmo evento, levou 348 ms. O pg-boss e a varredura da Option C não foram testados.

**Recommendation:** Option A, porque sobreviveu à queda sem dependência nova e com um só caminho de código. Repetir até esvaziar a fila faz parte da decisão. O laço roda no processo web: um container separado não acrescenta garantia neste volume.

**Decision:** Option A — resposta gravada no ingresso e laço no Postgres, repetindo até esvaziar a fila. Aprovada pelo usuário em 2026-12-31, conforme a recomendação.

## TD-04: Conclusão do cancelamento em até 10 segundos

**Context:** R11 dá 10 segundos para estornar confirmados e cancelar pendentes. O cancelamento concorre com compras novas e com respostas do gateway.

**Options:**

### Option A: uma transação só, dentro da requisição
- Como funciona: a transação bloqueia a linha do evento, marca como cancelado e muda todos os ingressos em um `UPDATE`. A página responde com tudo concluído.
- A favor: não existe estado intermediário. Se falhar, nada muda, e o organizador tenta de novo. Compras em espera encontram o evento já cancelado.
- Contra: a requisição espera todos os ingressos, e o tempo cresce com o tamanho do evento.
- Fonte: [Postgres 18 — Transações](https://www.postgresql.org/docs/18/tutorial-transactions.html), [Read Committed](https://www.postgresql.org/docs/18/transaction-iso.html#XACT-READ-COMMITTED)

### Option B: marcar o evento e converter os ingressos em segundo plano
- Como funciona: a requisição só marca o evento. O laço de TD-03 converte os ingressos em seguida.
- A favor: resposta imediata em qualquer tamanho de evento, e mais próximo de um estorno real.
- Contra: por alguns instantes, há evento cancelado com ingresso confirmado. Painel, check-in e API precisam tratar essa janela.
- Fonte: [Postgres 18 — SKIP LOCKED](https://www.postgresql.org/docs/18/sql-select.html#SQL-FOR-UPDATE-SHARE)

### Option C: status calculado na leitura
- Como funciona: só o evento muda. Uma view mostra confirmado como estornado e pendente como cancelado quando o evento está cancelado.
- A favor: efeito instantâneo, sem atualizar ingressos.
- Contra: o status gravado deixa de ser o status real. Uma consulta que não use a view volta a somar estorno como receita, o erro da primeira tentativa.
- Fonte: [Postgres 18 — CREATE VIEW](https://www.postgresql.org/docs/18/sql-createview.html)

**Evidence:** converter 5.000 ingressos levou 11,3 ms no `UPDATE`. No cenário concorrente de TD-02, em 100 rodadas, nenhum evento cancelado ficou com ingresso pendente ou confirmado, e o cancelamento levou no máximo 5 ms. As opções B e C não foram testadas.

**Recommendation:** Option A, porque elimina a janela em que as features poderiam discordar e fica muito abaixo dos 10 segundos.

**Decision:** Option A — uma transação só, dentro da requisição. Aprovada pelo usuário em 2026-12-31, conforme a recomendação.

## TD-05: Gateway simulado e folga do cartão 0001

**Context:** a tabela do brief diz "entre 2 e 5 segundos", e o ingresso com final 0001 precisa aparecer confirmado em até 5 segundos da compra. Um sorteio até 5,0 s estouraria o prazo ao somar gravação e consulta. Os testes não podem esperar 40 segundos a cada caso.

**Options:**

### Option A: módulo interno, com sorteio abaixo do teto
- Como funciona: uma função recebe o final do cartão e devolve desfecho e atraso, gravados conforme TD-03. Rápidos sorteiam de 2,0 a 4,0 s; lentos, de 30 a 38 s. Uma variável definida só no Compose de testes encurta os atrasos. Sem ela, vale a tabela.
- A favor: nenhuma peça nova, folga de cerca de 1 s nos rápidos e de 2 s nos lentos, e prazos ainda dentro da tabela.
- Contra: não exercita uma chamada de rede. Os valores nunca chegam ao fim da faixa do brief.
- Fonte: [Compose — variáveis de ambiente](https://docs.docker.com/compose/how-tos/environment-variables/envvars-precedence/)

### Option B: serviço separado, com chamada HTTP e retorno por webhook
- Como funciona: um container `gateway` recebe a cobrança e chama o produto quando decide.
- A favor: mais parecido com um gateway externo, e prova que o produto lida com retorno assíncrono.
- Contra: se o gateway simulado cair, ele também perde respostas, então precisaria da própria persistência. Exige autenticar o webhook e repetir envios. Um container a mais em cada worktree.
- Fonte: [Compose — services](https://docs.docker.com/reference/compose-file/services/)

**Evidence:** com sorteio de 2,0 a 4,0 s e consulta a cada 250 ms, 100 compras simultâneas confirmaram entre 2,07 e 4,18 s. Os lentos, sorteados de 30 a 38 s, terminaram em até 37,99 s, mesmo com o processo derrubado no meio. A Option B não foi testada.

**Recommendation:** Option A, porque o brief pede um simulador e a persistência já vem de TD-03. O número completo do cartão não é gravado: basta usar o final e descartá-lo.

**Decision:** Option A — módulo interno, com sorteio de 2 a 4 s nos cartões rápidos e de 30 a 38 s nos lentos. Aprovada pelo usuário em 2026-12-31, conforme a recomendação.

## TD-06: Testes, gates e teste de carga

**Context:** `./scripts/gates.sh` precisa passar na `main` e rodar dentro do Docker. Agentes e avaliadores o executam muitas vezes, em até três worktrees ao mesmo tempo. A interface já é exercitada em navegador pelo avaliador, com `playwright-cli`.

**Options:**

### Option A: `node:test` contra Postgres real, com a rajada nos gates
- Como funciona: os gates rodam lint (Biome), tipos (`tsc --noEmit`) e testes em um projeto Compose separado, com banco próprio e atraso curto do gateway. A rajada de 30 compras em 10 eventos novos é um dos testes, por HTTP. O navegador fica na avaliação e no Fluxo do avaliador.
- A favor: o executor de testes já vem no Node e é estável. Rápido, sem imagem de navegador, e não interfere no ambiente que está no ar.
- Contra: uma quebra que só aparece no navegador não é pega pelos gates, só pela avaliação. Menos recursos que o Vitest.
- Fonte: [Node — Test runner](https://nodejs.org/api/test.html), [Biome](https://biomejs.dev/guides/getting-started/)

### Option B: Vitest contra Postgres real, com Playwright nos gates
- Como funciona: igual à A, mais um container com navegador que percorre compra, check-in e cancelamento.
- A favor: pega regressão de tela a cada execução. O Vitest tem melhor filtro e relatório.
- Contra: a imagem do Playwright é pesada para três worktrees, e testes de tela são os mais propensos a falhar sem motivo real.
- Fonte: [Vitest 5](https://vitest.dev/guide/), [Playwright — Docker](https://playwright.dev/docs/docker)

### Option C: Option A com k6 para a carga
- Como funciona: a rajada sai do teste em Node e vira um script k6 em container próprio.
- A favor: ferramenta própria para carga, com métricas prontas.
- Contra: mais uma ferramenta para disparar 30 requisições. Medir vazão não é o objetivo: o que importa é a contagem exata.
- Fonte: [k6 — instalação](https://grafana.com/docs/k6/latest/set-up/install-k6/)

**Evidence:** as 100 rodadas de rajada de TD-02 e a rajada HTTP de TD-03 foram feitas só com Node, sem ferramenta de carga. Sem proteção, o mesmo teste reprovou em 100 de 100 rodadas, então ele detecta o erro. As ferramentas de cada opção não foram comparadas entre si.

**Recommendation:** Option A, porque cobre as regras do servidor e do banco com o mínimo de peças, e a tela já tem um avaliador independente.

**Decision:** Option A adaptada à stack da TD-01 — JUnit contra Postgres real no backend, com a rajada de 30 compras em 10 eventos novos, e Vitest, que já vem no projeto Angular, no frontend. Tudo em container, com banco próprio e gateway acelerado. Lint e compilação dos dois lados também são gates; as ferramentas de lint ficam para a spec da F01.

**Revisions:**
- **2027-01-01:** trocou as ferramentas por causa da mudança na TD-01; a estratégia é a mesma. Com a tela separada, uma quebra entre Angular e API só aparece na avaliação em navegador, então esse passo fica mais importante. Decisão anterior: "Option A — `node:test` contra Postgres real, com lint, tipos e a rajada nos gates. Aprovada pelo usuário em 2026-12-31, conforme a recomendação."
- **Fonte:** [Spring Boot — testes](https://docs.spring.io/spring-boot/reference/testing/index.html), [Angular — testes](https://angular.dev/guide/testing)

## TD-07: Portas do host por worktree

**Context:** o AGENTS.md já fixa que as portas são variáveis com padrão, que o clone principal usa as documentadas e que a worktree usa portas livres. Falta decidir como a worktree escolhe. Só o `web` precisa de porta no host, para produto e API; o banco fica na rede interna do Compose.

**Options:**

### Option A: o `up.sh` pede uma porta livre ao sistema e a reaproveita
- Como funciona: o script compara `git rev-parse --git-dir` com `--git-common-dir`. Se diferem, é worktree: o Node do host obtém uma porta livre, que fica guardada em arquivo ignorado pelo Git. No clone, vale o padrão.
- A favor: o endereço continua o mesmo quando o container reinicia, o que importa nos testes de queda.
- Contra: entre descobrir a porta e o Docker ocupá-la, outro processo pode pegá-la. O script precisa tentar de novo.
- Fonte: [git rev-parse](https://git-scm.com/docs/git-rev-parse), [Compose — interpolação](https://docs.docker.com/compose/how-tos/environment-variables/variable-interpolation/)

### Option B: o Docker escolhe, com porta 0
- Como funciona: na worktree, a variável vale 0, e o `up.sh` lê a porta com `docker compose port`.
- A favor: sem disputa e com menos código.
- Contra: a porta muda quando o container reinicia, e o endereço que o avaliador anotou deixa de funcionar.
- Fonte: [Compose — ports](https://docs.docker.com/reference/compose-file/services/#ports)

### Option C: porta calculada a partir do nome da pasta
- Como funciona: um hash do nome da worktree define a porta em uma faixa reservada.
- A favor: mesma porta sempre, sem guardar nada.
- Contra: duas pastas podem dar a mesma porta, ou uma já ocupada por outro programa, e aí falta uma saída.
- Fonte: [Compose — nome do projeto](https://docs.docker.com/compose/how-tos/project-name/)

**Evidence:** um clone e duas worktrees no ar ao mesmo tempo, com o container derrubado e religado.

| Ambiente | Porta antes | Porta depois de religar |
|---|---|---|
| Clone, porta padrão | 4123 | 4123 |
| Worktree, porta livre pedida ao sistema (A) | 49906 | 49906 |
| Worktree, porta 0 (B) | 55000 | 55001 |

A detecção de worktree acertou nos três. A Option C não foi testada.

**Recommendation:** Option A, porque foi a única testada que evita conflito e mantém o endereço após reiniciar. Porta padrão sugerida para o clone: 4123. No momento da pesquisa, 3002, 8080 e 8443 já estavam em uso nesta máquina.

Cuidado para o fechamento: o Compose tira o nome do projeto do nome da pasta. Um clone limpo em outra pasta com o mesmo nome compartilharia containers e volumes com este, e o `down.sh` de um derrubaria o outro. O clone de teste precisa de nome diferente.

**Decision:** Option A — porta livre pedida pelo `up.sh` e reaproveitada na worktree; porta padrão 4123 no clone. Aprovada pelo usuário em 2027-01-01, conforme a recomendação.

## TD-08: Acesso ao banco e migrações

**Context:** não estava na lista inicial, mas passa nos três critérios: cada feature grava no banco, e a wave 4 pode criar migrações em paralelo. TD-02 e TD-03 dependem de `FOR UPDATE`, `SKIP LOCKED` e transações explícitas.

**Options:**

### Option A: SQL direto com `pg` e migrações com node-pg-migrate
- Como funciona: as consultas são SQL parametrizado, e cada migração é um arquivo com prefixo de data e hora, aplicado na subida.
- A favor: o SQL testado aqui vai para o produto como está. Migrações com nomes diferentes não geram conflito de merge.
- Contra: os tipos dos resultados são declarados à mão. A ferramenta recusa, por padrão, uma migração com data anterior à última aplicada. Depois de um merge da wave paralela, o banco precisa ser recriado com `down.sh` e `up.sh`.
- Fonte: [node-postgres — transações](https://node-postgres.com/features/transactions), [node-pg-migrate](https://salsita.github.io/node-pg-migrate/getting-started)

### Option B: Drizzle ORM com drizzle-kit
- Como funciona: o schema fica em TypeScript, e a ferramenta gera as migrações SQL.
- A favor: consultas com tipos inferidos do schema.
- Contra: o schema e o histórico gerado são compartilhados, com mais conflito na wave paralela. A versão publicada é a 0.45.4, e a documentação já trata da mudança para a 1.0.
- Fonte: [Drizzle — migrações](https://orm.drizzle.team/docs/migrations), [transações](https://orm.drizzle.team/docs/transactions)

**Evidence:** todos os testes deste documento usaram SQL direto com `pg`. As duas ferramentas de migração não foram testadas.

**Recommendation:** Option A, porque as regras críticas são comandos SQL específicos e é melhor lê-los como tal na revisão.

**Decision:** Option A adaptada à stack da TD-01 — SQL direto com `JdbcClient`, dentro dos repositórios, e migrações com Flyway.

**Revisions:**
- **2027-01-01:** trocou as ferramentas por causa da mudança na TD-01; o SQL é o mesmo. Os testes em Spring usaram `JdbcClient` e Flyway. O cuidado com a ordem das migrações continua valendo: depois de cada merge da wave 4, recriar o banco com `down.sh` e `up.sh`. Decisão anterior: "Option A — SQL direto com `pg`, dentro dos repositórios, e migrações com node-pg-migrate. Aprovada pelo usuário em 2027-01-01, conforme a recomendação."
- **Fonte:** [Spring — JdbcClient](https://docs.spring.io/spring-framework/reference/data-access/jdbc/core.html), [Spring Boot — Flyway](https://docs.spring.io/spring-boot/how-to/data-initialization.html)

## TD-09: Organização do código em Domain-Driven Design

**Context:** o usuário adotou a regra `.agents/rules/architecture-ddd.md`, referenciada no `AGENTS.md`, durante esta pesquisa. Ela vale para todas as features, e esta seção registra como convive com as decisões anteriores.

**Options:**

### Option A: DDD, com domínio isolado de framework e banco
- Como funciona: um módulo por contexto, com as camadas `domain`, `application`, `infrastructure` e `api`. O domínio não importa o framework web nem o acesso ao banco; os repositórios têm interface no domínio e implementação na infraestrutura.
- A favor: as regras de R01 a R12 ficam em um lugar, testáveis sem banco. Vitrine e API usam o mesmo caso de uso de compra.
- Contra: mais arquivos e mapeamentos em um produto pequeno. Regras que dependem de concorrência não cabem só no domínio.
- Fonte: `.agents/rules/architecture-ddd.md`, [Domain-Driven Design Reference](https://www.domainlanguage.com/ddd/reference/)

### Option B: módulos por funcionalidade, com a regra junto do SQL
- Como funciona: cada feature tem suas rotas e funções que abrem a transação e executam o SQL.
- A favor: menos código e leitura direta.
- Contra: a regra se espalha entre rotas e consultas, e features diferentes tendem a repeti-la.
- Fonte: [Fastify — plugins](https://fastify.dev/docs/latest/Guides/Getting-Started/)

**Evidence:** não testado; é uma escolha de organização, não de comportamento.

**Recommendation:** Option A, porque a regra já foi adotada no projeto. Três pontos precisam ser respeitados para não perder as garantias testadas:
- **Lotação (TD-02):** o repositório carrega o evento com `FOR UPDATE` e, em comando seguinte, conta as vagas ocupadas. O domínio decide se há vaga, e o caso de uso mantém tudo na mesma transação.
- **Resposta do gateway (TD-03):** a transição "só pendente muda" é regra do domínio. A condição `status = 'pending'` continua no `UPDATE` do repositório, como proteção contra concorrência.
- **Cancelamento (TD-04):** um caso de uso altera evento e ingressos na mesma transação, sem evento de domínio assíncrono, que reabriria a janela descartada na TD-04.

A divisão em contextos e a estrutura de pastas ficam para a spec da F01.

**Decision:** Option A — DDD. Escolha do usuário em 2026-12-31, ao adotar a regra e pedir o registro.

---

## Decisions Summary

| ID | Decisão | Recomendação | Escolha |
|---|---|---|---|
| TD-01 | Stack | C: Spring Boot 4, Thymeleaf, Java 25, Postgres 18 | D: Spring Boot 4, Java 25, Angular 22, Postgres 18 (revisada) |
| TD-02 | Lotação sob concorrência | A: bloqueio da linha do evento e contagem | A |
| TD-03 | Resposta do gateway | A: agendada no ingresso, com laço no Postgres | A |
| TD-04 | Cancelamento | A: uma transação na requisição | A |
| TD-05 | Gateway simulado | A: módulo interno, sorteio de 2 a 4 s e de 30 a 38 s | A |
| TD-06 | Testes e gates | A: `node:test`, Postgres real e rajada nos gates | A, com JUnit e Vitest (revisada) |
| TD-07 | Portas por worktree | A: porta livre, reaproveitada pelo `up.sh` | A, com padrão 4123 |
| TD-08 | Acesso ao banco | A: SQL com `pg` e node-pg-migrate | A, com `JdbcClient` e Flyway (revisada) |
| TD-09 | Organização do código | A: DDD, com o SQL de bloqueio nos repositórios | A |
