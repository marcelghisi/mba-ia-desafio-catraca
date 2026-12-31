# Etapas: preparação, revisão e pontos humanos

Leia só a seção da etapa atual. A hipótese inicial de features e waves está em `docs/plano-de-entrega.md`; depois da etapa 1, quem vale é o PRD.

## 1. PRD

```
/prd-writer Produto: Catraca. O brief completo está em docs/ENUNCIADO.md, seção "Comportamento esperado: o brief", e é a fonte da verdade: não acrescente funcionalidade nem mude regra, mensagem ou contrato da API. Requisitos do PRD: seção "Requisitos", item 1. Hipótese de features e waves para discutir comigo: docs/plano-de-entrega.md. Salve em docs/PRD.md e docs/prd_progress.json.
```

**Revisão**
- `python3 .claude/skills/follow-fcworkflow/scripts/status.py --check prd` passa.
- Cada mensagem da R10, rótulo de status e código de erro da API está escrito exatamente como no brief.
- Os encontros que derrubaram a primeira tentativa têm critério próprio: evento cancelado × check-in, estorno × receita, pico de vendas × lotação, resposta tardia do gateway × cancelamento.
- Cada passo de 1 a 17 do Fluxo do avaliador é coberto por algum critério. Aponte os que não são.
- As features da wave paralela mexem em arquivos diferentes na maior parte. Se todas mudam o mesmo módulo, o conflito custa mais que o paralelismo.
- Fora de escopo inclui os itens do enunciado.

**Ponto humano.** Divisão em features, ordem das waves e qual delas roda em paralelo.

Commit na `main` depois da aprovação.

## 2. Decisões técnicas

```
/research Decisões que atravessam as features da Catraca, com base em docs/PRD.md e docs/ENUNCIADO.md. Slug: fundacao. Em aberto: (1) stack do produto, da API e do banco, tudo em Docker; (2) como garantir R07 com compras simultâneas e com edição de lotação ao mesmo tempo; (3) como processar a resposta do gateway sem prender a requisição, sem perdê-la se o processo reiniciar e sem alterar ingresso de evento cancelado; (4) como o cancelamento conclui em até 10 segundos; (5) gateway simulado com atraso configurável só nos testes; (6) testes, gates e teste de carga; (7) portas do host distintas por worktree, com valores fixos no modo padrão. Antes de recomendar (2) e (3), rode um teste descartável fora do repositório.
```

**Revisão**
- (2) mostra o teste com 30 compras simultâneas repetido, e não só a teoria.
- (3) responde o que acontece se o container cair entre a compra e a resposta do gateway.
- Nenhuma opção exige algo além de Docker, Git e Node LTS na máquina do avaliador.

**Ponto humano.** Todas as escolhas. As respostas de (1), (2) e (3) vão para a seção Decisões do README.

## 3. Especificação da wave

`/spec-writer F01` para uma feature, com entrevista. `/spec-writer wave N` para a wave paralela: esse modo aceita sozinho as recomendações, então a revisão abaixo substitui a entrevista.

**Revisão**
- `status.py --check contratos` passa.
- O contrato pode ser verificado por quem nunca viu o código: comandos, respostas HTTP e telas, sem nome de função interna.
- Os itens usam o cartão e os prazos do brief, não atalhos de teste.
- Na wave paralela, compare as specs entre si: mesma entidade, mesmo nome de coluna, mesma rota. Migrações e arquivos compartilhados que duas features alteram estão citados nas duas specs.
- A feature da fundação entrega `scripts/up.sh`, `scripts/down.sh`, `scripts/gates.sh`, a seed e o gateway simulado, e o contrato dela verifica clone limpo, segunda subida e derrubada.

Commit e push na `main` antes da etapa 4: as worktrees partem de lá.

## 4. Implementação da wave

**Uma feature.** Crie a branch `feat/<pasta-da-feature>` a partir da `main` e rode `/implement-and-evaluate F01` numa sessão nova. O avaliador roda em subagente de contexto vazio.

**Wave paralela.**

```
/implement-and-evaluate-tmux wave N
```

Antes: `main` igual a `origin/main`, Docker de pé e memória para um ambiente por feature. O usuário acompanha com `tmux attach -t <sessão>`; `Ctrl+b` e um número trocam de janela. Nos primeiros minutos, confirme que nenhuma janela parou num pedido de permissão ou de confiança na pasta.

**Revisão**
- `check_report.py` passa em cada relatório, e a evidência é da execução avaliada.
- Abra um relatório por wave e refaça à mão dois itens, de preferência os cross-feature.
- Todo relatório está em um único commit, inclusive os que reprovaram.
- Nenhum teste foi apagado ou desligado para o gate passar.

**Se um time parar:** leia o diário `orchestration-*.md`. `stuck` significa que o mesmo item reprovou duas vezes: a causa costuma estar na spec ou no contrato, não no código.

## 5. Integração da wave

1. Mostre ao usuário os PRs, o veredito de cada um e os arquivos em comum. Peça o aval.
2. Antes do primeiro merge da wave paralela, confira a simultaneidade: `status.py --check paralelo`. Neste ponto ele ainda acusa PR não mergeado e fora do README; o que não pode aparecer é "só começou depois".
3. Merge com `gh pr merge <n> --merge`. Se o próximo PR conflitar, `/fix-runner` na branch dele e nova avaliação antes do merge.
4. Na `main` atualizada: `./scripts/down.sh`, `./scripts/up.sh`, `./scripts/gates.sh` e os passos do Fluxo do avaliador que as features integradas já permitem.
5. Registre os links dos PRs da wave paralela no README.

Regressão achada na `main` volta como correção em branch própria, com nova avaliação da feature afetada.

## 6. Fechamento

Siga `references/criterios.md` na ordem.
