# Catraca: do brief ao produto em modo agente

MVP de venda de ingressos para eventos pequenos, construído por agentes a partir de um brief de uma página. Desafio do MBA em Engenharia de Software com IA da Full Cycle ([enunciado](docs/ENUNCIADO.md)).

As sete features do [PRD](docs/PRD.md) estão prontas, avaliadas contra os próprios contratos e integradas na `main`.

## Como rodar

Pré-requisitos: Docker com Compose e Git. Em uma worktree, também Node LTS, usado só para achar uma porta livre.

| Ação | Comando |
|---|---|
| Subir, com a seed | `./scripts/up.sh` |
| Derrubar, inclusive os dados | `./scripts/down.sh` |
| Repetir a seed com o produto no ar | `./scripts/seed.sh` |
| Gates e testes | `./scripts/gates.sh` |

A primeira subida baixa imagens e dependências e leva alguns minutos; as seguintes levam segundos. Nenhuma variável de ambiente nem chave de pagamento é necessária.

## Endereços

| O quê | Endereço |
|---|---|
| Produto (`$WEB`) | `http://localhost:4123` |
| API de parceiros (`$API`) | `http://localhost:4123`, sob `/api/partner` |

Se a porta 4123 estiver ocupada, libere-a ou escolha outra: `WEB_PORT=4200 ./scripts/up.sh`. Em uma worktree, o `up.sh` escolhe uma porta livre e a reutiliza nas próximas subidas. O endereço que vale é sempre o que o comando imprime.

## Credenciais

Todas fictícias, só para uso local. Quem cria é a seed.

| Conta | E-mail | Senha |
|---|---|---|
| Organizador A | `organizador1@example.com` | `organizador1` |
| Organizador B | `organizador2@example.com` | `organizador2` |
| Participante da seed | `participante1@example.com` | `participante1` |

Chave de parceiro (`$KEY`): `parceiro1`, enviada no cabeçalho `X-Api-Key`.

## O que o produto faz

- **Vitrine**, em `/`: eventos publicados com data, local, preço e vagas disponíveis, sem login.
- **Área de organizador**, em `/organizer`: cada organizador vê, cria, edita e publica só os próprios eventos. Cada evento tem uma página de gestão em `/organizer/events/<id>`.
- **Cancelamento**, na página de gestão do evento publicado: um clique encerra a venda, estorna os ingressos confirmados e cancela os pendentes, tudo de uma vez. Não há confirmação antes nem volta depois.
- **Compra**, a partir da vitrine: o participante informa o cartão em `/events/<id>/purchase` e recebe na hora um ingresso pendente, com código. O visitante entra antes e volta para a mesma página.
- **Meus ingressos**, em `/tickets`: evento, status e código de cada ingresso da pessoa. Recarregue a página para ver a resposta do gateway.
- **API de parceiros**, em `/api/partner`: lista os eventos à venda, vende ingressos sobre as mesmas vagas da vitrine e consulta o ingresso de qualquer canal.
- **Check-in**, na página de gestão de um evento publicado: o organizador informa o código do ingresso e vê na hora se a entrada foi liberada. Cada ingresso entra uma única vez.
- **Painel**, no alto da página de gestão, em qualquer situação do evento: Confirmados, Pendentes, Check-ins, Vagas disponíveis, Receita e Estornados. Os números mudam depois de cada ação do organizador na página; para ver vendas e respostas do gateway, recarregue-a.

A página de gestão tem duas colunas e se reorganiza em janelas estreitas. O produto é para navegador de computador; não há versão para celular.

A seed não cria eventos: entre como organizador e use "Criar evento". Datas e horas são sempre as de São Paulo.

### API de parceiros

Toda chamada leva a chave de parceiro; sem ela, a resposta é 401. Não há login nem token CSRF. O contrato completo está em [api/partner.yaml](api/partner.yaml).

```bash
API=http://localhost:4123   # ou o endereço que o up.sh imprimiu
KEY=parceiro1

# Eventos à venda, com preço e vagas
curl -s -H "X-Api-Key: $KEY" "$API/api/partner/events"

# Compra de um ingresso: $EVENT é o id de um evento da listagem
curl -s -X POST "$API/api/partner/events/$EVENT/purchases" \
  -H "X-Api-Key: $KEY" -H "Content-Type: application/json" \
  -d '{"buyerEmail":"ana@example.com","cardNumber":"4000000000000001"}'

# Consulta de um ingresso: $TICKET é o ticketId da compra
curl -s -H "X-Api-Key: $KEY" "$API/api/partner/tickets/$TICKET"
```

O ingresso vendido por parceiro guarda só o e-mail do comprador e não aparece em "Meus ingressos", mesmo que o e-mail seja o de uma conta.

### Cartões do gateway simulado

Qualquer número com 16 dígitos serve; o que decide a resposta é o final. Nenhuma configuração é necessária.

| Final | Exemplo | Resposta | Prazo |
|---|---|---|---|
| 0001 | `4000000000000001` | confirmado | 2 a 5 s |
| 0002 | `4000000000000002` | recusado | 2 a 5 s |
| 0003 | `4000000000000003` | confirmado | 30 a 40 s |
| 0004 | `4000000000000004` | recusado | 30 a 40 s |
| qualquer outro | `4000000000000009` | recusado | 2 a 5 s |

## Além do mínimo do brief

