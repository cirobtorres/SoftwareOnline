# FASES — estado do projeto

Atualize este arquivo no fim de cada fase: status, o que entrou (arquivos, migrations) e pendências.
Status possíveis: **planejada**, **entregue** (código gerado, ainda não aplicado ou testado), **aplicada** (no repositório, build e testes ok).

Última verificação: **2026-11-27**, no zip `softwareonline-latest` enviado nessa data (Fases 0–3 aplicadas).

| Fase | Escopo                                                    | Status                                                                  |
| ---- | --------------------------------------------------------- | ----------------------------------------------------------------------- |
| 0    | Loja (guest checkout), pagamento, e-mails, chaves         | **aplicada**                                                            |
| 1    | store-service: usuários, auth, tokens                     | **entregue** — aplicar, rodar os testes e os testes manuais             |
| 2    | web: área `/admin`, BFF, `proxy.ts`, cookies              | **aplicada**; os 7 ajustes pendentes foram **entregues** com a Fase 1   |
| 3    | Produtos e vendas no painel                               | **aplicada** (migrations incorporadas em V1/V3, ver abaixo)             |
| 4    | Chaves de licença: cifra, painel, entrega, AWAITING_STOCK | **entregue** (2026-11-27) — aplicar, gerar os segredos, rodar os testes |

---

## Migrations do store-service

| Versão | Conteúdo                                                                          | Fase  | Status             |
| ------ | --------------------------------------------------------------------------------- | ----- | ------------------ |
| V1     | `products` + `deleted_at`, slug único parcial, índice por nome (Fase 3)           | 0 + 3 | aplicada (editada) |
| V2     | `carts`, `cart_items`                                                             | 0     | aplicada           |
| V3     | `orders`, `order_items` (snapshot) + índices do painel de vendas (Fase 3)         | 0 + 3 | aplicada (editada) |
| V4     | `license_keys`                                                                    | 0     | aplicada           |
| V5     | `users`                                                                           | 1     | entregue           |
| V6     | `refresh_tokens`                                                                  | 1     | entregue           |
| V7     | `one_time_tokens`                                                                 | 1     | entregue           |
| V8     | `shedlock`                                                                        | 1     | entregue           |
| V9     | role `SUPER_ADMIN` + no máximo um super usuário                                   | 1     | entregue           |
| V10    | `license_keys` recriada cifrada (fingerprint, unidade, status) + `AWAITING_STOCK` | 4     | entregue           |

**Decisão de 2026-11-24:** o soft delete e os índices da Fase 3 foram incorporados na V1 e na V3 em vez de virarem migrations novas. Isso só é permitido porque ainda não existe banco de produção (SPEC §2). Todo banco de desenvolvimento precisa ser recriado (`docker compose down -v`). A partir da primeira implantação em produção, nenhuma migration aplicada pode ser editada. A próxima migration é a **V11**.

---

## Fase 0 — base

Aplicada. Loja pública com carrinho, checkout repetível, pedido com snapshot, Mercado Pago (payment-service), eventos `payment.events`/`order.events`, e-mails (notification-service), estoque de chaves com `FOR UPDATE SKIP LOCKED`.

## Fase 1 — usuários, auth e tokens

**Entregue** em 2026-11-24, conforme SPEC §5 e §6. Não compilada nem testada no ambiente de geração (sem acesso ao Maven Central).

Entrou:

- **store-service**
  - Migrations V5–V8. Dependências: Bucket4j 8.20.0 (`bucket4j_jdk17-core`), ShedLock 7.9.0 (`shedlock-spring`, `shedlock-provider-jdbc-template`).
  - Domínio: `User`, `UserRole`, `RefreshToken`, `OneTimeToken`, `TokenPurpose`; repositórios com os UPDATEs atômicos (falha de login, rotação, uso único).
  - Segurança: `StoreSecurityConfiguration` com resource server RS256 (`JwtConfiguration`, `RsaKeys`), `ExpiryValidator` (→ `TOKEN_EXPIRED`), `RevocationAwareJwtConverter` (`tokens_valid_after`, `enabled`, role do banco), `SecurityProblemHandlers` (401 com `code`, 404 sem a role), `BearerTokenResolver` que ignora as rotas públicas, BCrypt 12.
  - Serviços (`service/auth`): `AuthService`, `InvitationService`, `RefreshTokenService` (rotação + janela de 15 s + reuso), `OneTimeTokenService`, `AccessTokenIssuer`, `BootstrapAdmin`, `TokenCleanupJob` (ShedLock), `ClientInfoResolver`, `RateLimiter`/`InMemoryRateLimiter`, `MinimumDuration` (tempo de resposta mínimo de 400 ms em "esqueci" e reenvio).
  - API: `AuthController` (`/api/admin/auth/**`) e `InvitationController` (`/api/admin/invitations`); `StoreException` com `code`; `PasswordPolicy` + `@StrongPassword`.
  - Evento `AuthEmailEvent` → exchange `auth.emails`.
  - Testes: `PasswordPolicyTest`, `InMemoryRateLimiterTest`, `JwtRoundTripTest`, `RevocationAwareJwtConverterTest`, `AuthServiceTest`, `BootstrapAdminTest`, `AuthDataJpaTest` (bloqueio, rotação, janela, reuso, uso único, limpeza). `StoreServiceApplicationTests` ganhou um par de chaves descartável.
