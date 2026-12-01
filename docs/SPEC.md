# SPEC — SoftwareOnline

Fonte única da verdade do projeto. Todo prompt de fase começa com: **"Siga docs/SPEC.md. Estado atual em docs/FASES.md. Se o código divergir do SPEC, aponte antes de implementar."**

Toda fase termina atualizando este arquivo (se uma regra mudou) e o `docs/FASES.md`.

Legenda: itens marcados com **(proposta)** são decisões que ainda não foram confirmadas pelo dono do projeto; os demais são regras.

---

## 1. Visão geral

Marketplace de licenças de software com **guest checkout** (cliente não tem conta) e uma **área administrativa** (`/admin`) para operadores.

| Serviço                | Banco     | Papel                                                                     |
| ---------------------- | --------- | ------------------------------------------------------------------------- |
| `web` (Next.js 16)     | nenhum    | Loja pública + área `/admin` + BFF (`/api/admin/**`)                      |
| `store-service`        | `store`   | Catálogo, carrinho, pedidos, chaves de licença, **usuários admin e auth** |
| `payment-service`      | `payment` | Cobrança no Mercado Pago, webhook, status do pagamento                    |
| `notification-service` | nenhum    | E-mails (Resend), só reage a eventos                                      |
| RabbitMQ               |           | `payment.events`, `order.events`, `auth.emails`                           |

Regras de arquitetura:

- Cada serviço tem o próprio banco; nenhum lê o banco do outro; não há FK entre serviços.
- Chamadas entre serviços: `X-Internal-Api-Key` (`INTERNAL_API_KEY`), rotas `/internal/**` (role `INTERNAL`).
- Chaves de licença **nunca** trafegam ou ficam em **texto puro**: no banco e no evento `order.events` vão cifradas (AES-256-GCM, §8.4); só o notification-service decifra, na hora de montar o e-mail. Nunca no log nem no navegador (o painel vê só a chave mascarada). _(Mudou na Fase 4: antes, "nunca no RabbitMQ".)_
- O payment-service nunca confia em preço vindo do front: cobra o que o store informa.

---

## 2. Convenções

### Código e mensagens

- Mensagens para o usuário: **pt-BR**. Mensagens de log e identificadores: inglês ou português, seguindo o arquivo em que estão.
- store-service: Java 25, Spring Boot 4.1, Spring Data JPA, Flyway, Bean Validation, springdoc. Camadas `controller / service / repository / domain / dto / exception / config`.
- web: Next.js 16 (App Router, `cacheComponents`, `proxy.ts`), React 19, Tailwind 4, TypeScript estrito. Estilização simplificada (tokens em `styles/globals.css`, classes de `components/admin/ui.ts`).

### Erros (todas as APIs)

- Formato RFC 9457 (`ProblemDetail`): `title`, `detail` (pt-BR, seguro para mostrar), `status`, e **`code`** (string estável, ver §6.6) sempre que o cliente precisar reagir ao erro.
- Erros de validação: `400`, `code = VALIDATION_FAILED`, `errors: { campo: mensagem }`.
- Exceções de negócio estendem `StoreException` (status + título).

### Banco

- Migrations Flyway **sequenciais** (`V5`, `V6`...), sem pular números. Nunca editar migration já aplicada **em produção**. Antes da primeira implantação em produção, editar uma migration existente é permitido, desde que todo banco de desenvolvimento seja recriado (`docker compose down -v`) e o `docs/FASES.md` registre a mudança.
- `R__` (repetíveis) só para dados de exemplo em `db/seed` (carregados só em `development`), sempre idempotentes.
- Índices: não duplicar os que uma constraint `UNIQUE` já cria. Unicidade que precisa ignorar excluídos = índice único **parcial**.

### Testes (sem Docker local)

- JUnit 5 + Mockito para serviços.
- `@DataJpaTest` com **H2 em modo PostgreSQL** (Flyway desligado, schema pelas entidades). O que só existe no Postgres (índice parcial, `CHECK`s da migration) é coberto por testes de serviço e pelo teste com Testcontainers (exige Docker, roda na CI). `FOR UPDATE SKIP LOCKED` roda no H2 (2.2.220+) e é testado com transações reais em paralelo. Constraints únicas que o H2 precisa aplicar são declaradas também na entidade (`@Table(uniqueConstraints)`).
- Pacotes de teste do Boot 4: `org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest`, `org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase`, `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`.

