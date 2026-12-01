# SoftwareOnline

Marketplace de licenças de software: o cliente escolhe o produto, paga pelo Mercado Pago e recebe a chave da licença por e-mail assim que o pagamento é confirmado. Não exige cadastro (guest checkout).

## Visão geral

```
                    ┌─────────────── web (Next.js) ───────────────┐
                    │  catálogo → carrinho → checkout → /pedido   │
                    └───────────────────────┬──────────────────────┘
                                            │ HTTP (CORS: só a origem em DOMAIN)
                                            ▼
   ┌──────────────────────────── store-service ────────────────────────────┐
   │ produtos · carrinho · pedido · estoque de chaves de licença           │
   └───┬───────────────▲───────────────────▲───────────────────┬───────────┘
       │ POST          │ GET               │ evento            │ evento
       │ /api/payments │ /internal/orders  │ payment.events    │ order.events
       ▼               │ /{id}             │ (RabbitMQ)        │ (RabbitMQ)
   ┌──────── payment-service ───────┐      │                   ▼
   │ cobrança · webhook · status    ├──────┘        ┌── notification-service ──┐
   └───────┬────────────────▲───────┘               │ e-mails (Resend)        │
           │ cria checkout  │ webhook               └───────────┬─────────────┘
           ▼                │                                   │ POST /internal/orders/{id}/licenses/delivered
       Mercado Pago ────────┘                                   └──► store-service (chaves entregues)
```

| Serviço                | Porta no host (Docker) | Banco                | Papel                                                  |
| ---------------------- | ---------------------- | -------------------- | ------------------------------------------------------ |
| `store-service`        | 8080                   | `store` (Postgres)   | Catálogo, carrinho, pedidos, chaves de licença         |
| `payment-service`      | 8081                   | `payment` (Postgres) | Cobrança no Mercado Pago, webhook, status do pagamento |
| `notification-service` | 8082                   | nenhum               | E-mails ao cliente                                     |
| `web`                  | 3000                   | nenhum               | Loja (ver [`web/README.md`](web/README.md))            |
| RabbitMQ               | 5672 / 15672 (painel)  |                      | Eventos entre serviços                                 |