- **notification-service:** consumidor `authEmails` (fila `auth.emails.notification`, retentativas + DLQ) e os 4 e-mails (convite, verificação, redefinição, "senha alterada"). Teste: `AuthEmailTemplatesTest`.
- **Raiz:** `.env.example` (JWT, `BFF_API_KEY`, bootstrap, comandos para gerar as chaves), `docker-compose.yaml` (variáveis novas do store), README com a seção de auth.

**Super usuário (2026-11-25):** nova role `SUPER_ADMIN` acima de `ADMIN` (V9). O `BootstrapAdmin` passou a garantir a cada start que o super usuário de `BOOTSTRAP_ADMIN_*` exista (cria ou promove; nunca sobrescreve a senha; nunca cria um segundo). Só o `SUPER_ADMIN` convida admins. Claim `roles` com as roles implícitas. SPEC §5.1, §5.2, §6.2, §6.5 e §6.7.

**Correções (2026-11-25):** `AuthDataJpaTest` e `AuthEmailTemplatesTest` corrigidos; `RefreshTokenService` grava o token na hora (`saveAndFlush`); o BFF passa a registrar a causa real quando o store está inacessível e usa `127.0.0.1` como padrão de `STORE_SERVICE_URL`.

**Pendências:**

1. Rodar `./mvnw test` no store-service e no notification-service.
2. Gerar as chaves em `secrets/` (README raiz), definir `BFF_API_KEY` (store e web), `BOOTSTRAP_ADMIN_*` e recriar o banco de dev.
3. Testes manuais: ver "Testes manuais da Fase 1" abaixo.
4. `BOOTSTRAP_ADMIN_PASSWORD` só é usada na criação do super usuário: depois, pode sair do ambiente (o e-mail pode ficar).

### Testes manuais da Fase 1

- Super usuário: start com banco vazio cria o `SUPER_ADMIN` (log sem a senha); segundo start não faz nada; mudar `BOOTSTRAP_ADMIN_PASSWORD` não altera a senha; um `ADMIN` recebe 404 em `POST /api/admin/invitations`.
- Login: senha errada 5× bloqueia por 15 min com a mesma mensagem genérica; 11 tentativas em 1 min do mesmo IP → 429.
- Várias abas com access token de 1–2 min (`security.auth.access-token-ttl`): uma aba renova por vez, sem 401 visível.
- Reuso: refazer `/refresh` com um refresh token antigo depois de 15 s → `REFRESH_REUSE_DETECTED`, família inteira derrubada.
- Trocar a senha: a aba atual continua logada; outro navegador cai na primeira chamada; chega o e-mail "senha alterada".
- "Sair de todos os dispositivos": todas as sessões caem, inclusive a atual.
- Convite (como super usuário): `POST /api/admin/invitations` → e-mail com link 48 h → definir senha → login como `ADMIN`.
- "Esqueci minha senha" com e-mail inexistente responde igual (204, ~400 ms) e não envia nada.

## Fase 2 — área `/admin` no web

**Aplicada** (`npm run build` e `npm run lint` ok). Os 7 ajustes pendentes foram **entregues** junto com a Fase 1:

1. `/api/admin/auth/session` busca o usuário em `GET /me`.
2. Toda chamada ao store repassa `X-Forwarded-For`, `User-Agent` e `X-Bff-Api-Key` (`lib/admin/client-info.ts`, `lib/admin/store-http.ts`).
3. Single-flight com 15 s (`lib/admin/refresh.ts`), comentário e README corrigidos.
4. `JWT_PUBLIC_KEY` no formato do SPEC (base64 de DER SPKI; PEM também aceito) em `lib/admin/config.ts`.
5. Troca de senha grava o par novo devolvido pelo store.
6. Contrato alinhado ao SPEC: `STORE_AUTH.me`, códigos de erro, reset/convite mandam só `{ token, newPassword }`, sign-out sem access token, política de senha do store repassada ao formulário.
7. Testes manuais: os da Fase 1, acima.

**Pendência:** `npm run build` e `npm run lint` depois de aplicar.

## Fase 3 — produtos e vendas no painel

**Aplicada** (código no repositório e `AdminProductServiceTest` corrigido: `delete(any())` era ambíguo). Migrations incorporadas em V1/V3 (ver acima).

## Fase 4 — chaves de licença

**Entregue** em 2026-11-27, conforme SPEC §8.4. Não compilada nem testada no ambiente de geração (sem Maven Central); `.tsx` sem checagem de tipos.

Decisões (declaradas, sem perguntar):