### Entrega de fase

- Antes de codar: até 15 linhas de premissas, conflitos e arquivos.
- Devolver só arquivos criados/alterados, completos, com caminho.
- Zip do estado atual gerado pelo git (`git archive -o repo.zip HEAD`) depois de commitar; tag por fase (`fase-N`).

---

## 3. Variáveis de ambiente

| Variável                         | Serviço                      | Uso                                                                                                                                                                        |
| -------------------------------- | ---------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `DOMAIN`                         | todos                        | Origem do front (CORS, links de e-mail)                                                                                                                                    |
| `INTERNAL_API_KEY`               | store, payment, notification | Chamadas `/internal/**`                                                                                                                                                    |
| `JWT_PRIVATE_KEY`                | store                        | Chave privada RSA, **base64 de DER PKCS#8**                                                                                                                                |
| `JWT_PUBLIC_KEY`                 | store, web                   | Chave pública RSA, **base64 de DER X.509/SPKI** (mesmo valor nos dois)                                                                                                     |
| `JWT_KEY_ID`                     | store                        | `kid` do header do JWT                                                                                                                                                     |
| `JWT_ISSUER`                     | store, web                   | `iss` (ex.: `softwareonline-store`)                                                                                                                                        |
| `JWT_AUDIENCE`                   | store, web                   | `aud` (ex.: `softwareonline-admin`)                                                                                                                                        |
| `BOOTSTRAP_ADMIN_EMAIL`          | store                        | E-mail do super usuário (`SUPER_ADMIN`), garantido a cada start                                                                                                            |
| `BOOTSTRAP_ADMIN_PASSWORD`       | store                        | Senha inicial do super usuário, usada só na criação. **Nunca logada**                                                                                                      |
| `BFF_API_KEY`                    | store, web                   | Autentica o BFF para o store confiar em `X-Forwarded-For` (ver §6.4)                                                                                                       |
| `STORE_SERVICE_URL`              | web                          | store visto pelo servidor Next (BFF)                                                                                                                                       |
| `NEXT_PUBLIC_API_URL`            | web                          | store visto pelo navegador (só loja pública)                                                                                                                               |
| `ADMIN_COOKIE_SECURE`            | web                          | `false` só em `http://localhost`                                                                                                                                           |
| `APP_ORIGIN`                     | web                          | Origem pública do site (checagem de Origin do BFF)                                                                                                                         |
| `LICENSE_KEY_ENCRYPTION_KEY`     | store, notification          | AES-256 das chaves de licença: 32 bytes em base64 (`openssl rand -base64 32`), **mesmo valor nos dois**. Obrigatória; nunca trocar depois de importar chaves (sem rotação) |
| `LICENSE_KEY_FINGERPRINT_SECRET` | store                        | Segredo do HMAC-SHA256 de duplicatas: ≥ 32 bytes em base64. Obrigatório                                                                                                    |

---

## 4. Loja pública (guest checkout)

- Carrinho: UUID aleatório funciona como "senha" (guardado no `localStorage`, nunca em URL). Guarda só produto e quantidade; preço é sempre o atual. Máx. 10 unidades por produto.
- Checkout repetível: mesmo carrinho → mesmo pedido.
- Produto do catálogo tem `available` (`false` = sem chave `AVAILABLE`): o web mostra "Indisponível" e não deixa adicionar; o store recusa adicionar ao carrinho e o checkout (`409 OUT_OF_STOCK`, verificado depois da disponibilidade no catálogo).
- Item de carrinho tem `available` (`false` = produto excluído, fora do catálogo ou sem estoque). Item indisponível só pode ser removido; **o checkout é recusado (409)** enquanto houver item indisponível. O web mostra "Indisponível" e troca o formulário de checkout por um aviso.
- Pedido: `PENDING_PAYMENT → PAID → REFUNDED`, ou `PENDING_PAYMENT → AWAITING_STOCK → PAID` quando falta chave (§8.4); `AWAITING_STOCK → REFUNDED` também vale. `order_items` guarda **snapshot** de `title` e `unit_price`. `paid_at` = confirmação do pagamento (também em `AWAITING_STOCK`).
- Pagamento aprovado só é confirmado se o valor bate com o total; as chaves são reservadas na mesma transação (tudo ou nada).

---

## 5. Usuários e dados de auth (store-service)

### 5.1 Tabelas

