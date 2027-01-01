# Implementation Plan: Check-in

**Prerequisites:**
- Docker com Compose e Git no host; Node LTS no host para escolher a porta em worktree e gerar os tipos da API.
- Em container, a stack já em uso: Java 25, Spring Boot 4.2, Angular 22 e Postgres 18.
- Leitura da spec, do contrato, de `docs/decisions/technical-decisions-fundacao.md` e das regras em `.agents/rules/`.
- Nenhuma variável de ambiente nova.

Cada passo segue a regra de TDD do projeto: uma fatia por vez, com o teste falhando antes do código. Todo passo termina com os gates passando.

### Stage 1: Check-in no backend

**1. Contrato da API** - Escrever o contrato OpenAPI da rota de check-in, em arquivo próprio, e gerar os tipos do frontend.

**2. Regra do check-in** - Modelar o código digitado e a decisão entre as cinco situações, na ordem do brief, sem dependência de framework.

**3. Operação de check-in** - Entregar o caso de uso que bloqueia o evento, confere o dono, busca o ingresso sem depender de quem o comprou e o marca uma única vez, inclusive com tentativas simultâneas.

**4. Rota do organizador** - Expor a operação para o dono do evento, com os resultados e os erros da spec.

### Stage 2: Tela

**5. Bloco de check-in** - Criar o componente com o campo, o envio e as mensagens do brief, e a variação para evento cancelado.

**6. Página de gestão** - Incluir o bloco abaixo das seções atuais, conforme a situação do evento, no ponto único indicado na spec e sem mudar o layout geral.

### Stage 3: Documentação

**7. README e guia dos agentes** - Descrever o check-in e orientar as próximas features sobre o ponto único que marca ingresso, em trechos curtos, porque a wave inteira edita esses arquivos.
