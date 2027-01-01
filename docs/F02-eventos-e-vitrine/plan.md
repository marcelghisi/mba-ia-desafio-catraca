# Implementation Plan: Eventos e vitrine

**Prerequisites:**
- Docker com Compose e Git no host; Node LTS no host só para escolher porta em worktree.
- Em container, a stack da F01: Java 25, Spring Boot 4.2, Angular 22 e Postgres 18.
- Leitura da spec, do contrato, de `docs/decisions/technical-decisions-fundacao.md` e das regras em `.agents/rules/`.
- Nenhuma variável de ambiente nova.

Cada passo segue a regra de TDD do projeto: uma fatia por vez, com o teste falhando antes do código. Todo passo termina com os gates passando.

### Stage 1: Evento no backend

**1. Contrato da API** - Escrever o contrato OpenAPI das rotas desta feature, gerar os tipos do frontend e fazer os testes do backend conferirem cada resposta contra o arquivo da rota.

**2. Domínio do evento** - Modelar o evento, suas situações, a validação dos dados e a conta de vagas, sem dependência de framework. A recusa de lotação menor que as vagas ocupadas já entra completa.

**3. Criação e consulta** - Criar a tabela, o repositório e os casos de uso de criar, listar e consultar os eventos do organizador da sessão. Evento alheio responde como inexistente.

**4. Edição e publicação** - Entregar as duas operações com o bloqueio da linha do evento, a conferência do dono e a recusa em evento cancelado, na ordem de verificações da spec.

**5. Vitrine** - Entregar a consulta pública dos eventos à venda com as vagas disponíveis, sem revelar dados do organizador.

### Stage 2: Telas

**6. Área de organizador** - Trocar a página provisória pela lista de eventos, ajustar o topo e estender a guarda de acesso a todos os endereços da área.

**7. Criar evento** - Entregar a página de criação com as mensagens da spec junto de cada campo e a ida para a gestão ao concluir.

**8. Página de gestão** - Entregar edição e publicação no endereço próprio do evento, a versão só para leitura do evento cancelado e o aviso de evento não encontrado.

**9. Vitrine na página inicial** - Substituir a página inicial provisória pela vitrine, aberta a visitante, com data e preço no formato da spec.

### Stage 3: Documentação

**10. README e guia dos agentes** - Atualizar a situação do projeto e o que já existe, mantendo como pendente o que depende de outras features.