**users**: `id` (UUID), `email` (único, normalizado: `trim` + minúsculas), `password_hash` (BCrypt), `role` (`ADMIN` | `SUPER_ADMIN`; no máximo um `SUPER_ADMIN`, índice único parcial), `enabled`, `email_verified_at`, `failed_attempts`, `locked_until`, `last_login_at`, `tokens_valid_after`, `created_at`, `updated_at`.

**refresh_tokens**: `id`, `family_id`, `user_id`, `token_hash` (único, SHA-256), `created_at`, `expires_at`, `revoked_at`, `replaced_by`, `user_agent`, `ip`.

**one_time_tokens** (verificação de e-mail, reset de senha, convite): `id`, `user_id`, `token_hash` (único), `purpose` (`VERIFY_EMAIL` | `RESET_PASSWORD` | `ADMIN_INVITE`), `created_at`, `expires_at`, `used_at`.

**Índices** (sem duplicar os das constraints únicas): `users.email` único; `refresh_tokens`: `token_hash` único, `user_id`, `family_id`, `expires_at`; `one_time_tokens`: `token_hash` único, `user_id`, `expires_at`.

### 5.2 Como um admin nasce

- **Sem cadastro público.**
- O **super usuário** (`SUPER_ADMIN`) convida por e-mail: cria o usuário com role `ADMIN` (`enabled = true`, sem senha utilizável, `email_verified_at` nulo), gera token `ADMIN_INVITE` (48 h, uso único) e publica o evento de e-mail. O convidado define a senha pelo token, o que também marca o e-mail como verificado. Convidados são sempre `ADMIN`.
- Convidar um e-mail que já existe: `409`: o painel é só para admins, revelar a existência ali não é vazamento relevante.
- **Roles:** `SUPER_ADMIN` está acima de `ADMIN`: pode tudo o que um `ADMIN` pode e, só ele, convidar admins. Existe um único `SUPER_ADMIN`.
- **Seed do super usuário** (`BootstrapAdmin`, a cada start do store), a partir de `BOOTSTRAP_ADMIN_EMAIL` e `BOOTSTRAP_ADMIN_PASSWORD`:
  - o e-mail não existe e ainda não há `SUPER_ADMIN` → cria o `SUPER_ADMIN` (BCrypt, política de senha, `email_verified_at = now`);
  - o e-mail é de um `ADMIN` e ainda não há `SUPER_ADMIN` → promove (senha intocada);
  - o e-mail já é o `SUPER_ADMIN` → nada; **a senha nunca é sobrescrita** (trocar `BOOTSTRAP_ADMIN_PASSWORD` depois não tem efeito: use "esqueci minha senha");
  - outro usuário já é o `SUPER_ADMIN` → nada, erro no log (trocar o super usuário é operação manual);
  - variáveis ausentes ou senha fraca → aviso/erro no log, sem valores, e nada é criado. Nunca logar a senha.

### 5.3 Tokens de uso único

Mesma tabela, armazenados só em hash (SHA-256), uso único (`used_at`), expiração de **15 min** (`VERIFY_EMAIL`, `RESET_PASSWORD`) e **48 h** (`ADMIN_INVITE`). Gerar um novo do mesmo tipo para o usuário invalida os anteriores.

Links dos e-mails (gerados com `DOMAIN`):

| Tipo             | Link                                            |
| ---------------- | ----------------------------------------------- |
| `VERIFY_EMAIL`   | `/admin/validar-email?token=...`                |
| `RESET_PASSWORD` | `/admin/redefinir-senha?token=...`              |
| `ADMIN_INVITE`   | `/admin/redefinir-senha?token=...&tipo=convite` |

Os e-mails de auth saem pelo evento `AuthEmailEvent` (exchange `auth.emails`, fila `auth.emails.notification`, com retentativas e DLQ como em `order.events`), publicado depois do commit: `{ eventId, type, to, link, expiresAt, occurredAt }`, com `type` = `ADMIN_INVITE` | `VERIFY_EMAIL` | `RESET_PASSWORD` | `PASSWORD_CHANGED` | `STOCK_ALERT` (Fase 4, para cada admin ativo, link para `/admin/chaves`), e `details` opcional (`STOCK_ALERT`: `orderReference`, `missing`). O link leva o token (vida curta, uso único); nunca senha ou hash, e o link nunca vai para o log. Chave de idempotência do e-mail: `auth/{eventId}`.

