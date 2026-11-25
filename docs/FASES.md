# FASES — estado do projeto

Atualize este arquivo no fim de cada fase: status, o que entrou (arquivos, migrations) e pendências.
Status possíveis: **planejada**, **entregue** (código gerado, ainda não aplicado ou testado), **aplicada** (no repositório, build e testes ok).

Última verificação: **2026-11-24**, feita no zip do repositório e no `store-service.zip` enviados nessa data.

| Fase | Escopo                                            | Status                                                                        |
| ---- | ------------------------------------------------- | ----------------------------------------------------------------------------- |
| 0    | Loja (guest checkout), pagamento, e-mails, chaves | **aplicada**                                                                  |
| 1    | store-service: usuários, auth, tokens             | **não aplicada** (ver abaixo)                                                 |
| 2    | web: área `/admin`, BFF, `proxy.ts`, cookies      | **aplicada** (build e lint ok) — com ajustes pendentes que dependem da Fase 1 |
| 3    | Produtos e vendas no painel                       | **entregue** — aplicar depois da Fase 1                                       |
| 4    | Chaves de licença no painel                       | **planejada**                                                                 |

---

## Migrations do store-service

| Versão | Conteúdo                                                   | Fase | Status                                     |
| ------ | ---------------------------------------------------------- | ---- | ------------------------------------------ |
| V1     | `products`                                                 | 0    | aplicada                                   |
| V2     | `carts`, `cart_items`                                      | 0    | aplicada                                   |
| V3     | `orders`, `order_items` (snapshot)                         | 0    | aplicada                                   |
| V4     | `license_keys`                                             | 0    | aplicada                                   |
| V5     | `users`                                                    | 1    | a criar                                    |
| V6     | `refresh_tokens`                                           | 1    | a criar                                    |
| V7     | `one_time_tokens`                                          | 1    | a criar                                    |
| V8     | `shedlock`                                                 | 1    | a criar                                    |
| V9     | soft delete de produtos (`deleted_at`, slug único parcial) | 3    | entregue como `V20`, **renomear para V9**  |
| V10    | índices de `orders` para o painel                          | 3    | entregue como `V21`, **renomear para V10** |

---

## Fase 0 — base

Aplicada. Loja pública com carrinho, checkout repetível, pedido com snapshot, Mercado Pago (payment-service), eventos `payment.events`/`order.events`, e-mails (notification-service), estoque de chaves com `FOR UPDATE SKIP LOCKED`.

## Fase 1 — usuários, auth e tokens (store-service)

**Não aplicada.** Em 2026-11-24, o store-service enviado não tinha migrations além da V4, nem classes de usuário, JWT, BCrypt, Bucket4j ou ShedLock. O `StoreSecurityConfiguration` não configura o resource server: `/api/admin/**` exige `ADMIN`, mas nenhum token é validado. O `.env.example` já tem `JWT_KEY_ID`.

A implementar conforme SPEC §5 e §6, incluindo:

- `StoreSecurityConfiguration`: resource server com `JwtDecoder` RS256 (chave pública + `iss` + `aud`), conversor de `roles` para authorities, filtro de `tokens_valid_after`/`enabled`, entry point que responde `TOKEN_EXPIRED`/`TOKEN_INVALID`/`TOKEN_REVOKED`, permitAll das rotas públicas de auth, regra 401/404 (§6.7).
- Confiança em `X-Forwarded-For` só com `X-Bff-Api-Key` (§6.4).
- `change-password` devolvendo novo par de tokens (§6.5).
- Bootstrap do primeiro admin, rate limiting, bloqueio, job de limpeza com ShedLock.
- Evento de e-mail de auth e o tratamento no notification-service (convite, verificação, reset, "senha alterada").
- Testes: rotação atômica, janela de 15 s, reuse detection, bloqueio, rate limit, política de senha, bootstrap.

## Fase 2 — área `/admin` no web

**Aplicada** (`npm run build` e `npm run lint` ok em 2026-11-24). Não testada contra um store com auth, porque a Fase 1 não existe.

Entrou: `proxy.ts`; `lib/admin/*` (contrato, config, JWT, cookies, http, password, refresh single-flight, session, store-http, store-client, client do navegador); handlers em `app/api/admin/auth/*`; telas em `app/admin/(auth)` e `app/admin/(painel)`; `components/admin/*`; `jose` no `package.json`; variáveis no `.env.example`.

**Ajustes pendentes** (fazer junto com a Fase 1, para casar com o SPEC):

1. `/api/admin/auth/session` buscar os dados do usuário em `GET /me` (o JWT não tem e-mail nem nome).
2. Repassar `X-Forwarded-For`, `User-Agent` e `X-Bff-Api-Key` em toda chamada ao store (`lib/admin/store-http.ts`).
3. Cache do single-flight de 20 s → **15 s** (`lib/admin/refresh.ts`) e corrigir o comentário e o README que falam em "≥ 20 s".
4. `JWT_PUBLIC_KEY` no formato do SPEC (base64 de DER SPKI), em vez de PEM (`lib/admin/config.ts`, `lib/admin/jwt.ts`, `.env.example`).
5. Troca de senha: gravar o novo par devolvido pelo store (o handler já trata um par na resposta; conferir o corpo final).
6. Conferir caminhos e corpos de `lib/admin/contract.ts` com a Fase 1 (o web manda `password` e `newPassword` no reset/convite; o SPEC fixa `newPassword`).
7. Teste manual: login, várias abas com o access token expirando, reuse detection, não-admin recebendo 404.

## Fase 3 — produtos e vendas no painel

**Entregue** em 2026-11-24 (`fase-3.zip`), sem compilação nem testes (sem dependências Maven no ambiente de geração). Aplicar **depois** da Fase 1.

Entrou:

- store-service: soft delete de produtos, slug único parcial, seed sem `ON CONFLICT`, `available` no item do carrinho e checkout bloqueado, `/api/admin/products` (CRUD), `/api/admin/orders` (lista e detalhe), `PageResponse`, `*Specifications`, `AdminValidationAdvice`, `OpenApiConfiguration` (esquema `bearerAuth`), H2 de teste, testes Mockito, de validação e `@DataJpaTest`.
- web: BFF `app/api/admin/products/**` e `app/api/admin/orders/**` com `adminRoute`; telas `/admin/produtos`, `/novo`, `/[id]/editar`, `/admin/vendas`, `/[id]`; menu atualizado; carrinho público mostrando item indisponível.

**Pendências:**

1. Renomear as migrations `V20` → `V9` e `V21` → `V10`.
2. Se a Fase 1 declarar outro esquema de segurança no springdoc, apontar `OpenApiConfiguration.BEARER` para ele e apagar o duplicado.
3. Rodar `./mvnw test`, `npm run build` e `npm run lint`.
4. Teste manual: excluir produto que está num carrinho; reusar o slug de um produto excluído; filtros de vendas na URL.

## Fase 4 — chaves de licença no painel

**Planejada.** Escopo a definir. Pontos de encaixe já existentes: detalhe da venda (`AdminOrderDetailResponse`), card "Chaves de licença" do painel, `LicenseService`. Hoje o cadastro de chaves em produção é por SQL (ver README raiz).

---

## Pontos a confirmar (marcados como "proposta" no SPEC)
