# Catraca

## 1. Executive Summary

A Catraca vende ingressos para eventos pequenos: shows em bar, workshops e meetups. O organizador cria o evento, define lotação e preço, publica, faz o check-in na porta e acompanha os números em uma única página de gestão. O participante compra pela vitrine e encontra o código do ingresso em "Meus ingressos". Parceiros externos vendem os mesmos ingressos por uma API de contrato fixo.

O valor central é a confiança nos números e nas regras, em qualquer canal. A lotação nunca é ultrapassada, um evento cancelado não deixa ninguém entrar e a receita conta só o que está confirmado. Vitrine e API de parceiros disputam as mesmas vagas e alimentam o mesmo painel.

Toda compra é de um ingresso. Ela nasce pendente, já ocupa vaga e é respondida na hora, sem esperar o gateway de pagamento. Quando o gateway responde, o ingresso fica confirmado ou recusado, e a recusa devolve a vaga. Se o organizador cancela o evento, os confirmados são estornados e os pendentes cancelados em até 10 segundos, e nenhuma resposta tardia do gateway desfaz isso.

O brief em `docs/ENUNCIADO.md` é a fonte da verdade e vence este documento. Os textos em **negrito** citados como mensagem, rótulo ou código de erro são literais do brief. Onde este PRD só descreve o sentido de uma mensagem, o texto exato é livre.

## 2. Problem and Opportunity

### The Problem

**Venda acima da lotação**
- Na primeira tentativa, em um pico de vendas, um show de 100 lugares vendeu 112 ingressos.
- São 12 pessoas com ingresso válido e sem lugar.
- O erro só aparece com compras simultâneas, então passa despercebido em testes feitos uma compra por vez.

**Evento cancelado que continua funcionando**
- Na primeira tentativa, um evento cancelado continuava deixando gente entrar.
- Uma resposta do gateway que chega até 40 segundos depois da compra pode confirmar um ingresso de evento já cancelado.
- Compra, check-in e painel precisam concordar sobre o cancelamento, e não concordavam.

**Números em que o organizador não pode confiar**
- O painel somava estorno como receita.
- Uma mudança de preço pode distorcer a receita das vendas anteriores se o valor pago não for guardado em cada compra.
- Vendas de canais diferentes precisam entrar na mesma conta.

**Pagamento lento prendendo a compra**
- O gateway leva de 2 a 5 segundos em cartões comuns e de 30 a 40 segundos nos lentos.
- Durante esse tempo a vaga precisa estar reservada, ou outra compra a ocupa.
- Se o pagamento é recusado, a vaga precisa voltar à venda.

**Acesso a dados de outro organizador**
- A página de gestão tem endereço próprio, que pode ser copiado e aberto por outra pessoa.
- Esconder o evento da lista não basta: o endereço direto também precisa ser protegido.

### The Opportunity

- **Venda acima da lotação:** a vaga é reservada no momento da compra, com garantia no servidor e no banco, igual para a vitrine e para a API.
- **Evento cancelado que continua funcionando:** o cancelamento é irreversível e um só estado vale para vitrine, API, check-in e painel.
- **Números sem confiança:** cada ingresso guarda o preço pago, e a receita soma apenas os confirmados.
- **Pagamento lento:** a compra é respondida como pendente, e o status muda quando o gateway responde.
- **Acesso indevido:** cada operação confere no servidor se o evento pertence ao organizador da sessão.

O diferencial está no encontro das funcionalidades. Cada dependência entre elas tem critério de aceite próprio, verificado quando os dois lados existem.

## 3. Target Audience

### Primary Users

**Visitante**
- Navega sem login.
- Vê a vitrine de eventos publicados e não cancelados.
- Precisa criar conta ou entrar para comprar.

**Participante**
- Cria a própria conta com nome, e-mail e senha.
- Compra um ingresso por vez, com cartão de 16 dígitos.
- Consulta evento, status e código de cada ingresso em "Meus ingressos".

**Organizador**
- Usa uma conta que vem da seed, sem cadastro pelo produto.
- Cria, edita, publica e cancela os próprios eventos.
- Faz o check-in na porta e acompanha vendas e receita na página de gestão.

**Parceiro**
- É um sistema externo, autenticado por chave no cabeçalho `X-Api-Key`.
- Lista eventos à venda, compra ingressos e consulta o status deles.
- Depende de campos, status HTTP e códigos de erro que não mudam.

### Behavioral Profile

- Os eventos são pequenos, e uma única vaga vendida a mais já é um problema na porta.
- As pessoas aceitam recarregar a página para ver o status novo do ingresso.
- Vitrine e parceiros vendem o mesmo evento ao mesmo tempo.

## 4. Objectives

### Product Objectives

- **Respeitar** a lotação em qualquer situação, inclusive com compras simultâneas.
- **Responder** a compra sem esperar o gateway e atualizar o status quando ele responder.
- **Interromper** por completo a operação de um evento cancelado, em todos os canais.
- **Mostrar** ao organizador números que batem com o estado dos ingressos.
- **Isolar** os dados de cada organizador.

### Success Metrics

- **Lotação:** em 10 rodadas, cada uma em um evento novo com lotação 5, 30 compras simultâneas resultam em exatamente 5 aceitas e 25 recusadas em todas as rodadas.
- **Compra assíncrona:** 100% das compras com cartão de final 0001 nascem pendentes e ficam confirmadas em até 5 segundos.
- **Cancelamento:** em até 10 segundos após cancelar, restam 0 ingressos confirmados e 0 pendentes no evento, e o resultado é o mesmo 45 segundos depois da última compra.
- **Painel:** os 6 números do painel coincidem com o estado dos ingressos em 100% das conferências do Fluxo do avaliador.
- **Isolamento:** 0 dados de um evento aparecem para outro organizador, participante ou visitante, pela lista ou pelo endereço direto.