### 5.4 Política de senha

Mínimo 8, máximo 16; pelo menos 1 minúscula (`a-z`), 1 maiúscula (`A-Z`), 1 dígito e 1 caractere especial. **Especial = qualquer caractere que não seja letra ASCII, dígito ou espaço** (regex `[^A-Za-z0-9\s]`), igual no store e no web. Validação centralizada (um validador no store, `lib/admin/password.ts` no web), mensagens em pt-BR.

---

## 6. Autenticação

### 6.1 Princípios

- Spring Security **stateless**; o store valida `Authorization: Bearer`. CSRF desabilitado no store porque a API é Bearer-only (o CSRF do navegador é tratado no BFF, §7.2).
- O navegador **nunca** fala com os endpoints de auth do store: tudo passa pelo BFF.

### 6.2 Tokens

- **accessToken:** JWT **RS256**, 15 min, header com `kid`. Claims: `sub` (id do usuário), `roles` com as roles implícitas (`["ADMIN"]` ou `["SUPER_ADMIN", "ADMIN"]`, para quem só confere `ADMIN`, como o proxy do web, deixar o super usuário passar), `jti`, `iss`, `aud`, `iat`, `exp`. **Sem e-mail ou nome** no token: dados do usuário vêm de `GET /me`.
- **refreshToken:** opaco, aleatório de **256 bits** (base64url), 30 dias. Só o `token_hash` (SHA-256) é salvo.
- O filtro rejeita access token cuja `iat` seja anterior a `users.tokens_valid_after`, ou cujo usuário esteja desabilitado (revogação imediata ao trocar senha, sair de todos os dispositivos ou desativar).
- Precisão: o `iat` do JWT tem precisão de segundos. Ao revogar (troca/redefinição de senha, sair de todos os dispositivos), `tokens_valid_after` recebe o **próximo segundo inteiro**, e a regra é `iat < tokens_valid_after` → rejeita; assim, todo token emitido até aquele instante cai. O par novo da troca de senha nasce com `iat = tokens_valid_after` (até 1 s no futuro) e passa na checagem.
- O filtro lê o usuário a cada requisição autenticada e usa a role **do banco** (não a do claim), então mudança de role também vale na hora.

### 6.3 Rotação de refresh token

- Cada uso gera um token novo na mesma `family_id` e marca o anterior com `revoked_at` e `replaced_by`.
- **Atômico:** `UPDATE refresh_tokens SET revoked_at = now() WHERE id = ? AND revoked_at IS NULL`; só prossegue se afetou 1 linha.
- **Janela de tolerância de 15 s:** se o token recém-rotacionado for reapresentado dentro da janela (abas ou requisições paralelas), devolve o token sucessor sem acionar alarme.
- **Reuse detection:** reuso fora da janela revoga **toda a família** e responde `401` com `code = REFRESH_REUSE_DETECTED`.
- Registra `user_agent` e `ip` (o IP real do cliente, ver §6.4).
- Tokens revogados são mantidos até expirar (necessários para a detecção).
- **Devolver o sucessor:** o banco só tem o hash, então o valor do sucessor fica em memória durante a janela, na instância que fez a rotação. Se a reapresentação chegar a **outra** instância, ela entrega ao chamador um token novo da mesma família (irmão), sem alarme. Na janela, o sucessor precisa estar ativo: se a família foi encerrada (logout) nesse meio-tempo, a resposta é `REFRESH_TOKEN_INVALID`.
- Limpeza: `@Scheduled(cron = "0 0 3 * * *", zone = "America/Bahia")` exclui refresh tokens com `expires_at` vencido e one-time tokens cujo `expires_at` ou `used_at` passou há mais de 7 dias. Usa **ShedLock** (JDBC, tabela `shedlock`, hora do banco) para rodar uma vez só com várias instâncias.

### 6.4 Segurança de login

