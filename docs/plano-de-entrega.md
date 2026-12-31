# Plano de entrega

Como sair do brief (`ENUNCIADO.md`) e chegar à entrega. As features abaixo são hipótese de partida: depois de `/prd-writer`, vale o PRD.

## Hipótese de features e waves

| Wave | Feature | Regras principais | Depende de |
|---|---|---|---|
| 1 | F01 Base, contas e acesso: scripts, seed, login, papéis | R13 | — |
| 2 | F02 Eventos e vitrine: criar, editar, publicar, listar | R01, R02, R03, R04, R05 | F01 |
| 3 | F03 Compra e gateway: vaga, status, "Meus ingressos" | R05, R06, R07, R08, R09 | F01, F02 |
| **4, em paralelo** | F04 API de parceiros | R02, R06, R07 | F02, F03 |
| **4, em paralelo** | F05 Check-in | R10, R13 | F01, F02, F03 |
| **4, em paralelo** | F06 Cancelamento | R11 | F01, F02, F03 |
| 5 | F07 Painel | R12 | F01, F02, F03, F04, F05, F06 |

**Por que a wave 4 é a paralela:** as três features dependem só do que já está pronto e mexem em áreas diferentes. O ponto de contato entre F05 e F06 é a página de gestão do evento, onde um conflito de merge é provável e pequeno.

**Encontros dentro da wave paralela.** Check-in de evento cancelado (F05 × F06) e compra pela API em evento cancelado (F04 × F06) não podem ser verificados enquanto as três correm separadas. Há duas saídas, a decidir no PRD: a F03 já entrega o estado "cancelado" do evento, que as três consomem; ou esses critérios ficam na F07, que consome as três.

## Etapas

| Etapa | Comando | Quem decide |
|---|---|---|
| 1. PRD | `/prd-writer` | você: features e waves |
| 2. Decisões técnicas | `/research` | você: cada escolha |
| 3. Specs da wave | `/spec-writer` | você: revisão |
| 4. Implementação e avaliação | `/implement-and-evaluate` ou `/implement-and-evaluate-tmux` | agentes; você só se travar |
| 5. Integração | PRs | você: merge |
| 6. Fechamento | `/follow-fcworkflow` | você: entrega |

As etapas 3 a 5 se repetem por wave. Os prompts prontos estão em `.claude/skills/follow-fcworkflow/references/etapas.md`.

## Riscos

| Risco | Como tratamos |
|---|---|
| Vender além da lotação (R07) | pesquisa com teste antes da spec; rajada de 30 compras repetida pelo menos 10 vezes |
| Gateway responde depois do cancelamento (R11) | critério cross-feature próprio e cartão 0003 no contrato |
| Resposta do gateway perdida se o processo reiniciar | decisão técnica da etapa 2 |
| Editar a lotação durante um pico de vendas (R03 × R07) | mesma garantia da compra, com teste simultâneo |
| Receita calculada com o preço atual do evento | preço gravado no ingresso, no momento da compra |
| Worktrees disputando portas ou containers | um projeto Docker Compose por worktree e portas próprias |
| Agente aprovar o próprio trabalho | avaliador em contexto separado e `check_report.py` |
| Relatório ou estado que não bate com a realidade | `status.py --check` no fechamento |

## Pronto quando

1. `status.py --check` passa na `main`.
2. Os 17 passos executáveis do Fluxo do avaliador passam em um clone limpo do GitHub.
3. O README tem as cinco seções exigidas, sem pendência.