## 5. User Stories

### F01. Base, contas e acesso
- Como avaliador, quero subir o produto com um comando a partir de um clone limpo para testá-lo sem nenhum outro passo.
- Como avaliador, quero derrubar tudo com um comando para não deixar portas nem containers ativos.
- Como agente, quero rodar todos os gates com um comando para saber se o projeto está íntegro.
- Como visitante, quero criar uma conta com nome, e-mail e senha para poder comprar ingressos.
- Como participante, quero entrar e sair da minha conta para controlar meu acesso.
- Como organizador, quero entrar com a conta da seed para chegar à área de organizador.
- Como sistema, quero impedir que visitante e participante acessem a área de organizador para proteger os dados dos eventos.

### F02. Eventos e vitrine
- Como organizador, quero criar um evento com nome, data e hora de início, local, lotação e preço para prepará-lo antes de vender.
- Como organizador, quero ver a lista dos meus eventos para chegar à página de gestão de cada um.
- Como organizador, quero editar um evento para corrigir dados, preço ou lotação.
- Como organizador, quero publicar um rascunho para que ele apareça na vitrine.
- Como visitante, quero ver os eventos à venda sem fazer login para decidir se quero comprar.
- Como sistema, quero recusar o acesso à página de gestão de evento alheio para que cada organizador só veja os próprios eventos.

### F03. Compra e gateway
- Como participante, quero comprar um ingresso informando o número do cartão para garantir minha vaga.
- Como participante, quero receber a resposta da compra na hora para não ficar esperando o gateway.
- Como participante, quero ver evento, status e código em "Meus ingressos" para acompanhar a compra e entrar no evento.
- Como participante, quero saber que os ingressos esgotaram para não tentar comprar em vão.
- Como sistema, quero reservar a vaga na compra e liberá-la na recusa para nunca vender acima da lotação.

### F04. API de parceiros
- Como parceiro, quero listar os eventos à venda com vagas e preço para oferecê-los aos meus clientes.
- Como parceiro, quero comprar um ingresso para um cliente e receber id, código e status para entregá-los a ele.
- Como parceiro, quero consultar um ingresso para saber se foi confirmado e se já passou pelo check-in.
- Como parceiro, quero receber códigos de erro estáveis para tratar cada falha no meu sistema.
- Como sistema, quero recusar chamadas sem chave válida para que só parceiros usem a API.

### F05. Check-in
- Como organizador, quero informar o código de um ingresso para saber se libero a entrada.
- Como organizador, quero uma mensagem específica para cada situação para explicar o motivo na porta.
- Como sistema, quero aceitar cada ingresso uma única vez para impedir o reuso do código.

### F06. Cancelamento
- Como organizador, quero cancelar um evento publicado para encerrar a venda e estornar os ingressos.
- Como participante, quero ver meu ingresso como estornado ou cancelado para saber que o evento não vai acontecer.
- Como sistema, quero ignorar respostas do gateway que cheguem depois do cancelamento para que nenhum ingresso volte a valer.

### F07. Painel e encontros finais
- Como organizador, quero ver confirmados, pendentes, check-ins, vagas, receita e estornados para acompanhar o evento.
- Como organizador, quero que o painel some vendas da vitrine e da API para ter um número só.
- Como organizador, quero que a receita use o preço de cada compra para que ela não mude quando eu alterar o preço.
- Como organizador, quero que o painel de um evento cancelado mostre só estornos para não contar receita que não existe.

## 6. Functionalities

### F01. Base, contas e acesso

**Provides:**
- Sessão autenticada com identificador do usuário e papel, participante ou organizador (used by F02, F03, F05, F06, F07)
- Contas da seed: dois organizadores e um participante (used by F02, F03, F05, F06, F07)
- Chave de parceiro carregada pela seed e documentada no README (used by F04)

**Capabilities:**
- Comandos `./scripts/up.sh`, `./scripts/down.sh` e `./scripts/gates.sh`.
- A máquina precisa ter apenas Docker, Git e Node LTS. Qualquer outro runtime roda em container.
- A seed cria 2 organizadores e 1 participante e pode rodar de novo sem erro e sem duplicar contas.
- Dois papéis com conta: participante e organizador. Visitante é quem não tem sessão.
- O cadastro pelo produto cria somente participantes.
- Cada e-mail identifica uma única conta.
- O controle de acesso é feito no servidor, em toda página e toda ação da área de organizador.
- Nenhuma chave de pagamento é necessária.

**Experience:**
- **Subida:** o comando constrói e inicia tudo, carrega a seed e imprime os endereços do produto e da API.
- **Cadastro:** o visitante preenche nome, e-mail e senha, nessa ordem. Com dados válidos, a conta de participante é criada e pode ser usada em seguida.
- **Login:** a pessoa informa e-mail e senha. O organizador passa a ter acesso à área de organizador, e o participante à compra e a "Meus ingressos".
- **Logout:** a ação de sair encerra a sessão, e as páginas restritas voltam a exigir login.
- **Área de organizador:** visitante e participante que tentam abri-la não recebem nenhum dado dela.

**Error Handling:**
- Campo obrigatório vazio ou e-mail mal formado no cadastro: a conta não é criada, e a tela indica o campo com problema.
- E-mail já cadastrado: a conta não é criada, e a conta existente não muda.
- E-mail ou senha incorretos: o acesso é negado com uma única mensagem, sem revelar qual dos dois está errado.
- Sessão ausente ou encerrada em página restrita: o acesso é negado e a pessoa pode fazer login.
- Falha na subida: o comando termina com código de saída diferente de zero e mostra a causa.