- **Rate limiting** (Bucket4j, em memória, atrás de uma interface para trocar por Redis depois) em login, "esqueci a senha" e reenvio de verificação, **por IP e por e-mail**. Limites: login 10/min por IP e 5/min por e-mail; "esqueci" e reenvio 3 a cada 15 min por e-mail e 10 a cada 15 min por IP. Estouro: `429`, `code = RATE_LIMITED`.
- **IP do cliente atrás do BFF:** o BFF repassa `X-Forwarded-For` (IP do navegador) e `User-Agent`, junto com `X-Bff-Api-Key` (`BFF_API_KEY`). O store só usa `X-Forwarded-For` quando a chave confere; sem ela, usa o IP da conexão. Sem isso, todo usuário cai no mesmo balde (o IP do servidor Next). Em produção, o proxy reverso na frente do Next precisa **sobrescrever** `X-Forwarded-For` (não acrescentar ao que o navegador mandou).
- O rate limit em memória conta por instância: com N instâncias do store, o limite efetivo é N vezes maior até a troca por Redis.
- **Bloqueio:** 5 tentativas falhas bloqueiam por 15 min (`failed_attempts`, `locked_until`); zera no sucesso.
- **Mensagens de login genéricas:** senha errada, e-mail inexistente, conta bloqueada, desabilitada ou não verificada respondem todas `401`, `code = INVALID_CREDENTIALS`, "E-mail ou senha inválidos."
- **"Esqueci minha senha" e reenvio de verificação:** sempre a mesma resposta (`204`) e tempo de resposta semelhante, exista o e-mail ou não. O envio é assíncrono (evento) para o tempo não denunciar.

### 6.5 Endpoints de auth (store-service)

Prefixo `/api/admin/auth`. Públicos (permitAll): `login`, `refresh`, `logout`, `forgot-password`, `reset-password`, `accept-invite`, `verify-email`, `resend-verification`. Demais: Bearer.

| Método | Rota                     | Corpo                              | Resposta                                                                         |
| ------ | ------------------------ | ---------------------------------- | -------------------------------------------------------------------------------- |
| POST   | `/login`                 | `{ email, password }`              | `200 { accessToken, refreshToken, accessTokenExpiresIn, refreshTokenExpiresIn }` |
| POST   | `/refresh`               | `{ refreshToken }`                 | `200` (mesmo corpo do login)                                                     |
| POST   | `/logout`                | `{ refreshToken }`                 | `204` (revoga a família deste dispositivo)                                       |
| POST   | `/logout-all`            | —                                  | `204` (revoga todas as famílias + `tokens_valid_after = now`)                    |
| GET    | `/me`                    | —                                  | `200 { id, email, role, emailVerified, lastLoginAt }`                            |
| POST   | `/verify-email`          | `{ token }`                        | `204`                                                                            |
| POST   | `/resend-verification`   | `{ email }`                        | `204` sempre                                                                     |
| POST   | `/forgot-password`       | `{ email }`                        | `204` sempre                                                                     |
| POST   | `/reset-password`        | `{ token, newPassword }`           | `204`                                                                            |
| POST   | `/accept-invite`         | `{ token, newPassword }`           | `204` (define senha + `email_verified_at`)                                       |
| POST   | `/change-password`       | `{ currentPassword, newPassword }` | `200` com **novo par de tokens** da sessão atual                                 |
| POST   | `/api/admin/invitations` | `{ email }`                        | `201` (só `SUPER_ADMIN`; convidado é `ADMIN`)                                    |

Trocar ou redefinir senha: atualiza `tokens_valid_after`, revoga **todos** os refresh tokens do usuário e dispara o e-mail "sua senha foi alterada". Na troca de senha, o store devolve um par novo para a sessão atual não cair (as outras caem).

### 6.6 Códigos de erro

| `code`                      | Status | Quando                                                                                                         |
| --------------------------- | ------ | -------------------------------------------------------------------------------------------------------------- |
| `INVALID_CREDENTIALS`       | 401    | Login recusado (qualquer motivo)                                                                               |
| `TOKEN_EXPIRED`             | 401    | Access token com assinatura válida, mas vencido (entry point customizado: o padrão do Spring não manda `code`) |
| `TOKEN_INVALID`             | 401    | Sem token, assinatura/`iss`/`aud` inválidos                                                                    |
| `TOKEN_REVOKED`             | 401    | `iat < tokens_valid_after` ou usuário desabilitado                                                             |
| `REFRESH_REUSE_DETECTED`    | 401    | Reuso de refresh fora da janela (família revogada)                                                             |
| `REFRESH_TOKEN_INVALID`     | 401    | Refresh desconhecido, vencido ou revogado                                                                      |
| `INVALID_TOKEN`             | 400    | Token de uso único inválido, vencido ou já usado                                                               |
| `INVALID_CURRENT_PASSWORD`  | 400    | Troca de senha com a senha atual errada                                                                        |
| `VALIDATION_FAILED`         | 400    | Bean Validation (inclui política de senha), com `errors`                                                       |
| `RATE_LIMITED`              | 429    | Rate limit                                                                                                     |
| `EMAIL_TAKEN`               | 409    | Convite para e-mail já cadastrado                                                                              |
| `OUT_OF_STOCK`              | 409    | Carrinho ou checkout com produto sem chave disponível                                                          |
| `LICENSE_KEY_NOT_REVOCABLE` | 409    | Revogar chave que não está `AVAILABLE`                                                                         |
| `IMPORT_CONFLICT`           | 409    | Importação concorrente inseriu a mesma chave no mesmo produto (repetir a importação)                           |