- **Painel atualizado depois de cada ação.** O brief aceita só recarregar a página. Aqui, salvar, publicar, cancelar ou fazer check-in já traz os números novos, para a tela nunca mostrar "cancelado" ao lado da receita antiga.
- **Painel de um único instante.** Evento e ingressos são lidos na mesma transação: uma consulta durante o cancelamento mostra o antes ou o depois, nunca uma mistura.
- **Disputas provadas nos gates.** Além das 30 compras simultâneas pela API: compras divididas entre vitrine e API, redução de lotação durante as compras, compras e respostas do gateway durante o cancelamento e dois check-ins do mesmo ingresso ao mesmo tempo.
- **Contrato da API conferido por máquina.** Os testes do backend validam as respostas contra os arquivos de `api/`, e os tipos do Angular são gerados deles.
- **Ambiente por worktree.** Cada worktree sobe com portas, banco e containers próprios, sem configuração.
- **Conferência da entrega por script.** `python3 .claude/skills/follow-fcworkflow/scripts/status.py` mostra a etapa do projeto e, com `--check`, confere PRD, contratos, relatórios, arquivo de estado, PRs paralelos e ambiente. É opcional e pede Python 3 e `gh` na máquina.

## Mapa dos artefatos

| Artefato | Onde |
|---|---|
| PRD | `docs/PRD.md` |
| Features: spec, plano, contrato e relatórios | `docs/F<ID>-<slug>/` |
| Arquivo de estado | `docs/prd_progress.json` |
| Decisões técnicas | `docs/decisions/` |
| Backend, frontend e contratos das APIs interna e de parceiros | `backend/`, `frontend/` e `api/` |
| Guia dos agentes | [AGENTS.md](AGENTS.md) |
| Plano de entrega | [docs/plano-de-entrega.md](docs/plano-de-entrega.md) |
| Skills | [.claude/skills](.claude/skills) |
| PRs da wave paralela | [#8, F04 API de parceiros](https://github.com/marcelghisi/mba-ia-desafio-catraca/pull/8), [#9, F05 Check-in](https://github.com/marcelghisi/mba-ia-desafio-catraca/pull/9), [#10, F06 Cancelamento](https://github.com/marcelghisi/mba-ia-desafio-catraca/pull/10) |

## Decisões

- **Stack:** Spring Boot 4 (Java 25), Angular 22 e Postgres 18. É a combinação que o autor domina, o que permite julgar na revisão as transações e os bloqueios de que a lotação depende. O Spring serve o Angular compilado, então o produto são dois containers, `web` e `db`, em um único endereço. As alternativas e os testes estão na TD-01 de [technical-decisions-fundacao.md](docs/decisions/technical-decisions-fundacao.md).
- **Lotação sob concorrência (R07):** toda compra passa por um único caso de uso, que bloqueia a linha do evento no Postgres (`SELECT ... FOR UPDATE`) e só depois, em outro comando, conta os ingressos pendentes e confirmados. As compras do mesmo evento entram em fila, então duas nunca veem a mesma vaga livre. A edição da lotação começa pelo mesmo bloqueio. Não há contador de vagas para divergir dos ingressos. Os gates repetem, em 10 eventos novos, 30 compras simultâneas para 5 vagas, e também compras disputando com reduções de lotação. Detalhes na TD-02.
- **Resposta assíncrona do gateway (R06 e R08):** a compra responde sem esperar. O ingresso pendente é gravado junto com a resposta que o gateway dará e o momento dela, e um laço a cada 250 ms aplica as que venceram, só em ingressos ainda pendentes. Se o processo cair, nada se perde: ao voltar, o laço continua de onde parou. O número do cartão não é gravado. Só os gates aceleram os prazos, com `GATEWAY_SPEEDUP` em `compose.gates.yaml`. Detalhes nas TD-03 e TD-05.
- **Painel (R12):** nenhum número é guardado. Os seis são calculados a partir dos ingressos, com as definições do brief em um único lugar do domínio, que olha primeiro o status. Por isso um ingresso estornado, mesmo com check-in e valor pago registrados, não entra em Receita nem em Check-ins.
- **Avaliação isolada da implementação:** quem implementa não avalia. Cada feature é implementada por um agente e avaliada por outro, em subagente novo e de contexto vazio, que recebe a pasta da feature e exercita cada item do contrato no produto no ar, por HTTP, navegador e banco. Correção também é seguida de avaliação por um agente novo. Cada avaliação gera um relatório com data, commit, ferramenta, modelo, veredito e evidência de cada item; um script confere se ele está completo, e ele é commitado uma única vez, inclusive quando reprova. Foi o que aconteceu na F01: o primeiro relatório reprovou um item da seed, a correção entrou e o segundo aprovou tudo. As features da wave paralela foram avaliadas em suas branches e de novo depois de integradas.

## Créditos

- **Fluxo de PRD, spec, implementação e avaliação** (`prd-writer`, `spec-writer`, `implement-feature`, `evaluator`, `fix-runner`, `implement-and-evaluate`, `implement-and-evaluate-tmux`): material do curso, de [devfullcycle/mba-ia-videomax-harness-scaffold](https://github.com/devfullcycle/mba-ia-videomax-harness-scaffold/tree/d77b9c95b1b2f1c4a06d9fd0f209b23079112ccc), que não declara licença. Adaptado aqui: critérios com ID, um critério cross-feature por dependência, relatório preso ao commit e commitado uma única vez, ambiente em Docker por worktree e agentes com checagem de permissão ligada.
- **`research`:** reescrita a partir da skill de mesmo nome usada em um desafio anterior do curso.
- **`evaluator/scripts/check_report.py`:** código próprio, inspirado na ideia de conferir provas por script das skills do [Tech Leads Club](https://github.com/tech-leads-club/agent-skills) (código MIT, conteúdo CC-BY-4.0).
- **`follow-fcworkflow`:** própria, escrita para este desafio.