### F02. Eventos e vitrine

**Consumes:**
- F01: sessão autenticada com identificador do usuário e papel; contas da seed (dois organizadores e um participante)

**Provides:**
- Evento com identificador, organizador dono, nome, data e hora de início, local, lotação, preço vigente e situação, que é rascunho, publicado ou cancelado (used by F03, F04, F05, F06, F07)
- Vitrine com os eventos à venda e o espaço da compra (used by F03)
- Página de gestão do evento, com endereço próprio e acesso só do dono (used by F05, F06, F07)

**Capabilities:**
- Campos do evento, todos obrigatórios: nome, data e hora de início, local, lotação (inteiro, mínimo 1) e preço em reais (maior que zero).
- A data de início precisa estar no futuro ao criar e ao editar.
- Todo evento nasce como rascunho. A publicação leva de rascunho para publicado, e não há volta para rascunho.
- A situação "cancelado" já existe no modelo do evento e é respeitada pela vitrine. A ação de cancelar é entregue na F06.
- A vitrine mostra só eventos publicados e não cancelados. Evento publicado cuja data já passou continua na vitrine, porque o brief só valida a data ao criar e ao editar.
- Vagas disponíveis são a lotação menos as vagas ocupadas (pendentes mais confirmados). Em evento cancelado, são zero.
- A lotação não pode ficar menor que as vagas ocupadas. Aumentar é sempre aceito em evento não cancelado.
- A mudança de preço vale só para compras feitas depois dela.

**Experience:**
- **Criação:** na área de organizador, a pessoa preenche nome, data e hora de início, local, lotação e preço. O evento é salvo como rascunho e ganha uma página de gestão com URL própria.
- **Lista:** a área de organizador mostra apenas os eventos do organizador da sessão, com acesso à gestão de cada um.
- **Edição e publicação:** acontecem na página de gestão. Depois de publicar, o evento aparece na vitrine ao recarregar.
- **Vitrine:** abre sem login e mostra nome, data e hora, local, preço e vagas disponíveis de cada evento.
- **Endereço de evento alheio:** a resposta não contém nome, números nem ingressos do evento, nem no HTML nem em dados carregados pela página.

**Error Handling:**
- Data de início no passado: a criação ou a edição é rejeitada, e nada é gravado.
- Lotação não inteira ou menor que 1, ou preço menor ou igual a zero: a operação é rejeitada, com indicação do campo.
- Lotação menor que as vagas ocupadas: a edição inteira é rejeitada, e os dados anteriores permanecem.
- Ação sobre evento de outro organizador: é recusada no servidor, sem alterar nem revelar o evento.

### F03. Compra e gateway

**Consumes:**
- F01: sessão autenticada com identificador do usuário e papel; contas da seed (participante)
- F02: evento com identificador, organizador dono, nome, lotação, preço vigente e situação; vitrine com o espaço da compra

**Provides:**
- Ingresso com identificador, código único, evento, comprador, status, valor pago e indicador de check-in, que nasce falso (used by F04, F05, F06, F07)
- Operação de compra que reserva a vaga, cria o ingresso pendente e aciona o gateway, sem depender do canal (used by F04)
- Vagas ocupadas e disponíveis por evento (used by F04, F07)
- Tratamento da resposta do gateway, que só altera ingresso ainda pendente (used by F06)

**Capabilities:**
- Cada compra é de 1 ingresso. O participante pode fazer várias compras.
- Pela vitrine, só participante logado compra.
- O número do cartão tem exatamente 16 dígitos. Fora disso, a compra é rejeitada antes de criar o ingresso.
- Status, com rótulo na interface e valor na API: **pendente** (`pending`), **confirmado** (`confirmed`), **recusado** (`declined`), **cancelado** (`cancelled`) e **estornado** (`refunded`).
- Check-in não é status: é uma informação à parte.
- As vagas ocupadas nunca passam da lotação, nem com compras simultâneas nem com edição de lotação ao mesmo tempo. A garantia fica no servidor e no banco.
- O valor pago é gravado no ingresso no momento da compra.
- Gateway simulado, ativo no modo padrão:

| Final do cartão | Resposta | Prazo |
|---|---|---|
| 0001 | aprovado | entre 2 e 5 segundos |
| 0002 | recusado | entre 2 e 5 segundos |
| 0003 | aprovado | entre 30 e 40 segundos |
| 0004 | recusado | entre 30 e 40 segundos |
| qualquer outro | recusado | entre 2 e 5 segundos |

- O atraso do gateway só pode ser configurado em ambiente de testes. O modo padrão segue a tabela.
- Com final 0001, o ingresso precisa aparecer como confirmado em até 5 segundos contados da compra, já incluído o tempo de gravar a resposta.

**Experience:**
- **Compra:** na vitrine, o participante escolhe o evento, informa o número do cartão e confirma. A resposta vem sem esperar o gateway, e o ingresso já aparece como **pendente**.
- **Visitante:** ao tentar comprar, é levado ao login.
- **Meus ingressos:** lista só os ingressos do participante da sessão, cada um com evento, status e código. Recarregar a página mostra o status novo.
- **Esgotado:** sem vaga disponível, a vitrine exibe **Ingressos esgotados** no lugar da compra ou como resposta à tentativa.

