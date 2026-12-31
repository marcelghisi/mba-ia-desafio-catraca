---
name: follow-fcworkflow
description: "Guia do desafio Full Cycle Catraca: do brief ao produto em modo agente. Detecta a etapa e a wave atuais, diz o próximo comando, revisa o artefato recém-gerado e para quando a decisão é humana. Use quando o usuário perguntar 'qual o próximo passo', 'onde parei', 'continua o desafio', 'posso avançar?', 'posso fazer o merge?', 'está pronto para entregar?', ou pedir PRD, waves, contrato, avaliação, wave paralela ou o fluxo do avaliador. Use também logo depois de cada /prd-writer, /research, /spec-writer, /implement-and-evaluate e /implement-and-evaluate-tmux."
---

# Follow FC Workflow — Catraca

O usuário conduz; você mantém a ordem, revisa cada artefato e devolve as decisões que são dele. O enunciado (`docs/ENUNCIADO.md`) vence qualquer skill em caso de conflito. Responda no idioma do usuário.

## Ciclo de cada invocação

1. **Detecte o estado**, da raiz do repositório: `python3 .claude/skills/follow-fcworkflow/scripts/status.py`. O script só lê. Confie nele mais do que na memória da conversa.
2. **Revise o artefato mais recente**, se uma etapa acabou de terminar, com a seção dela em `references/etapas.md`. Aponte problemas com arquivo e linha.
3. **Resolva os bloqueios** antes de sugerir o próximo comando.
4. **Entregue o painel e pare.**

   ```
   📍 Etapa <N/6 — nome>, wave <N>   (evidência: <saída do script>)
   ✅ Revisão: <o que está bom / o que mudar; omita se não houve etapa nova>
   ⛔ Bloqueios: <omita se não houver>
   ➡️ Próximo passo: <comando exato para copiar>
   🙋 O que vão te perguntar: <decisões humanas dessa etapa>
   ```

## Etapas

As etapas 1 e 2 acontecem uma vez. As etapas 3 a 5 se repetem para cada wave, na ordem do PRD.

| # | Etapa | Comando | Sai quando |
|---|---|---|---|
| 1 | PRD | `/prd-writer` | `status.py --check prd` passa e o usuário aprovou a divisão em features |
| 2 | Decisões técnicas | `/research` | nenhuma decisão pendente em `docs/decisions/` |
| 3 | Especificação da wave | `/spec-writer F01` ou `/spec-writer wave N` | spec, plano e contrato na `main`, com `--check contratos` passando |
| 4 | Implementação da wave | uma feature: `/implement-and-evaluate F01`; duas ou mais: `/implement-and-evaluate-tmux wave N` | cada feature com relatório `clean` e PR aberto |
| 5 | Integração da wave | (você conduz) | PRs mergeados com aval do usuário e `main` conferida |
| 6 | Fechamento | (você conduz) | `status.py --check` passa e o Fluxo do avaliador passa em clone limpo |

Especifique uma wave por vez: a spec da seguinte lê o código que a anterior deixou.

## Quem faz o quê

- **Usuário:** responde às entrevistas, escolhe as opções técnicas, aprova merges.
- **Agente implementador:** `implement-feature` e `fix-runner`.
- **Agente avaliador:** `evaluator`, sempre em sessão ou subagente novo. Nunca avalie no contexto que implementou ou corrigiu.
- **Você, nesta skill:** detecta, revisa, conduz integração e fechamento. Não escreva à mão PRD, spec, contrato, relatório ou arquivo de estado para fazer uma conferência passar.

## Quando parar e perguntar

- Divisão em features, waves e qualquer interpretação do brief que o texto não resolve.
- Cada decisão de `docs/decisions/`.
- Merge de PR.
- Feature em `stuck`, `exhausted` ou `pr-blocked`: mostre o que reprovou e a causa provável antes de gastar outro ciclo.
- Mudança no PRD ou em contrato depois de avaliado: diga quais features precisam de nova avaliação.

## Regras que não se negociam

- Quem implementou não avalia.
- Relatório commitado não muda nunca, nem para corrigir digitação. Veredito novo é arquivo novo.
- Merge com merge commit, sem squash nem rebase: o commit avaliado precisa continuar na `main`.
- O contrato não é afrouxado para o item passar. Se o contrato está errado, a correção vem do PRD, com o usuário.
- A wave paralela roda ao mesmo tempo de verdade. Datas de commit nunca são ajustadas.
- A lotação (R07) é provada por rajadas repetidas em eventos novos, nunca por uma execução só.
- O atraso configurável do gateway serve aos testes. O modo padrão segue a lista do enunciado.
- Só diga que algo passou se rodou o comando nesta sessão. Senão, "não verificado".
- Se um passo de 1 a 17 do Fluxo do avaliador falha, a entrega está incompleta, digam o que disserem os relatórios.