### 6.7 Autorização (regra 401/404)

- Sem token, ou token inválido/vencido/revogado → `401` com `code`.
- Token válido sem a role exigida → **`404`** (não revela que a rota existe).
- `/api/admin/invitations/**` exige `SUPER_ADMIN` (um `ADMIN` recebe o mesmo 404 de rota oculta); o resto de `/api/admin/**` exige `ADMIN` (o `SUPER_ADMIN` tem as duas authorities, lidas do banco a cada requisição); `/internal/**` exige `INTERNAL`; o resto segue a lista de rotas públicas da loja; `anyRequest().denyAll()`.
- As rotas públicas de auth ignoram o header `Authorization` (um access token vencido enviado junto não vira 401).
- Swagger (`/v3/api-docs/**`, `/swagger-ui/**`) só é público com `store-service.api-docs-public=true`, ligado no perfil `development`; em produção cai no `denyAll`.

---

## 7. Web: área `/admin` e BFF

### 7.1 Cookies

`accessToken` (Max-Age = vida do JWT, 15 min) e `refreshToken` (30 dias): `httpOnly`, `SameSite=Lax`, `Path=/`, `Secure` conforme `ADMIN_COOKIE_SECURE`. **Nada em localStorage/sessionStorage.** `REFRESH_REUSE_DETECTED` ou refresh inválido: apaga os cookies e manda para `/admin`.

### 7.2 BFF (`/api/admin/**`)

- O navegador só chama o BFF; o BFF chama o store com `Authorization: Bearer` lido do cookie, repassando `X-Forwarded-For`, `User-Agent` e `X-Bff-Api-Key` (§6.4).
- Toda rota não-GET exige `Sec-Fetch-Site: same-origin` (ou, sem ele, `Origin` igual a `APP_ORIGIN`).
- Cliente server-side (`callStoreAsAdmin`): em `401 TOKEN_EXPIRED` faz **um** refresh e **um** retry.
- Rotas protegidas do painel usam `adminRoute()` (`lib/admin/bff.ts`): checagem de origem, checagem de ADMIN e tradução de erros do store para pt-BR.
- `GET /api/admin/auth/session`: `expiresAt`, `issuedAt` e dados do usuário vindos de `GET /me` (nunca o token).

### 7.3 `proxy.ts`

- Matcher: `/admin/:path*` e `/api/admin/:path*`. Header `X-Robots-Tag: noindex, nofollow` em tudo; `metadata.robots` noindex em `/admin`.
- Públicas: `/admin`, `/admin/esqueci-minha-senha`, `/admin/validar-email`, `/admin/redefinir-senha` e os handlers de auth públicos.
- Página protegida sem sessão ou sem ADMIN → **rewrite para o 404 real** (nunca 401, nunca redirect que revele a rota). BFF protegido sem sessão → `401` JSON com `code`.
- Access expirado + refresh válido → renova no proxy, grava os cookies na resposta **e** reescreve o header `cookie` da requisição.
- JWT validado com `jose` (RS256, chave pública, `exp`, `iss`, `aud`, role). O proxy não é a única barreira: handlers e layout do painel verificam de novo. A revogação por `tokens_valid_after` só é vista pelo store; o painel cai na primeira chamada de dados.
- Admin autenticado em `/admin` → redirect para `/admin/painel`.

### 7.4 Corrida no refresh

- Servidor: single-flight por refresh token (Map em `globalThis`), resultado guardado por **15 s**, igual à janela do store. Entre instâncias do Next, a rede de segurança é a janela de tolerância do store.
- Navegador: `SessionKeeper` renova em ~80% da vida do token, uma aba por vez (Web Locks; fallback BroadcastChannel). `adminFetch` faz um refresh e uma repetição em `401 TOKEN_EXPIRED`; só redireciona se o refresh falhar.