**Error Handling:**
- Cartão sem 16 dígitos: a compra é rejeitada, nenhum ingresso é criado e nenhuma vaga é ocupada.
- Última vaga tomada por outra compra: a vitrine responde **Ingressos esgotados**, e nenhum ingresso é criado.
- Pagamento recusado: o ingresso fica **recusado**, e a vaga volta a ficar disponível.
- Evento em rascunho ou cancelado: a compra é recusada no servidor, mesmo que a página tenha sido aberta antes, e nenhum ingresso é criado.
- Resposta do gateway para ingresso que não está mais pendente: é ignorada, e o status não muda.

### F04. API de parceiros

**Consumes:**
- F01: chave de parceiro carregada pela seed e documentada no README
- F02: evento com identificador, nome, data e hora de início, lotação, preço vigente e situação
- F03: operação de compra que reserva a vaga, cria o ingresso pendente e aciona o gateway; ingresso com identificador, código único, evento, status e indicador de check-in; vagas ocupadas e disponíveis por evento

**Provides:**
- Ingressos vendidos pelo canal de parceiros, com e-mail do comprador e sem vínculo com conta de participante (used by F07)
- Rotas públicas de listagem, compra e consulta de ingresso, que expõem o estado real de eventos e ingressos (used by F07)

**Capabilities:**
- Toda rota exige `X-Api-Key`. Sem o cabeçalho ou com chave inválida, a resposta é 401 com `{"error":"unauthorized"}`.
- `GET /api/partner/events` responde 200 com uma lista de objetos com `id`, `name`, `startsAt`, `priceCents` e `availableSeats`, só com eventos publicados e não cancelados.
- `POST /api/partner/events/{eventId}/purchases` recebe `buyerEmail` e `cardNumber` e responde 202 com `ticketId`, `code` e `status` igual a `pending`.
- `GET /api/partner/tickets/{ticketId}` responde 200 com `ticketId`, `code`, `eventId`, `status` e `checkedIn`, para ingresso de qualquer canal.
- Os IDs são strings. `priceCents` é o preço em centavos: R$ 100,00 vira 10000.
- A compra pela API usa a mesma reserva de vaga da vitrine.

**Experience:**
- O parceiro lista os eventos, escolhe um `id`, envia a compra e recebe a resposta sem esperar o gateway.
- Depois, consulta o `ticketId` até o status deixar de ser `pending`.
- O corpo da requisição e o das respostas são JSON.

**Error Handling:**
- Ordem de verificação da compra: chave, corpo, evento e, por fim, vaga.
- Campo faltando, e-mail mal formado ou cartão sem 16 dígitos: 422 com `{"error":"invalid_request"}`.
- Evento inexistente, em rascunho ou cancelado: 404 com `{"error":"event_not_available"}`.
- Falta de vaga: 409 com `{"error":"sold_out"}`.
- Ingresso inexistente na consulta: 404 com `{"error":"ticket_not_found"}`.

### F05. Check-in

**Consumes:**
- F01: sessão autenticada com identificador do usuário e papel; contas da seed (dois organizadores)
- F02: evento com identificador, organizador dono e situação; página de gestão do evento
- F03: ingresso com código único, evento, status e indicador de check-in

**Provides:**
- Ingresso marcado como tendo passado pelo check-in (used by F07)
- Campo de check-in e mensagens de resultado na página de gestão (used by F07)

**Capabilities:**
- O check-in recebe um código por vez.
- A primeira situação verdadeira, nesta ordem, define a mensagem:
  1. O código não existe ou é de outro evento: **Ingresso inválido para este evento**
  2. O evento está cancelado: **Evento cancelado**
  3. O ingresso não está confirmado: **Ingresso não confirmado**
  4. O ingresso já passou pelo check-in: **Ingresso já utilizado**
  5. Nenhuma das anteriores: **Entrada liberada**
- O check-in não altera o status do ingresso.
- Vale para ingressos da vitrine e da API.
- Não há restrição de horário nem opção de desfazer.

**Experience:**
- Na página de gestão, o organizador digita o código e confirma. A mensagem aparece na mesma página.
- Em evento cancelado, a mensagem **Evento cancelado** pode ocupar o lugar do campo. Se o campo continuar disponível, vale a lista na ordem.

**Error Handling:**
- Mesmo código enviado duas vezes ao mesmo tempo: só uma tentativa recebe **Entrada liberada**, e a outra recebe **Ingresso já utilizado**.
- Tentativa em evento de outro organizador: é recusada no servidor, e o ingresso não é marcado.
- Falha ao gravar: **Entrada liberada** não é exibida, e o ingresso continua disponível para o check-in.

### F06. Cancelamento

**Consumes:**
- F01: sessão autenticada com identificador do usuário e papel; contas da seed (dois organizadores)
- F02: evento com identificador, organizador dono e situação; página de gestão do evento
- F03: ingresso com identificador, evento e status; tratamento da resposta do gateway, que só altera ingresso ainda pendente

**Provides:**
- Evento cancelado de forma irreversível, com os ingressos estornados ou cancelados (used by F07)

**Capabilities:**
- Só evento publicado pode ser cancelado. Rascunho não pode.
- O cancelamento é irreversível: o evento não pode ser editado nem republicado.
- A partir do cancelamento, o evento sai da vitrine e da API e não vende mais.
- Em até 10 segundos, os ingressos confirmados passam a estornados e os pendentes a cancelados. Ingressos recusados não mudam.
- Ingresso confirmado que já passou pelo check-in também passa a estornado.
- Resposta do gateway que chegue depois não muda o status de nenhum ingresso.

**Experience:**
- Na página de gestão de um evento publicado, o organizador aciona o cancelamento.
- A página passa a indicar que o evento está cancelado e deixa de oferecer edição, publicação e cancelamento.
- Em "Meus ingressos", o participante vê **estornado** ou **cancelado** ao recarregar.