- **V10 apaga e recria `license_keys`** (a antiga era texto puro; não há produção). Chaves de dev precisam ser reimportadas pelo painel.
- **Uma chave por unidade:** único em `(order_item_id, unit_index)` em vez de `order_item_id` sozinho.
- **Chaves cifradas no evento `order.events` v2** (antes iam por `GET /internal/orders/{id}/licenses`, que **nunca existiu** no store: a entrega estava quebrada). Regra do SPEC §1 mudou de "nunca no RabbitMQ" para "nunca em texto puro".
- **RESERVED → DELIVERED** pelo callback `POST /internal/orders/{id}/licenses/delivered` depois do e-mail.
- **AWAITING_STOCK** atendido depois de cada importação e por job de 5 min; alerta `STOCK_ALERT` via `auth.emails`.
- Rotas em `/api/admin/license-keys` (convenção do projeto), telas em `/admin/chaves`.

Entrou:

- **store-service:** V10; `LicenseKey` (Persistable, id antes de cifrar), `LicenseKeyStatus`; `LicenseKeyCipher`, `LicenseKeyFingerprinter`, `LicenseKeyProperties`/`LicenseKeyConfiguration` (falha no start sem os segredos); `LicenseAllocator`, `LicenseStock`, `LicenseKeyImportService`, `AdminLicenseKeyService`, `AwaitingStockFulfiller`, `AwaitingStockService` (ShedLock), `StockAlertNotifier`; `AdminLicenseKeyController` (Swagger); callback em `InternalOrderController`; `OrderService`, `CartService`, `ProductController`, `ProductResponse.available`, `CartResponse` com estoque; `OrderStatusChangedEvent` v2; `AuthEmailEvent.details`; exceções `OutOfStock`, `LicenseKeyNotFound`, `LicenseKeyNotRevocable`, `LicenseImportConflict`, `LicenseImportTooLarge`. Removidos: `LicenseService`, `OrderLicensesResponse`, `OrderNotPaidException`.
- **Testes do store:** `LicenseKeyCryptoTest`, `LicenseKeyImportDataJpaTest`, `LicenseAllocationDataJpaTest` (unidade, idempotência, falta de estoque → atendimento, revogação, entrega, mascaramento), `LicenseConcurrencyDataJpaTest` (transações reais em paralelo, `SKIP LOCKED`); ajustes em `AdminQueriesDataJpaTest`, `DeletedProductInCartTest`, `StoreServiceApplicationTests`.
- **notification-service:** `LicenseKeyDecryptor`, `LicenseConfiguration`, `DeliveredLicense`, evento v2, `StoreClient.markDelivered`, e-mail `STOCK_ALERT`, `Email.secret` (corpo com chaves nunca logado); removido `dto/OrderLicenses`. Testes `LicenseKeyDecryptorTest`, `NotificationServiceTest`; ajustes em `AuthEmailTemplatesTest` e no teste de contexto.
- **web:** `/admin/chaves` (estoque por produto, importação colando ou CSV, resultado "X importadas, Y duplicadas, Z inválidas", lista mascarada paginada com filtro, revogar), BFF `app/api/admin/license-keys/**`, item "Chaves" no menu, "Indisponível" no catálogo, `AWAITING_STOCK` na página do pedido e nas vendas.
- **Raiz:** `.env.example`, `docker-compose.yaml` e README (geração com `openssl rand -base64 32`).

**Correção (2026-11-30):** `./mvnw test` acusou 4 falhas.

- **Bug real:** com só `SKIP LOCKED`, um pedido pulava as chaves que outro pedido estava segurando e ia para `AWAITING_STOCK` mesmo havendo estoque. Agora o `LicenseAllocator` trava antes as linhas dos produtos (`ProductRepository.lockForAllocation`), o que serializa a alocação por produto.
- **Testes:** `LicenseConcurrencyDataJpaTest` grava de verdade e a limpeza falhava, deixando chaves que quebravam `LicenseKeyImportDataJpaTest`. A limpeza agora é por SQL nativo, as asserções olham só as chaves do produto do teste, e o H2 dos testes tem `LOCK_TIMEOUT=10000`.

**Pendências:**

1. Gerar `LICENSE_KEY_ENCRYPTION_KEY` e `LICENSE_KEY_FINGERPRINT_SECRET` no `.env` (o mesmo `LICENSE_KEY_ENCRYPTION_KEY` no store e no notification).
2. `./mvnw test` no store e no notification; `npm run build` e `npm run lint` no web.
3. Flyway aplica a V10 sozinho (não precisa `down -v`); reimportar as chaves de dev em `/admin/chaves`.
4. Testes manuais: importar (com duplicadas e inválidas), comprar 2 unidades, conferir o e-mail e o status `DELIVERED`; comprar sem estoque → `AWAITING_STOCK` + alerta → importar → e-mail com as chaves; revogar.

Também fora do escopo atual e candidatos a fases futuras: tela de convite de admin no web (o endpoint existe), desativar usuário, rate limit em Redis.
