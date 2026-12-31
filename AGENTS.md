# Catraca — guia dos agentes

Venda de ingressos para eventos pequenos. O brief, com as regras R01 a R13 e o contrato fixo da API de parceiros, está em `docs/ENUNCIADO.md` e vence qualquer outro documento.

**Situação:** ainda não há código de produto. Os comandos abaixo são o contrato que a primeira feature precisa entregar; até lá, os scripts não existem.

## Comandos

| Comando | O que faz |
|---|---|
| `./scripts/up.sh` | sobe tudo a partir de um clone limpo, com a seed, e imprime os endereços |
| `./scripts/down.sh` | derruba tudo que a subida iniciou, inclusive volumes |
| `./scripts/gates.sh` | roda todos os gates, testes automatizados incluídos |
| `python3 .claude/skills/follow-fcworkflow/scripts/status.py` | mostra a etapa atual e o próximo comando |

## Regras do ambiente

- Tudo roda em Docker. Na máquina só se pode contar com Docker, Git e Node LTS.
- Não fixe `name:` nem `container_name` no compose. O nome do projeto vem da pasta, e é isso que isola as worktrees.
- As portas do host são variáveis com valor padrão. Em worktree, o `up.sh` escolhe portas livres; no clone principal, usa sempre as documentadas no README.
- O gateway simulado é o modo padrão e segue a tabela de cartões do brief. O atraso só é configurável para testes.
- `.claude/` e `docs/` ficam fora do contexto de build, do lint e dos testes do produto.
- A interface é exercitada em navegador de verdade; `playwright-cli` serve para isso.
- Nenhuma chave real no repositório. As credenciais da seed são fictícias e ficam no README.

## Regras do trabalho

- Leia a spec, o plano e o contrato da feature antes de codar, e as decisões em `docs/decisions/`.
- Quem implementou não avalia. A avaliação roda em sessão ou subagente novo.
- Relatório de avaliação commitado não muda nunca. Veredito novo é arquivo novo.
- Regra que envolve lotação, status de ingresso ou acesso é garantida no servidor e no banco, não na tela.
- Textos de interface, mensagens de check-in e códigos de erro são os do brief, letra por letra.
- Não apague nem desligue teste para um gate passar.
- PR entra na `main` por merge commit, com aval do usuário. Sem squash e sem rebase.
- Documentos em português; código e identificadores em inglês.

## Mapa dos artefatos

| Artefato | Caminho |
|---|---|
| Enunciado e brief | `docs/ENUNCIADO.md` |
| Plano de entrega | `docs/plano-de-entrega.md` |
| PRD | `docs/PRD.md` |
| Arquivo de estado | `docs/prd_progress.json` |
| Decisões técnicas | `docs/decisions/` |
| Feature: spec, plano e contrato | `docs/F<ID>-<slug>/{spec,plan,contract}.md` |
| Feature: relatórios de avaliação | `docs/F<ID>-<slug>/eval-report-<data>.md` |
| Feature: diário da orquestração | `docs/F<ID>-<slug>/orchestration-<data>.md` |
| Skills | `.claude/skills/` |

## Fluxo

`/prd-writer` → `/research` → por wave: `/spec-writer` → `/implement-and-evaluate` (uma feature) ou `/implement-and-evaluate-tmux` (wave paralela) → PRs e merge. Em dúvida, `/follow-fcworkflow`.