### 7.5 Telas

| Rota                                           | Conteúdo                                       |
| ---------------------------------------------- | ---------------------------------------------- |
| `/admin`                                       | Login                                          |
| `/admin/esqueci-minha-senha`                   | Pedido de reset                                |
| `/admin/validar-email?token=`                  | Valida e mostra o resultado; reenvio se falhar |
| `/admin/redefinir-senha?token=[&tipo=convite]` | Reset de senha ou aceite de convite            |
| `/admin/painel`                                | Início do painel                               |
| `/admin/conta`                                 | Trocar senha (senha atual + nova)              |
| `/admin/produtos`, `/novo`, `/[id]/editar`     | Produtos (§8.1)                                |
| `/admin/vendas`, `/[id]`                       | Vendas (§8.2)                                  |
| `/admin/chaves?produto=&status=&pagina=`       | Chaves de licença (§8.4)                       |

Estados de loading, vazio e erro em toda tela de dados; filtros e página na URL.

---

## 8. Painel: produtos e vendas (store-service)

### 8.1 Produtos — `/api/admin/products` (ADMIN)

- `GET` paginado (`page`, `size` 1–100, ordem por nome), busca `q` (nome ou slug, sem diferenciar maiúsculas, `%` e `_` literais), filtro `active`.
- `GET /{id}`, `POST` (201 + `Location`), `PUT /{id}`, `DELETE /{id}` (204).
- Campos: `slug` (`^[a-z0-9]+(?:-[a-z0-9]+)*$`, ≤100), `name` (≤256), `description` (≤2000, opcional), `price` (> 0, 2 casas), `imageUrl` (http/https, ≤500, opcional). `active` é só leitura (despublicar está fora do escopo atual).
- **Exclusão = soft delete** (`deleted_at`). Excluído some do catálogo, da busca e do painel (`404`); pedidos, carrinhos e chaves continuam referenciando o produto. Sem `@SQLRestriction`: o filtro é explícito nos repositórios, porque o carrinho precisa enxergar o produto excluído.
- `slug` único só entre não excluídos (índice único parcial). Slug em uso → `409`.
- Editar preço não altera pedidos (snapshot); altera carrinhos (preço atual).

### 8.2 Vendas — `/api/admin/orders` (ADMIN, somente leitura)

- `GET`: paginado, sempre `created_at DESC`; filtros `status` e período `from`/`to` (`AAAA-MM-DD`, inclusivos, **dias do horário de Brasília**, `America/Sao_Paulo`). Resposta com `totalElements`. `from > to` → `400`.
- `GET /{id}`: itens (snapshot), total, status, datas, comprador (só e-mail), status do pagamento conhecido pelo store (`payment_status`, vindo de evento; **não** consulta o payment-service). Não expõe `cartId` nem o `publicToken` completo (só o código curto de 8 caracteres).
- Índices: `orders (created_at DESC)` e `orders (status, created_at DESC)`.

### 8.3 Página genérica

`{ content, page, size, totalElements, totalPages }` (`PageResponse`).

### 8.4 Chaves de licença (Fase 4)

**Tabela `license_keys`** (V10, recriada): `id`, `product_id`, `key_ciphertext`, `key_nonce` (12 bytes, único), `key_fingerprint`, `key_last4`, `status` (`AVAILABLE` | `RESERVED` | `DELIVERED` | `REVOKED`), `order_item_id`, `unit_index`, `created_at`, `created_by` (usuário, `ON DELETE SET NULL`), `reserved_at`, `delivered_at`, `revoked_at`. Únicos: `(product_id, key_fingerprint)` e `(order_item_id, unit_index)`. Índice parcial das `AVAILABLE` por `(product_id, created_at)`.

- **Criptografia:** AES/GCM/NoPadding, chave de 256 bits (`LICENSE_KEY_ENCRYPTION_KEY`), nonce aleatório de 12 bytes por chave, tag de 128 bits junto do ciphertext, **AAD = id da chave** (UUID em texto). O id é gerado antes de cifrar.
- **Fingerprint:** HMAC-SHA256 (hex) da chave com `LICENSE_KEY_FINGERPRINT_SECRET`. Duplicata = mesmo fingerprint no mesmo produto, **em qualquer status** (uma chave revogada não volta).
- **Mascaramento:** `••••` + `key_last4`. A chave completa nunca volta ao navegador; o store só cifra (decifrar é só no notification-service).
- **Uma chave por unidade:** `order_item_id` sozinho não é único (um item com quantidade 2 recebe 2 chaves); a idempotência é `(order_item_id, unit_index)`, `unit_index` de 1 a `quantity`. _(Divergência declarada do pedido "order_item_id único".)_

