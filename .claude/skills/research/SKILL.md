---
name: research
description: "Pesquisa opções técnicas e gera um documento de decisões com alternativas, trade-offs e recomendação, para o usuário escolher. Use antes das specs, quando uma escolha técnica atravessa features ou é cara de desfazer: stack, concorrência, processamento assíncrono, testes. Gatilhos: 'quais as opções para...', 'pesquise como fazer...', 'decisões técnicas de...', 'compare alternativas'."
disable-model-invocation: true
---

# Research

Entrega um documento em `docs/decisions/technical-decisions-<slug>.md`. A skill recomenda; quem decide é o usuário. As specs tratam as decisões tomadas como restrição.

## Entrada

Texto livre com o tema e, se houver, as decisões em aberto. Sem tema, pergunte uma vez o que pesquisar.

## Passos

1. **Leia o contexto:** `docs/ENUNCIADO.md`, `docs/PRD.md`, `AGENTS.md`, os documentos em `docs/decisions/` e o código que existir. Uma decisão já tomada não é reaberta: cite-a.
2. **Liste as decisões.** Entra na lista só o que passa nos três testes:
   - há pelo menos duas opções razoáveis;
   - a escolha muda o código de mais de uma feature, ou é cara de desfazer;
   - nem o enunciado nem o PRD já a respondem.

   Nome de arquivo, formato de código e detalhe de uma feature só ficam para a spec.
3. **Pesquise cada opção na documentação oficial**, na versão que seria usada, e registre o link. Não recomende de memória uma API ou uma garantia de concorrência.
4. **Teste o que for afirmação de comportamento.** "Aguenta 30 compras simultâneas" e "o job sobrevive a um reinício" são afirmações que um teste descartável confirma em minutos. Faça-o fora do repositório, encerre o que ele iniciou e registre comando e resultado.
5. **Escreva o documento** no formato abaixo, com todas as decisões em `_[pending]_`.
6. **Percorra as decisões com o usuário**, uma por vez, recomendação primeiro. Registre em `**Decision:**` a opção escolhida e o motivo dado por ele.

## Formato

```markdown
# Technical Decisions — <título>

**Data:** <AAAA-MM-DD>
**Escopo:** <uma frase>
**Regras do brief envolvidas:** <R07, R08, …>

## TD-01: <decisão>

**Context:** por que decidir agora e o que depende disso.

**Options:**

### Option A: <nome>
- Como funciona: <1 a 3 frases concretas neste projeto>
- A favor: …
- Contra: …
- Fonte: <link da documentação oficial, com versão>

### Option B: <nome>
…

**Evidence:** <teste descartável: comando e resultado; ou "não testado" e por quê>

**Recommendation:** Option <X>, porque <motivo ligado ao projeto>.

**Decision:** _[pending]_

---

## Decisions Summary

| ID | Decisão | Recomendação | Escolha |
|---|---|---|---|
```

Os rótulos ficam em inglês porque o `status.py` do workflow lê `## TD-NN` e `**Decision:**`; o conteúdo é em português.

## Regras

- De 2 a 4 opções reais por decisão. Opção que ninguém escolheria não conta.
- Toda opção tem pelo menos um ponto contra, inclusive a recomendada.
- Respeite as restrições do enunciado: a máquina do avaliador tem só Docker, Git e Node LTS, e nada pode exigir chave real.
- Prefira a opção com menos peças que ainda cumpre a regra.
- Não altere código, PRD nem spec. Se a pesquisa mostrar um erro no PRD, diga qual.
- Mudança em decisão já tomada: não apague a anterior. Acrescente `**Revisions:**` com data, o que mudou e o motivo.

## Ao terminar

Informe o caminho do documento, as decisões tomadas e as que continuam pendentes. Não comece a spec.