**Error Handling:**
- Edição ou publicação enviada depois do cancelamento, inclusive por página aberta antes: é recusada no servidor, e o evento não muda.
- Compra que disputa com o cancelamento: é recusada, ou o ingresso criado também termina cancelado ou estornado. Nenhum fica pendente ou confirmado.
- Resposta do gateway após o cancelamento: é ignorada.
- Falha no meio do cancelamento: nada é alterado. O evento continua publicado, os ingressos mantêm o status, e o organizador vê um erro e pode tentar de novo.
- Tentativa por outro organizador: é recusada no servidor, sem alterar o evento.

### F07. Painel e encontros finais

**Consumes:**
- F01: sessão autenticada com identificador do usuário e papel; contas da seed (dois organizadores e um participante)
- F02: evento com organizador dono, lotação, preço vigente e situação; página de gestão do evento
- F03: ingresso com status, valor pago e indicador de check-in; vagas ocupadas e disponíveis por evento
- F04: ingressos vendidos pelo canal de parceiros; rotas públicas de listagem, compra e consulta de ingresso
- F05: ingresso marcado como tendo passado pelo check-in; campo de check-in e mensagens de resultado na página de gestão
- F06: evento cancelado de forma irreversível, com os ingressos estornados ou cancelados

**Capabilities:**
- O painel mostra 6 números, com vendas da vitrine e da API somadas:
  - **Confirmados:** ingressos confirmados, inclusive os que já passaram pelo check-in.
  - **Pendentes:** ingressos pendentes.
  - **Check-ins:** ingressos confirmados que já passaram pelo check-in.
  - **Vagas disponíveis:** lotação menos pendentes e confirmados; zero em evento cancelado.
  - **Receita:** soma do valor pago pelos ingressos confirmados, com o preço vigente no momento de cada compra.
  - **Estornados:** ingressos estornados.
- A receita é exibida em reais, no formato `R$ 350,00`.
- Esta feature também prova, com cancelamento e check-in reais, os encontros que as três features da wave paralela não conseguem provar entre si.

**Experience:**
- O painel fica na página de gestão do evento, junto de edição, publicação, cancelamento e check-in.
- Os números refletem o estado no carregamento da página. Recarregar atualiza.
- Só o organizador dono do evento vê o painel.

## 7. Out of Scope

**Ambiente**
- Deploy e qualquer ambiente além do local.

**Pagamento e comunicação**
- Gateway de pagamento real.
- E-mail e notificações.

**Interface**
- App mobile.
- Qualidade visual: nenhum critério avalia design.
- Atualização em tempo real: recarregar a página basta.
- Tratamento de fusos horários diferentes.

**Contas**
- Cadastro de organizador pelo produto.

**Ingressos e eventos**
- Mais de um ingresso por compra.
- Mapa de assentos.
- Cancelamento ou transferência de ingresso pelo participante.
- Desfazer check-in, despublicar evento ou reverter cancelamento.

## 8. Dependency Graph

### Dependency Table

| # | Feature | Priority | Dependencies |
|---|---------|----------|--------------|
| F01 | Base, contas e acesso | 1 | None |
| F02 | Eventos e vitrine | 1 | F01 |
| F03 | Compra e gateway | 1 | F01, F02 |
| F04 | API de parceiros | 1 | F01, F02, F03 |
| F05 | Check-in | 1 | F01, F02, F03 |
| F06 | Cancelamento | 1 | F01, F02, F03 |
| F07 | Painel e encontros finais | 2 | F01, F02, F03, F04, F05, F06 |

### Foundation Features
These features set up shared project infrastructure. In a greenfield project they must be implemented sequentially before or alongside any feature that depends on them:
- **F01 Base, contas e acesso** — cria a estrutura do projeto, os containers, o banco, a seed, os gates, a sessão e o controle de papéis

### Execution Waves
Features within the same wave can be built in parallel. A wave starts only after every feature in earlier waves is complete.

**Note:** Foundation features (see "Foundation Features" above) cannot run in parallel in a greenfield project even if they appear together in a wave — they share scaffolding files and must be implemented sequentially until the base is in place.

- **Wave 1**: F01
- **Wave 2**: F02
- **Wave 3**: F03
- **Wave 4**: F04, F05, F06
- **Wave 5**: F07

### Priority levels
- **1** = Essential — product does not work without it
- **2** = Important — significant value addition
- **3** = Desirable — incremental improvement

```mermaid
graph TD
  F01[Base] --> F02[Eventos]
  F01 --> F03[Compra]
  F02 --> F03
  F01 --> F04[API]
  F02 --> F04
  F03 --> F04
  F01 --> F05[Check-in]
  F02 --> F05
  F03 --> F05
  F01 --> F06[Cancelamento]
  F02 --> F06
  F03 --> F06
  F01 --> F07[Painel]
  F02 --> F07
  F03 --> F07
  F04 --> F07
  F05 --> F07
  F06 --> F07
```

## 9. Acceptance Criteria

"Evento preparado no banco" significa um evento levado diretamente à situação cancelada, com ingressos no status correspondente, sem usar a ação de cancelar da F06.

