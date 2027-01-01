# Implementation Plan: Compra e gateway

**Prerequisites:**
- Docker com Compose e Git no host; Node LTS no host só para escolher porta em worktree.
- Em container, a stack já em uso: Java 25, Spring Boot 4.2, Angular 22 e Postgres 18.
- Leitura da spec, do contrato, de `docs/decisions/technical-decisions-fundacao.md` e das regras em `.agents/rules/`.
- `GATEWAY_SPEEDUP`, definida só no ambiente dos gates; o produto não precisa de variável nova.

Cada passo segue a regra de TDD do projeto: uma fatia por vez, com o teste falhando antes do código. Todo passo termina com os gates passando.

### Stage 1: Compra no backend

**1. Contrato da API** - Escrever o contrato OpenAPI das rotas desta feature e gerar os tipos do frontend.

**2. Domínio do ingresso** - Modelar o ingresso, seu código, o cartão e a venda de uma vaga do evento, sem dependência de framework.

**3. Gateway simulado** - Entregar a tabela de respostas e prazos do brief, com a aceleração disponível apenas no ambiente dos gates.

**4. Operação de compra** - Criar a tabela de ingressos e a operação que bloqueia o evento, conta as vagas e grava o ingresso com a resposta agendada, sem depender do canal. A contagem real substitui a provisória na vitrine e na edição de lotação.

**5. Rotas do participante** - Expor a compra e a lista dos próprios ingressos, restritas ao participante e na ordem de verificações da spec.

### Stage 2: Resposta do gateway e concorrência

**6. Laço de respostas** - Aplicar as respostas vencidas somente a ingressos pendentes, até esvaziar a fila, e continuar de onde parou depois de uma queda.

**7. Prova da lotação** - Levar aos gates as rajadas de compras e a disputa entre compras e redução de lotação, sempre em eventos novos.

### Stage 3: Telas

**8. Ação de compra na vitrine** - Oferecer a compra ou o aviso de esgotado conforme as vagas e o papel de quem está logado, e acrescentar o link de ingressos ao topo.

**9. Página de compra** - Entregar a compra com os dados do evento, as mensagens da spec e a ida para a lista de ingressos ao concluir, com o login no meio do caminho para o visitante.

**10. Meus ingressos** - Entregar a lista dos ingressos do participante com os rótulos do brief.

### Stage 4: Documentação

**11. README e guia dos agentes** - Descrever a compra, registrar como a lotação e a resposta assíncrona foram resolvidas e orientar as próximas features sobre o ponto único de compra.
