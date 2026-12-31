# Fechamento: o que conferir antes de entregar

Marque um item só com evidência desta sessão. Qualquer mudança de código depois da conferência obriga a refazê-la.

## 1. Conferência por script

Na `main` atualizada:

```
python3 .claude/skills/follow-fcworkflow/scripts/status.py --check
```

| Área | Critérios do enunciado que cobre |
|---|---|
| `prd` | 5 features, Provides/Consumes, grafo, waves, cross-feature por dependência, R01 a R13, fora de escopo |
| `contratos` | spec, plano e contrato por feature; todo critério mapeado a item existente |
| `relatorios` | data, commit, ferramenta, modelo, veredito e evidência; aprovação do mais recente; um único commit por relatório |
| `estado` | todas as features `done`, com o caminho do relatório mais recente |
| `paralelo` | PRs mergeados, listados no README e com commits simultâneos |
| `ambiente` | scripts, AGENTS.md, CLAUDE.md e seções do README |

O script confere forma. Se o conteúdo é verdadeiro, quem confere é você: a evidência bate com o item? Os links do README abrem deslogado?

## 2. Fluxo do avaliador em clone limpo

Clone em pasta vazia **a partir do GitHub**, não da cópia local, e siga só o que o README diz. Os comandos exatos estão em `docs/ENUNCIADO.md`, seção "Fluxo do avaliador". Execute os 17 passos na ordem, com navegador para as telas e `curl` para a API, e registre valor esperado e obtido.

Onde costuma falhar:

- **Passo 1:** a subida depende de `.env`, cache ou imagem que só existem na sua máquina. Confira com as portas padrão livres.
- **Passos 5 a 8 e 12 a 14:** os prazos contam a partir da compra. Prepare os comandos antes de começar.
- **Passo 11:** resposta de acesso negado que revela nome ou números do evento; dado presente no HTML ou no JSON, embora invisível na tela.
- **Passo 12:** a resposta do gateway para T5 chega depois do cancelamento.
- **Passo 15:** rode pelo menos 10 vezes, em eventos novos. O enunciado pede duas; uma falha em dez já é reprovação.
- **Passo 17:** container ou porta que sobrevive ao `down.sh`; seed que falha na segunda subida.

Depois, derrube o ambiente do clone.

## 3. README e apresentação

- As cinco seções exigidas estão completas: Como rodar, Endereços, Credenciais, Mapa dos artefatos, Decisões.
- Decisões responde às quatro perguntas: stack e por quê; R07 sob concorrência; resposta assíncrona do gateway; isolamento do avaliador.
- Créditos das skills de terceiros presentes.
- Nenhuma chave real, e-mail pessoal ou caminho da sua máquina no repositório.
- O repositório está público e tudo está na `main`.

## 4. Entrega

Mostre ao usuário a tabela dos 17 passos com o resultado de cada um e a saída do `--check`. O que não foi executado entra como "não verificado". Quem envia a URL na plataforma é o usuário.