### F01. Base, contas e acesso
- [ ] **AC-F01-01** — Em um clone limpo, `./scripts/up.sh` deixa o produto acessível no endereço impresso, com a seed carregada, sem nenhum outro passo e sem chave de pagamento
- [ ] **AC-F01-02** — `./scripts/down.sh` encerra tudo que a subida iniciou: nenhuma porta do produto responde e nenhum container do projeto continua rodando
- [ ] **AC-F01-03** — Depois de derrubar, `./scripts/up.sh` sobe de novo sem erro, e as credenciais da seed continuam funcionando
- [ ] **AC-F01-04** — `./scripts/gates.sh` roda todos os gates, com testes automatizados, e termina com código de saída 0; com um teste falhando, termina com código diferente de 0
- [ ] **AC-F01-05** — A seed cria dois organizadores, um participante e a chave de parceiro, e rodá-la de novo com o ambiente no ar termina sem erro e sem duplicar contas
- [ ] **AC-F01-06** — O visitante cria uma conta de participante com nome, e-mail e senha pela interface e consegue entrar com ela
- [ ] **AC-F01-07** — O cadastro com campo vazio, e-mail mal formado ou e-mail já cadastrado é rejeitado e não cria conta
- [ ] **AC-F01-08** — O login com e-mail inexistente e o login com senha errada são negados com a mesma mensagem
- [ ] **AC-F01-09** — Depois de sair, as páginas restritas deixam de ser acessíveis até um novo login
- [ ] **AC-F01-10** (R13) — O organizador da seed acessa a área de organizador; participante e visitante que abrem o endereço dela não a acessam
- [ ] **AC-F01-11** — O cadastro pelo produto não cria organizador, mesmo que a requisição seja alterada para pedir esse papel
- [ ] **AC-F01-12** — O README traz os comandos, os endereços, as credenciais da seed e a chave de parceiro, e o AGENTS.md traz os comandos e o mapa dos artefatos

### F02. Eventos e vitrine
- [ ] **AC-F02-01** (R01, R02) — O organizador cria um evento com nome, data e hora de início no futuro, local, lotação e preço, e ele é salvo como rascunho
- [ ] **AC-F02-02** (R01) — A criação com data de início de ontem é rejeitada, e nenhum evento é criado
- [ ] **AC-F02-03** (R01) — A edição com data de início no passado é rejeitada, e a data anterior permanece
- [ ] **AC-F02-04** (R01) — Lotação 0, lotação não inteira, preço 0 e campo obrigatório vazio são rejeitados ao criar e ao editar
- [ ] **AC-F02-05** (R02) — Um rascunho não aparece na vitrine; depois de publicado, aparece para visitante sem login
- [ ] **AC-F02-06** (R02) — Um evento cancelado, preparado no banco, não aparece na vitrine
- [ ] **AC-F02-07** (R04) — Cada evento tem uma página de gestão com URL própria, na qual o organizador edita e publica o evento
- [ ] **AC-F02-08** (R05) — A vitrine mostra vagas disponíveis iguais à lotação em um evento publicado sem ingressos
- [ ] **AC-F02-09** (R03) — Em um evento publicado, alterar o preço e aumentar a lotação é aceito, e a vitrine mostra os valores novos

### F03. Compra e gateway
- [ ] **AC-F03-01** (R06) — A compra pela vitrine é respondida antes da resposta do gateway, inclusive com final 0003, e cria um ingresso pendente
- [ ] **AC-F03-02** (R06, R08) — A compra com final 0001 fica confirmada em até 5 segundos
- [ ] **AC-F03-03** (R08) — As compras com final 0002 e com um final fora da tabela estão recusadas 10 segundos após a compra
- [ ] **AC-F03-04** (R08) — A compra com final 0003 continua pendente antes de 30 segundos e está confirmada 45 segundos após a compra
- [ ] **AC-F03-05** (R05, R06, R08) — A compra com final 0004 ocupa vaga enquanto está pendente; 45 segundos após a compra está recusada, e a vaga voltou a ficar disponível
- [ ] **AC-F03-06** (R06) — Cartão com menos de 16 dígitos, mais de 16 dígitos ou caracteres não numéricos é rejeitado, sem criar ingresso nem ocupar vaga
- [ ] **AC-F03-07** (R07) — Sem vaga disponível, a vitrine exibe "Ingressos esgotados" no lugar da compra ou como resposta à tentativa, e nenhum ingresso é criado
- [ ] **AC-F03-08** (R05, R07) — Em 10 rodadas, cada uma em um evento novo com lotação 5, 30 compras simultâneas pela vitrine criam exatamente 5 ingressos
- [ ] **AC-F03-09** (R09) — "Meus ingressos" mostra evento, status com o rótulo do brief e código de cada ingresso do participante, e não mostra ingressos de outros participantes
- [ ] **AC-F03-10** (R09) — Todos os ingressos criados têm códigos diferentes entre si, inclusive os de compras simultâneas
- [ ] **AC-F03-11** (R08) — No modo padrão, sem nenhuma configuração, o ingresso comprado com final 0001 ou 0002 não muda de status antes de 2 segundos, e o comprado com final 0003 ou 0004 não muda antes de 30 segundos

