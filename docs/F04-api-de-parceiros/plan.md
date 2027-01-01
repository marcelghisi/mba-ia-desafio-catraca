# Implementation Plan: API de parceiros

**Prerequisites:**
- Docker com Compose e Git no host; Node LTS no host para escolher porta em worktree e gerar os tipos da API.
- Em container, a stack já em uso: Java 25, Spring Boot 4.2, Angular 22 e Postgres 18. Nenhuma dependência nova.
- Leitura da spec, do contrato, de `docs/ENUNCIADO.md` (seção "API de parceiros"), de `docs/decisions/technical-decisions-fundacao.md` e das regras em `.agents/rules/`.
- Nenhuma variável de ambiente nova. A chave de parceiro já vem da seed.

Cada passo segue a regra de TDD do projeto: uma fatia por vez, com o teste falhando antes do código. Todo passo termina com os gates passando.

### Stage 1: Acesso e listagem

**1. Contrato da API** - Escrever o contrato OpenAPI das três rotas, letra por letra conforme o brief, e gerar os tipos que o gate exige.

**2. Chave de parceiro** - Exigir a chave em tudo sob o endereço da API de parceiros, sem sessão nem CSRF, e manter o acesso da interface como está.

**3. Listagem de eventos** - Expor os eventos à venda com preço e vagas, a partir da mesma consulta da vitrine.

### Stage 2: Compra e consulta

**4. Comprador sem conta** - Permitir ingresso identificado só pelo e-mail do comprador, com a garantia no banco e a mesma regra de e-mail do cadastro.

**5. Compra pela API** - Expor a compra sobre a operação que já existe, com os erros do brief na ordem do brief.

**6. Consulta de ingresso** - Expor o estado de um ingresso de qualquer canal, com os valores de status do brief.

### Stage 3: Prova entre canais e documentação

**7. Prova da lotação** - Levar aos gates as rajadas pela API e as divididas entre API e vitrine, sempre em eventos novos.

**8. README e guia dos agentes** - Documentar as três chamadas, retirar o aviso de pendência das rotas e orientar as próximas features sobre a chave e o comprador sem conta, com edições pequenas por causa da wave paralela.
