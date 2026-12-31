# Catraca: do brief ao produto em modo agente

MVP de venda de ingressos para eventos pequenos, construído por agentes a partir de um brief de uma página. Desafio do MBA em Engenharia de Software com IA da Full Cycle ([enunciado](docs/ENUNCIADO.md)).

> **Em construção.** O repositório tem, por enquanto, o enunciado, o plano e as skills dos agentes. O produto ainda não existe, e os trechos marcados como PENDENTE são preenchidos conforme as features entram na `main`.

## Como rodar

Pré-requisitos: Docker e Git.

| Ação | Comando |
|---|---|
| Subir, com a seed | `./scripts/up.sh` (PENDENTE) |
| Derrubar | `./scripts/down.sh` (PENDENTE) |
| Gates e testes | `./scripts/gates.sh` (PENDENTE) |

## Endereços

PENDENTE: produto (`$WEB`) e API de parceiros (`$API`).

## Credenciais

PENDENTE: organizador A, organizador B, participante da seed e chave de parceiro. Todas fictícias, só para uso local.

## Mapa dos artefatos

| Artefato | Onde |
|---|---|
| PRD | `docs/PRD.md` (PENDENTE) |
| Features: spec, plano, contrato e relatórios | `docs/F<ID>-<slug>/` (PENDENTE) |
| Arquivo de estado | `docs/prd_progress.json` (PENDENTE) |
| Decisões técnicas | `docs/decisions/` (PENDENTE) |
| Guia dos agentes | [AGENTS.md](AGENTS.md) |
| Plano de entrega | [docs/plano-de-entrega.md](docs/plano-de-entrega.md) |
| Skills | [.claude/skills](.claude/skills) |
| PRs da wave paralela | PENDENTE |

## Decisões

PENDENTE: stack e por quê, garantia da lotação sob concorrência, resposta assíncrona do gateway e isolamento da avaliação.

## Créditos

- **Fluxo de PRD, spec, implementação e avaliação** (`prd-writer`, `spec-writer`, `implement-feature`, `evaluator`, `fix-runner`, `implement-and-evaluate`, `implement-and-evaluate-tmux`): material do curso, de [devfullcycle/mba-ia-videomax-harness-scaffold](https://github.com/devfullcycle/mba-ia-videomax-harness-scaffold/tree/d77b9c95b1b2f1c4a06d9fd0f209b23079112ccc), que não declara licença. Adaptado aqui: critérios com ID, um critério cross-feature por dependência, relatório preso ao commit e commitado uma única vez, ambiente em Docker por worktree e agentes com checagem de permissão ligada.
- **`research`:** reescrita a partir da skill de mesmo nome usada em um desafio anterior do curso.
- **`evaluator/scripts/check_report.py`:** código próprio, inspirado na ideia de conferir provas por script das skills do [Tech Leads Club](https://github.com/tech-leads-club/agent-skills) (código MIT, conteúdo CC-BY-4.0).
- **`follow-fcworkflow`:** própria, escrita para este desafio.