### F04. API de parceiros
- [ ] **AC-F04-01** — As três rotas, sem o cabeçalho `X-Api-Key` e com chave errada, respondem 401 com `{"error":"unauthorized"}`
- [ ] **AC-F04-02** (R02, R05) — `GET /api/partner/events` responde 200 com `id`, `name`, `startsAt`, `priceCents` e `availableSeats` dos eventos publicados e não traz rascunhos
- [ ] **AC-F04-03** (R06) — A compra válida responde 202 com `ticketId`, `code` e `status` igual a `pending`, sem esperar o gateway
- [ ] **AC-F04-04** — A compra com campo faltando, e-mail mal formado ou `cardNumber` igual a `123` responde 422 com `{"error":"invalid_request"}` e não cria ingresso
- [ ] **AC-F04-05** (R02) — A compra em evento inexistente ou em rascunho responde 404 com `{"error":"event_not_available"}`
- [ ] **AC-F04-06** (R02, R11) — Um evento cancelado, preparado no banco, não aparece na listagem, e a compra dele responde 404 com `{"error":"event_not_available"}`
- [ ] **AC-F04-07** (R07) — A compra em evento sem vaga responde 409 com `{"error":"sold_out"}`
- [ ] **AC-F04-08** — Os erros seguem a ordem do brief: corpo inválido em evento inexistente responde 422, e corpo inválido em evento esgotado também responde 422
- [ ] **AC-F04-09** — A consulta de um ingresso responde 200 com `ticketId`, `code`, `eventId`, `status` e `checkedIn`, e a de um ingresso inexistente responde 404 com `{"error":"ticket_not_found"}`
- [ ] **AC-F04-10** (R07) — Em 10 rodadas, cada uma em um evento novo com lotação 5, 30 compras simultâneas pela API resultam em exatamente 5 respostas 202 e 25 respostas 409

### F05. Check-in
- [ ] **AC-F05-01** (R10) — O código de um ingresso confirmado do evento exibe "Entrada liberada"
- [ ] **AC-F05-02** (R10) — O mesmo código, informado de novo, exibe "Ingresso já utilizado"
- [ ] **AC-F05-03** (R10) — O código de um ingresso pendente e o de um recusado exibem "Ingresso não confirmado"
- [ ] **AC-F05-04** (R10) — O código `ZZZZZZZZ`, inexistente, e o código de um ingresso confirmado de outro evento exibem "Ingresso inválido para este evento"
- [ ] **AC-F05-05** (R10) — Em um evento cancelado, preparado no banco, o código de um ingresso do evento resulta em "Evento cancelado", ou a mensagem aparece no lugar do campo
- [ ] **AC-F05-06** (R10) — Se o campo continuar disponível em evento cancelado, um código inexistente exibe "Ingresso inválido para este evento", e um ingresso que já passou pelo check-in exibe "Evento cancelado"
- [ ] **AC-F05-07** (R10) — Duas tentativas simultâneas com o mesmo código resultam em exatamente uma "Entrada liberada" e uma "Ingresso já utilizado"
- [ ] **AC-F05-08** (R10) — Depois do check-in, o status do ingresso continua confirmado em "Meus ingressos"

### F06. Cancelamento
- [ ] **AC-F06-01** (R11) — O organizador cancela um evento publicado pela página de gestão, e ele sai da vitrine
- [ ] **AC-F06-02** (R11) — Um rascunho não pode ser cancelado, nem por requisição direta ao servidor
- [ ] **AC-F06-03** (R11) — A página de gestão do evento cancelado não permite editar nem republicar, e requisições diretas ao servidor com essas ações são recusadas
- [ ] **AC-F06-04** (R11) — Em até 10 segundos após o cancelamento, os ingressos confirmados estão estornados, os pendentes estão cancelados e os recusados não mudaram
- [ ] **AC-F06-05** (R11) — Um ingresso confirmado marcado com check-in, preparado no banco, também passa a estornado

### F07. Painel e encontros finais
- [ ] **AC-F07-01** (R12) — O painel mostra Confirmados, Pendentes, Check-ins, Vagas disponíveis, Receita e Estornados, e cada número bate com o estado dos ingressos
- [ ] **AC-F07-02** (R12) — Em um evento sem ingressos, o painel mostra Vagas disponíveis igual à lotação, Receita R$ 0,00 e os demais números em 0
- [ ] **AC-F07-03** (R05, R12) — Uma compra pendente conta em Pendentes e reduz Vagas disponíveis, sem entrar na Receita
- [ ] **AC-F07-04** (R12) — Um ingresso recusado não conta em nenhum número e não reduz Vagas disponíveis
- [ ] **AC-F07-05** (R04) — A mesma página de gestão reúne edição, publicação, cancelamento, check-in e painel, cada ação disponível conforme a situação do evento