**Cada serviço tem o próprio banco e nenhum acessa o banco do outro.** Por isso não há chave estrangeira entre serviços: o `payment-service` não "vê" a tabela de produtos. Quem sabe o que existe e quanto custa é o `store-service`, e o `payment-service` pergunta a ele (ver [Chamadas entre serviços](#chamadas-entre-serviços)).

### Do clique à chave no e-mail

1. O cliente adiciona produtos ao carrinho e informa o e-mail (`store-service`).
2. `POST /api/checkout` cria o pedido `PENDING_PAYMENT` e pede o link de pagamento ao `payment-service`.
3. O `payment-service` busca os itens e preços **no store** (nunca confia no que o front mandou), cria a preferência no Mercado Pago e devolve o `checkoutUrl`.
4. O cliente paga no Mercado Pago. O Mercado Pago avisa o `payment-service` pelo **webhook**.
5. O `payment-service` consulta o pagamento na API do Mercado Pago (fonte da verdade) e publica o evento `payment.events`.
6. O `store-service` consome o evento: se o status é `APPROVED` e o valor bate com o total do pedido, **reserva uma chave por unidade** e marca `PAID` (ou `AWAITING_STOCK`, se faltar chave). Publica `order.events` com as chaves **cifradas**.
7. O `notification-service` consome `order.events`, decifra as chaves só para montar o e-mail, envia e avisa o store, que marca as chaves como `DELIVERED`.

---

## store-service

Dono de produtos, carrinhos, pedidos e do estoque de chaves de licença.

### Endpoints públicos

| Método | Rota                                    | O que faz                                                                           |
| ------ | --------------------------------------- | ----------------------------------------------------------------------------------- |
| GET    | `/api/products`                         | Lista os produtos ativos                                                            |
| GET    | `/api/products/{slug}`                  | Detalhe de um produto                                                               |
| POST   | `/api/carts`                            | Cria um carrinho e devolve o `id`                                                   |
| GET    | `/api/carts/{cartId}`                   | Carrinho com itens e total                                                          |
| POST   | `/api/carts/{cartId}/items`             | Adiciona `{ "productId", "quantity" }` (soma se já existir)                         |
| PUT    | `/api/carts/{cartId}/items/{productId}` | Define a quantidade `{ "quantity" }`                                                |
| DELETE | `/api/carts/{cartId}/items/{productId}` | Remove o item                                                                       |
| POST   | `/api/checkout`                         | `{ "cartId", "payerEmail" }`: cria o pedido e devolve `checkoutUrl` e `publicToken` |
| GET    | `/api/orders/{publicToken}`             | Status do pedido (`PENDING_PAYMENT`, `PAID`, `REFUNDED`)                            |

Regras do carrinho:

- O `id` do carrinho é um UUID aleatório e funciona como "senha": quem o conhece acessa o carrinho. O front guarda no `localStorage` e nunca o coloca em URL.
- O carrinho guarda só produto e quantidade. O **preço é sempre o atual** do produto; ele só é congelado quando vira pedido.
- Limite de 10 unidades por produto. Carrinho que já virou pedido não pode mais ser alterado.
- O checkout é **repetível**: chamar de novo com o mesmo carrinho devolve o mesmo pedido (não duplica). Se o pagamento falhou no meio do caminho, basta repetir.

### Área administrativa (auth)

Login, sessão e senha dos administradores ficam em `/api/admin/auth/**` e convites em `/api/admin/invitations` (regras completas em [`docs/SPEC.md`](docs/SPEC.md) §5 e §6). Só o BFF do `web` chama essas rotas; o navegador nunca. Não há cadastro público. O **super usuário** (`SUPER_ADMIN`) nasce de `BOOTSTRAP_ADMIN_EMAIL`/`BOOTSTRAP_ADMIN_PASSWORD`: a cada start o store garante que ele exista (a senha só é usada para criá-lo e nunca é sobrescrita). Só ele convida admins (`ADMIN`), que podem tudo no painel menos convidar.

Chaves do JWT (RS256), geradas uma vez e guardadas em `secrets/` (fora do git):

```bash
mkdir -p secrets
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out jwt.pem
openssl pkcs8 -topk8 -nocrypt -in jwt.pem -outform DER | base64 -w0 > secrets/JWT_PRIVATE_KEY
openssl rsa -in jwt.pem -pubout -outform DER | base64 -w0 > secrets/JWT_PUBLIC_KEY
rm jwt.pem
```

O conteúdo de `secrets/JWT_PUBLIC_KEY` também vai em `JWT_PUBLIC_KEY` do `web/.env`. Em `development`, o Swagger UI fica aberto em `/swagger-ui.html`.

### Endpoints internos (só outros serviços)

Exigem o header `X-Internal-Api-Key` (ver [Chamadas entre serviços](#chamadas-entre-serviços)).

| Método | Rota                                            | Quem usa             | O que devolve                                                                                        |
| ------ | ----------------------------------------------- | -------------------- | ---------------------------------------------------------------------------------------------------- |
| GET    | `/internal/orders/{orderId}`                    | payment-service      | Itens, preços e e-mail do pedido (o que cobrar)                                                      |
| POST   | `/internal/orders/{orderId}/licenses/delivered` | notification-service | `{ "licenseKeyIds": [...] }` depois do e-mail enviado: `RESERVED` → `DELIVERED` (idempotente), `204` |

### Banco de dados (Flyway)

| Migration | Tabelas                                                                       |
| --------- | ----------------------------------------------------------------------------- |
| `V1`      | `products`                                                                    |
| `V2`      | `carts`, `cart_items`                                                         |
| `V3`      | `orders`, `order_items` (nome e preço copiados no momento da compra)          |
| `V4`      | `license_keys` (estoque de chaves, versão em texto puro)                      |
| `V5`–`V9` | `users`, `refresh_tokens`, `one_time_tokens`, `shedlock`, papel `SUPER_ADMIN` |
| `V10`     | `license_keys` recriada **cifrada** + status `AWAITING_STOCK` em `orders`     |

Em `development`, `db/seed/R__seed_sample_products.sql` carrega 4 produtos de exemplo, **sem chaves**: importe-as em `/admin/chaves`. Em produção essa pasta não é carregada.

### Estoque de chaves de licença

As chaves são **segredos** e precisam poder ser reenviadas, então ficam cifradas de forma reversível:

- **AES-256-GCM**, com nonce aleatório de 12 bytes **único por chave** e o id da chave como dado autenticado (uma cifra copiada para outra linha não abre). Chave em `LICENSE_KEY_ENCRYPTION_KEY`.
- **Duplicatas sem decifrar:** `key_fingerprint` = HMAC-SHA256 da chave com `LICENSE_KEY_FINGERPRINT_SECRET`, único por produto.
- **Nunca em texto puro** no log, no navegador ou nos eventos. O painel mostra só `••••` + os 4 últimos caracteres. Só o `notification-service` decifra, na hora de montar o e-mail.

Gere os dois segredos uma vez e guarde no `.env` (fora do git):

```bash
openssl rand -base64 32   # LICENSE_KEY_ENCRYPTION_KEY (a mesma no store e no notification)
openssl rand -base64 32   # LICENSE_KEY_FINGERPRINT_SECRET (só no store)
```

No PowerShell 7 sem openssl: `[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))`. **Não troque** `LICENSE_KEY_ENCRYPTION_KEY` depois de importar chaves: as guardadas deixam de abrir (ainda não há rotação). Sem os dois, store e notification não sobem.

Status de uma chave: `AVAILABLE` → `RESERVED` (pagamento confirmado) → `DELIVERED` (e-mail enviado). `AVAILABLE` → `REVOKED` pelo painel.

- **Importação** (`/admin/chaves`): cole uma chave por linha ou envie um CSV (chave na primeira coluna; cabeçalho na linha 1 é ignorado). Resposta: "X importadas, Y duplicadas, Z inválidas", com o número das linhas. Válida = 5 a 200 caracteres ASCII visíveis, sem espaços. Duplicada = repetida no lote ou já existente no produto, em qualquer status. Até 10.000 linhas (1 MB) por vez.
- **Alocação:** quando o pagamento é confirmado, o store reserva **uma chave por unidade comprada** (`SELECT ... FOR UPDATE SKIP LOCKED` na chave `AVAILABLE` mais antiga), na mesma transação que muda o status do pedido. Duas compras simultâneas nunca recebem a mesma chave.
- **Idempotente:** `(order_item_id, unit_index)` é único no banco. Webhook repetido ou mensagem reprocessada nunca alocam uma segunda chave para a mesma unidade.
- **Sem estoque:** o pedido vai para `AWAITING_STOCK`, **nenhuma** chave é reservada (tudo ou nada), o cliente recebe "estamos preparando sua licença" e todos os admins recebem um alerta por e-mail. Ao importar chaves, os pedidos à espera são atendidos automaticamente, na ordem do pagamento (também a cada 5 minutos, por um job).
- **Catálogo:** produto sem chave `AVAILABLE` aparece como "Indisponível", não entra no carrinho e o checkout recusa (`409 OUT_OF_STOCK`).
- **Estorno:** o pedido vira `REFUNDED`, mas as chaves já entregues **não são revogadas** (depende de cada fornecedor).

Endpoints admin (`ADMIN`; Swagger em `/swagger-ui.html` no `development`):

| Método | Rota                                                     | O que faz                                                      |
| ------ | -------------------------------------------------------- | -------------------------------------------------------------- |
| GET    | `/api/admin/license-keys?productId=&status=&page=&size=` | Chaves do produto, **mascaradas**, com status e pedido         |
| GET    | `/api/admin/license-keys/stock`                          | Chaves por status de cada produto                              |
| POST   | `/api/admin/license-keys/import`                         | `{ "productId", "content" }` → contagens e linhas com problema |
| POST   | `/api/admin/license-keys/{id}/revoke`                    | `AVAILABLE` → `REVOKED` (`409` em outro status)                |

### Eventos

| Direção | Exchange                                       | Evento                                                                                   |
| ------- | ---------------------------------------------- | ---------------------------------------------------------------------------------------- |
| Consome | `payment.events` (fila `payment.events.store`) | `PaymentStatusChangedEvent`: `APPROVED` → `PAID`; `REFUNDED`/`CHARGED_BACK` → `REFUNDED` |
| Publica | `order.events`                                 | `OrderStatusChangedEvent` v2 quando o pedido vira `AWAITING_STOCK`, `PAID` ou `REFUNDED` |
| Publica | `auth.emails`                                  | `AuthEmailEvent`: convites, senhas e `STOCK_ALERT` para os admins                        |

O `OrderStatusChangedEvent` tem `schemaVersion: 2`. Em `PAID`, `licenses` traz uma chave por unidade **cifrada** (`algorithm: "AES-256-GCM"`, `ciphertext` e `nonce` em base64): nunca em texto puro. Quem não tem `LICENSE_KEY_ENCRYPTION_KEY` não lê nada.

---

## payment-service

Fala com o Mercado Pago. Não conhece produtos: cobra o que o `store-service` disser.

### Endpoints

| Método | Rota                        | Acesso                     | O que faz                                                                       |
| ------ | --------------------------- | -------------------------- | ------------------------------------------------------------------------------- |
| POST   | `/api/payments`             | chave interna              | `{ "orderId" }`: cria o checkout do pedido. `201` se criou, `200` se já existia |
| GET    | `/api/payments/{orderId}`   | chave interna              | Status do pagamento                                                             |
| POST   | `/api/webhooks/mercadopago` | assinatura do Mercado Pago | Recebe as notificações                                                          |

Respostas de erro seguem o formato RFC 9457 (`title` e `detail`). Os mais comuns em `POST /api/payments`: `404` pedido inexistente, `409` pedido que não está aguardando pagamento ou já aprovado, `502` falha ao falar com o store ou com o Mercado Pago.

### Como o checkout é criado

1. Se já existe pagamento para o `orderId`, devolve o mesmo (idempotência; `409` se já foi aprovado).
2. Busca o pedido em `GET /internal/orders/{orderId}` no store e exige `status = PENDING_PAYMENT`.
3. Calcula o total a partir dos itens recebidos do store e cria a preferência no Mercado Pago (`external_reference` = `orderId`, `notification_url` = `MP_PUBLIC_URL`/api/webhooks/mercadopago).
4. Salva o pagamento (`PENDING`) e devolve `checkoutUrl` (o `init_point` do Mercado Pago).

Não há `@Transactional` em volta da chamada HTTP ao Mercado Pago de propósito: não se segura conexão com o banco esperando uma API externa. Duas requisições simultâneas para o mesmo pedido são resolvidas pela constraint única em `order_id`.

### Webhook

- A assinatura (`x-signature`, HMAC-SHA256 com `MP_WEBHOOK_SECRET`) é validada antes de qualquer coisa. Sem segredo configurado, tudo é recusado.
- O webhook só avisa "algo mudou no pagamento X". O estado real é **sempre** consultado na API do Mercado Pago, então notificações repetidas ou atrasadas não causam estrago.
- Só o tipo `payment` é tratado; os demais são ignorados com `200`.
- Responde `502` se a consulta ao Mercado Pago falhar, e o Mercado Pago tenta de novo sozinho.

### Status

`REJECTED`, `CANCELLED`, `PENDING`, `IN_PROCESS`, `APPROVED`, `REFUNDED`, `CHARGED_BACK`. Como o cliente pode tentar pagar o mesmo pedido mais de uma vez, cada status tem uma prioridade e a tentativa "mais avançada" vence (uma tentativa aprovada nunca é sobrescrita por uma rejeitada).

### Banco e eventos

- Tabela `payments` (Flyway `V1`), única por `order_id`.
- Publica `payment.events` (`PaymentStatusChangedEvent`) **depois do commit** sempre que o status muda. A fila do store é criada de antemão (`required-groups: store`) para nenhuma mensagem se perder antes do consumidor existir.

### Configuração

| Variável                        | Para que serve                                                                                           |
| ------------------------------- | -------------------------------------------------------------------------------------------------------- |
| `MP_ACCESS_TOKEN`               | Credencial da API (use a da mesma conta/ambiente que criou o checkout)                                   |
| `MP_WEBHOOK_SECRET`             | Segredo para validar a assinatura do webhook                                                             |
| `MP_PUBLIC_URL`                 | URL pública **HTTPS** deste serviço (no desenvolvimento, a do túnel). Vazia = sem webhook                |
| `DOMAIN`                        | Origem do front; o Mercado Pago devolve o cliente para `DOMAIN/checkout/sucesso`, `/pendente` e `/falha` |
| `STORE_URL`, `INTERNAL_API_KEY` | Chamada ao store (ver [Chamadas entre serviços](#chamadas-entre-serviços))                               |

O `notification_url` fica gravado dentro da preferência no momento em que ela é criada. Se a URL do túnel mudar, só checkouts **novos** usam a nova.

---

## notification-service

Envia os e-mails ao cliente. Não tem banco nem endpoints de negócio: só reage a eventos.

### O que ele faz

Consome `order.events` (fila `order.events.notification`) e decide o e-mail pelo status do evento:

| Evento                     | E-mail enviado                                                          |
| -------------------------- | ----------------------------------------------------------------------- |
| `PAID` (v2, com as chaves) | **Pagamento confirmado com as chaves de licença** (o principal)         |
| `AWAITING_STOCK`           | "Pagamento confirmado, estamos preparando sua licença" (faltou estoque) |
| `REFUNDED`                 | "Pedido estornado"                                                      |
| outros                     | nenhum                                                                  |

Para o e-mail principal, ele decifra as chaves do evento (só em memória), envia o e-mail e depois chama `POST /internal/orders/{orderId}/licenses/delivered`. Se o envio falhar, as chaves **não** são marcadas como entregues e o evento é reprocessado. Se uma chave não decifrar (`LICENSE_KEY_ENCRYPTION_KEY` diferente da do store), nada é enviado e a mensagem acaba na DLQ. Se o evento não tiver uma chave por unidade, **nenhuma chave parcial é enviada**: sai o e-mail "estamos preparando". Eventos v1 antigos (sem chaves) também recebem o "estamos preparando".

Ele também envia os e-mails da área admin (`auth.emails`), incluindo o alerta `STOCK_ALERT` de pedido sem chave.

Todo e-mail tem versão HTML e texto simples, e um link `DOMAIN/pedido?token=...` para o cliente acompanhar o pedido. Títulos e chaves passam por escape de HTML antes de entrar no e-mail.

### Entrega confiável

- **Sem duplicados:** cada e-mail vai com uma `Idempotency-Key` fixa por pedido e tipo (`order-paid/{orderId}`, `order-refunded/{orderId}`). Se o RabbitMQ reentregar o evento, o Resend envia só uma vez (a chave vale 24 h).
- **Tentativas:** se o Resend ou o store estiverem fora do ar, o evento é reprocessado 5 vezes (2 s, 4 s, 8 s, 16 s).
- **Fila morta:** depois disso a mensagem vai para `order.events.notification.dlq`, onde fica guardada para reprocessamento manual (painel do RabbitMQ, porta 15672). Nenhum e-mail de licença some em silêncio.

### Configuração

| Variável                        | Para que serve                                                                                                                                                                                                      |
| ------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `RESEND_API_KEY`                | Chave da API do [Resend](https://resend.com). Obrigatória fora de `development` (o serviço nem sobe sem ela)                                                                                                        |
| `MAIL_FROM`                     | Remetente, ex.: `Software Online <no-reply@seudominio.com>`. Em produção precisa ser de um **domínio verificado** no Resend; o remetente de teste `onboarding@resend.dev` só entrega para o e-mail da própria conta |
| `DOMAIN`                        | URL do front, usada no link "Ver pedido"                                                                                                                                                                            |
| `STORE_URL`, `INTERNAL_API_KEY` | Chamada ao store (ver [Chamadas entre serviços](#chamadas-entre-serviços))                                                                                                                                          |
| `LICENSE_KEY_ENCRYPTION_KEY`    | A **mesma** do store: decifra as chaves para o e-mail. Obrigatória (o serviço não sobe sem ela)                                                                                                                     |

**Sem Resend em desenvolvimento:** com `PROFILE_ACTIVE=development` e `RESEND_API_KEY` vazia, o e-mail **não é enviado**: aparece no log do serviço. O e-mail com chaves de licença aparece **sem o corpo** (as chaves nunca vão para o log); para vê-las, use uma conta de teste do Resend.

---

## web

Loja em Next.js (catálogo, carrinho e pagamento). Ver [`web/README.md`](web/README.md).

---

## Chamadas entre serviços

Três variáveis ligam os serviços entre si:

| Variável           | Valor                                                                           |
| ------------------ | ------------------------------------------------------------------------------- |
| `INTERNAL_API_KEY` | **Mesmo valor** nos três serviços. Gere com `openssl rand -hex 32`              |
| `STORE_URL`        | Onde o payment e o notification encontram o store (Docker: `http://store:8080`) |
| `PAYMENT_URL`      | Onde o store encontra o payment (Docker: `http://payment:8080`)                 |

- O `payment-service` só aceita `/api/payments/**` com o header `X-Internal-Api-Key`; o store só aceita `/internal/**` com o mesmo header. **O webhook do Mercado Pago não usa a chave** (tem a própria assinatura).
- Chave vazia = tudo recusado. Não existe "modo aberto".
- Isso importa porque o túnel (`cloudflared`) expõe o payment à internet: sem a chave, qualquer pessoa conseguiria criar cobranças.
- Em Docker, as URLs usam a porta **do contêiner** (8080), não a porta publicada no host (8081, 8082).

## Como rodar

1. Copie `.env.example` para `.env` e preencha (gere o `INTERNAL_API_KEY`, o `LICENSE_KEY_ENCRYPTION_KEY` e o `LICENSE_KEY_FINGERPRINT_SECRET`).
2. **Docker Compose:** `docker compose up --build`. Se mudar o schema do Postgres ou criar bancos novos, `docker compose down -v` recria tudo (apaga os dados).
3. **IntelliJ (sem Docker):** o store usa a 8080; suba o payment com `SERVER_PORT=8081` e o notification com `SERVER_PORT=8082`. Os `application.yaml` já apontam para `localhost` por padrão.
4. **Web:** `cd web && npm install && npm run dev` (porta 3000).
5. **Webhook em desenvolvimento:** o Mercado Pago precisa alcançar o payment por uma URL pública HTTPS. O `docker-compose.yaml` já traz um túnel `cloudflared`; copie a URL `trycloudflare.com` dos logs (`docker compose logs cloudflared`) para `MP_PUBLIC_URL` e recrie o `payment`. Essa URL muda sempre que o túnel é recriado.

### Filas do RabbitMQ

| Exchange         | Fila                                   | Produtor → Consumidor |
| ---------------- | -------------------------------------- | --------------------- |
| `payment.events` | `payment.events.store`                 | payment → store       |
| `order.events`   | `order.events.notification` (+ `.dlq`) | store → notification  |
| `auth.emails`    | `auth.emails.notification` (+ `.dlq`)  | store → notification  |

## Limitações conhecidas

- **Sem outbox:** os eventos são publicados depois do commit. Se o RabbitMQ estiver fora do ar nesse instante, o evento se perde (ex.: pedido `PAID` sem e-mail). A solução é o padrão _transactional outbox_.
- **Sem rotação** de `LICENSE_KEY_ENCRYPTION_KEY`: trocar a chave exige recifrar o estoque (não implementado).
- **Sem reenvio manual** das chaves pelo painel e sem expiração de pedidos `PENDING_PAYMENT` abandonados.
- **Estorno não revoga** as chaves já entregues.
