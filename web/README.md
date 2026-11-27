# web

Loja do SoftwareOnline em [Next.js](https://nextjs.org): catálogo de produtos, carrinho e pagamento pelo Mercado Pago. Conversa só com o `store-service` (ver o [README da raiz](../README.md)).

## Páginas

| Rota                                       | O que mostra                                                                                                                      |
| ------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------- |
| `/`                                        | Cards dos produtos (`GET /api/products`) com botão "Adicionar"                                                                    |
| `/carrinho`                                | Itens, quantidades, total e formulário de e-mail. O botão "Pagar com Mercado Pago" cria o pedido e leva o cliente para o checkout |
| `/checkout/sucesso`, `/pendente`, `/falha` | Para onde o Mercado Pago devolve o cliente. Mostram o pedido e **atualizam sozinhas** até o pagamento ser confirmado              |
| `/pedido?token=...`                        | Acompanhamento do pedido. É o link do e-mail de confirmação                                                                       |
| `/admin/**`                                | Área administrativa (ver [Admin](#admin))                                                                                         |

## Rodar

```bash
cp .env.example .env.local   # NEXT_PUBLIC_API_URL aponta para o store-service
npm install
npm run dev                  # http://localhost:3000
```

O `store-service` só aceita chamadas vindas da origem definida na variável `DOMAIN` dele (`http://localhost:3000`). Se mudar a porta ou o domínio do front, mude `DOMAIN` também; senão o navegador bloqueia as requisições (CORS) e a loja mostra "Sem conexão".

## Como funciona

- **Carrinho:** o `id` do carrinho fica no `localStorage` (`so.cartId`). O carrinho só é criado na **primeira** adição, e cliques rápidos não criam dois (todos esperam a mesma requisição). Se o id guardado não existir mais ou o carrinho já virou pedido, o front descarta e começa um novo sozinho.
- **Preços:** o front nunca manda preço. Ele envia só produto e quantidade; o valor vem sempre do `store-service`.
- **E-mail digitado duas vezes:** a chave da licença é entregue nesse e-mail, então um erro de digitação significa uma licença perdida.
- **Pagamento:** `POST /api/checkout` devolve o `checkoutUrl` do Mercado Pago e o front redireciona para ele. O `publicToken` do pedido é guardado para as páginas de retorno.
- **Confirmação:** o que o Mercado Pago diz na URL de retorno **não prova** o pagamento. As páginas consultam `GET /api/orders/{publicToken}` a cada 4 s (por cerca de 3 minutos) até o status mudar de `PENDING_PAYMENT` para `PAID`, que é atualizado pelo webhook. Se o cliente fechar a janela do Mercado Pago sem pagar, a página oferece "Continuar pagamento".
- **Chaves de licença:** não aparecem no site. Chegam só por e-mail.

## Estrutura

```
app/            layout raiz (html/body, fontes, CSS) e not-found global
  (public)/     rotas da loja (/, /carrinho, /checkout/*, /pedido) + layout com
                header, footer e CartProvider; o grupo não aparece na URL
                (páginas são enxutas; a lógica fica em components/)
  admin/        /admin (fora do grupo público): (auth)/ telas públicas, (painel)/ protegidas
  api/admin/    BFF (Route Handlers) de autenticação
components/     cart-provider (estado do carrinho), product-card/grid, cart-view,
                checkout-form, order-tracker, ...
  admin/        formulários, SessionKeeper, AdminShell
lib/            api.ts (cliente do store-service), storage.ts (localStorage reativo),
                format.ts, types.ts
  admin/        contrato, JWT, cookies, single-flight de refresh, clientes server/browser
proxy.ts        proteção de /admin/** e /api/admin/**
```

As telas são componentes de cliente que buscam os dados no navegador, de propósito: assim o `next build` não depende do `store-service` estar no ar.

## Admin

Login, recuperação de senha, convite, validação de e-mail, painel (`/admin/painel`), produtos (`/admin/produtos`, `/novo`, `/[id]/editar`), vendas (`/admin/vendas`, `/[id]`) e conta (`/admin/conta`). Nunca indexado (`robots` + `X-Robots-Tag`).

- **Produtos e vendas:** as telas chamam `/api/admin/products/**` e `/api/admin/orders/**` (BFF), que repassam ao store-service com `callStoreAsAdmin` dentro de `adminRoute` (`lib/admin/bff.ts`). Filtros e página ficam na URL (`?busca=&situacao=&pagina=`, `?status=&de=&ate=&pagina=`). Exclusão de produto é soft delete no store-service.

- **BFF:** o navegador só chama `/api/admin/**` (Route Handlers). Eles chamam o `store-service` com `Authorization: Bearer` lido do cookie e repassam `X-Forwarded-For`, `User-Agent` e `X-Bff-Api-Key` (IP real do navegador para o rate limit). Rotas não-GET exigem `Sec-Fetch-Site: same-origin` (ou `Origin` igual a `APP_ORIGIN`).
- **Cookies:** `accessToken` (15 min) e `refreshToken` (30 dias), `httpOnly`, `SameSite=Lax`, `Path=/`, `Secure` conforme `ADMIN_COOKIE_SECURE`. Nada em `localStorage`.
- **`proxy.ts`:** valida o JWT (RS256, chave pública, `exp`/`iss`/`aud`/role `ADMIN`). Sem sessão ou sem `ADMIN` em página protegida → **404 real** (igual a URL inexistente). Access expirado + refresh válido → renova na própria requisição (cookies novos na resposta e no header `cookie` repassado). Os handlers e o layout do painel verificam de novo.
- **Refresh sem corrida:** no servidor, single-flight por refresh token (`lib/admin/refresh.ts`, resultado guardado 15 s). No navegador, o `SessionKeeper` renova em ~80% da vida do token, com uma aba só por vez (Web Locks; fallback BroadcastChannel), e o `adminFetch` faz um refresh + uma repetição em `401 TOKEN_EXPIRED`. Entre instâncias do Next, a rede de segurança é a **janela de tolerância do store-service** (15 s, a mesma; ver `docs/SPEC.md` §6.3 e §7.4).
- **Contrato com o store-service:** caminhos e códigos de erro em `lib/admin/contract.ts`.

Variáveis: `STORE_SERVICE_URL`, `JWT_PUBLIC_KEY`, `JWT_ISSUER`, `JWT_AUDIENCE`, `BFF_API_KEY`, `ADMIN_COOKIE_SECURE`, `APP_ORIGIN` (ver `.env.example`).

## Limitações

- Sem testes automatizados.
- Sem imagens de produto (cada card usa um monograma colorido até existir `imageUrl`).
- Sem página de detalhe do produto (a API já tem `GET /api/products/{slug}`).