### Cross-Feature Integration
- [ ] **XF-F01-F02-01** (R13) — O evento criado com a sessão do organizador A aparece na lista de A e não aparece na de B
- [ ] **XF-F01-F02-02** (R13) — O endereço da página de gestão de um evento de A, aberto por B, pelo participante da seed e por visitante, não devolve nome, números nem ingressos do evento, nem no HTML nem em dados carregados
- [ ] **XF-F01-F02-03** (R13) — Requisições diretas de B, de participante e de visitante para editar ou publicar um evento de A são recusadas, e o evento não muda
- [ ] **XF-F01-F03-01** (R06, R09) — O ingresso comprado com a sessão de uma conta recém-cadastrada aparece em "Meus ingressos" dela, e visitante e organizador não conseguem comprar
- [ ] **XF-F02-F03-01** (R03, R05) — Em um evento com 2 vagas ocupadas, reduzir a lotação para 1 é rejeitado e aumentá-la para 3 é aceito e libera mais 1 compra
- [ ] **XF-F02-F03-02** (R03) — Após mudar o preço de R$ 100,00 para R$ 150,00, o ingresso comprado antes mantém valor pago de R$ 100,00 e o comprado depois registra R$ 150,00
- [ ] **XF-F02-F03-03** (R03, R07) — Com compras simultâneas e redução de lotação ao mesmo tempo, em 10 rodadas, as vagas ocupadas nunca passam da lotação gravada
- [ ] **XF-F02-F03-04** (R02) — A compra pela vitrine em evento rascunho ou cancelado, preparado no banco, é recusada no servidor e não cria ingresso
- [ ] **XF-F01-F04-01** — A chave de parceiro carregada pela seed e documentada no README é aceita nas três rotas
- [ ] **XF-F02-F04-01** (R02) — Um evento de R$ 100,00 criado na área de organizador fica fora da listagem da API como rascunho e, publicado, aparece com `priceCents` 10000 e `availableSeats` igual à lotação
- [ ] **XF-F02-F04-02** (R03) — A mudança de preço e de lotação feita na página de gestão aparece na próxima listagem da API
- [ ] **XF-F03-F04-01** (R05, R07) — Vitrine e API disputam as mesmas vagas: com a última vaga ocupada por uma compra pendente pela API, a vitrine exibe "Ingressos esgotados" e a API responde 409 com `sold_out`
- [ ] **XF-F03-F04-02** (R05, R08) — Pela consulta da API, a compra com final 0001 passa a `confirmed` em até 5 segundos, e a com final 0004 está `declined` após 45 segundos, com `availableSeats` de volta ao valor anterior
- [ ] **XF-F03-F04-03** (R06) — A API consulta um ingresso comprado pela vitrine, com o mesmo código exibido em "Meus ingressos"
- [ ] **XF-F03-F04-04** (R07) — Em 10 rodadas, cada uma em um evento novo com lotação 5, 30 compras simultâneas divididas entre vitrine e API criam exatamente 5 ingressos
- [ ] **XF-F01-F05-01** (R13) — O check-in tentado por B, por participante e por visitante em evento de A é recusado, e o ingresso não é marcado
- [ ] **XF-F02-F05-01** (R04, R10) — O check-in é feito na página de gestão do próprio evento, e o código de um evento de B informado no evento de A exibe "Ingresso inválido para este evento"
- [ ] **XF-F03-F05-01** (R09, R10) — O código exibido em "Meus ingressos" exibe "Ingresso não confirmado" enquanto a compra está pendente e "Entrada liberada" depois de confirmada
- [ ] **XF-F01-F06-01** (R13) — O cancelamento tentado por B, por participante e por visitante em evento de A é recusado, e o evento continua publicado
- [ ] **XF-F02-F06-01** (R02, R11) — Uma edição enviada por página aberta antes do cancelamento é recusada, e o evento continua cancelado e com os dados anteriores
- [ ] **XF-F03-F06-01** (R08, R11) — Uma compra com final 0003, em evento cancelado antes de 30 segundos da compra, fica cancelada em até 10 segundos e continua cancelada 45 segundos após a compra
- [ ] **XF-F03-F06-02** (R08, R11) — Uma compra com final 0004, em evento cancelado antes de 30 segundos da compra, continua cancelada 45 segundos após a compra, sem passar a recusada
- [ ] **XF-F03-F06-03** (R07, R11) — Com compras simultâneas ao cancelamento, 10 segundos depois não resta nenhum ingresso pendente ou confirmado no evento, e novas compras são recusadas
- [ ] **XF-F03-F06-04** (R09, R11) — Depois do cancelamento, "Meus ingressos" mostra "estornado" para o ingresso que estava confirmado e "cancelado" para o que estava pendente
- [ ] **XF-F01-F07-01** (R13) — O painel de um evento de A não é exibido nem devolvido a B, a participante ou a visitante, pelo endereço direto ou por requisição de dados
- [ ] **XF-F02-F07-01** (R03, R12) — Aumentar a lotação aumenta Vagas disponíveis na mesma quantidade, e mudar o preço não altera a Receita já existente
- [ ] **XF-F03-F07-01** (R08, R12) — Uma compra pela vitrine aparece em Pendentes e, após a aprovação, passa para Confirmados e entra na Receita
- [ ] **XF-F04-F07-01** (R03, R12) — Com duas compras a R$ 100,00, uma pela vitrine e outra pela API, e uma pela API a R$ 150,00, todas confirmadas em lotação 3, o painel mostra Confirmados 3, Pendentes 0, Check-ins 0, Vagas disponíveis 0, Receita R$ 350,00 e Estornados 0
- [ ] **XF-F04-F07-02** (R07, R12) — Em até 10 segundos após 30 compras simultâneas pela API com final 0001 em um evento com lotação 5, o painel mostra Confirmados 5 e Vagas disponíveis 0
- [ ] **XF-F05-F07-01** (R10, R12) — Após um check-in real, o painel aumenta Check-ins em 1 sem mudar Confirmados nem Receita, e repetir o código não altera os números
- [ ] **XF-F05-F07-02** (R10) — Após um check-in real de ingresso comprado pela API, a consulta dele na API mostra `checkedIn` igual a `true` e `status` igual a `confirmed`
- [ ] **XF-F06-F07-01** (R05, R11, R12) — Após cancelar um evento com um ingresso confirmado e um pendente, em até 10 segundos o painel mostra Confirmados 0, Pendentes 0, Check-ins 0, Vagas disponíveis 0, Receita R$ 0,00 e Estornados 1, e continua assim 45 segundos após a última compra
- [ ] **XF-F06-F07-02** (R11) — Após o cancelamento real, o evento sai da listagem da API, a compra dele responde 404 com `event_not_available`, e a consulta mostra `refunded` para o ingresso confirmado e `cancelled` para o pendente
- [ ] **XF-F06-F07-03** (R10, R11) — Após o cancelamento real, o código de um ingresso do evento resulta em "Evento cancelado" no check-in, ou a mensagem aparece no lugar do campo
- [ ] **XF-F06-F07-04** (R11, R12) — Após cancelar um evento em que um ingresso já passou pelo check-in, o painel mostra Check-ins 0, Estornados 1 e Receita R$ 0,00