**Endpoints** `/api/admin/license-keys` (ADMIN, regra 401/404, Swagger):

| Método | Rota                              | O que faz                                                                                                     |
| ------ | --------------------------------- | ------------------------------------------------------------------------------------------------------------- |
| GET    | `?productId=&status=&page=&size=` | Chaves do produto, mascaradas, mais novas primeiro, com status e pedido (id + código)                         |
| GET    | `/stock`                          | Por produto não excluído: `available`, `reserved`, `delivered`, `revoked`                                     |
| POST   | `/import`                         | `{ productId, content }` → `{ imported, duplicates, invalid, duplicateLines, invalidLines, ordersFulfilled }` |
| POST   | `/{id}/revoke`                    | `AVAILABLE → REVOKED`; outro status → `409 LICENSE_KEY_NOT_REVOCABLE`                                         |

- **Importação:** uma chave por linha ou CSV (primeira coluna; aspas e BOM tratados; cabeçalho na linha 1 ignorado). Válida = 5–200 caracteres ASCII visíveis sem espaço. Máx. 10.000 linhas e 1 MB. Até 50 números de linha por lista na resposta. Produto excluído/inexistente → 404. Depois de importar, atende os pedidos `AWAITING_STOCK`.

**Alocação** (no consumo de `payment.events` `APPROVED`, na transação que confirma o pagamento, com o pedido travado `FOR UPDATE`):

1. Trava as linhas dos produtos do pedido que ainda têm unidade sem chave (`FOR UPDATE`, em ordem de id): alocações do **mesmo produto** rodam uma de cada vez, então "tem estoque?" tem resposta exata. Depois, para cada item, trava as `AVAILABLE` mais antigas (`ORDER BY created_at, id ... FOR UPDATE SKIP LOCKED LIMIT n`). Ordem fixa dos locks: pedido → produtos → chaves.
2. Faltou para qualquer item → nenhuma reserva, pedido `AWAITING_STOCK`, e-mail "estamos preparando" ao cliente e `STOCK_ALERT` a todos os admins ativos.
3. Tudo disponível → `RESERVED` (`order_item_id`, `unit_index`, `reserved_at`), pedido `PAID`, evento v2 com as chaves cifradas.
4. Reprocessar (webhook repetido, mensagem reentregue) não aloca de novo: pedido já confirmado é ignorado, e o banco recusa uma segunda chave para a mesma unidade.

**AWAITING_STOCK:** atendido automaticamente depois de cada importação e por um job a cada 5 min (ShedLock `awaiting-stock`), em ordem de `paid_at`, uma transação por pedido; um pedido que ainda não cabe não bloqueia os outros. Pedido estornado enquanto espera não é atendido.

**Entrega** (`order.events`, `OrderStatusChangedEvent` **v2**): `{ schemaVersion: 2, orderId, publicToken, status, payerEmail, total, licensesIssued, items: [{ orderItemId, title, quantity }], licenses: [{ licenseKeyId, orderItemId, productId, title, unitIndex, algorithm: "AES-256-GCM", ciphertext, nonce }], occurredAt }` (base64). `licenses` só em `PAID`. O notification-service decifra, envia (`order-paid/{orderId}`) e chama `POST /internal/orders/{orderId}/licenses/delivered` `{ licenseKeyIds }` → `RESERVED → DELIVERED` (idempotente, só chaves do pedido). Falha no envio = não marca entregue (retry). Chave que não decifra = retry e DLQ. Evento v1 ou sem chaves = e-mail "estamos preparando". Versão maior que 2 = DLQ (não adivinha campos). O e-mail com chaves nunca é logado, nem em `development`.

**Fora do escopo:** reenvio de chaves pelo painel, rotação de `LICENSE_KEY_ENCRYPTION_KEY`, revogar chaves de pedido estornado.

---

## 9. Fora do escopo atual

Despublicar produto, cancelar venda, reenvio de chaves pelo painel, rotação da chave de criptografia, gestão de usuários além do convite.
