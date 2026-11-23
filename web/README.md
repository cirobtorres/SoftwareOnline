# web

Loja do SoftwareOnline em [Next.js](https://nextjs.org): catálogo de produtos, carrinho e pagamento pelo Mercado Pago. Conversa só com o `store-service` (ver o [README da raiz](../README.md)).

## Páginas

| Rota                                       | O que mostra                                                                                                                      |
| ------------------------------------------ | --------------------------------------------------------------------------------------------------------------------------------- |
| `/`                                        | Cards dos produtos (`GET /api/products`) com botão "Adicionar"                                                                    |
| `/carrinho`                                | Itens, quantidades, total e formulário de e-mail. O botão "Pagar com Mercado Pago" cria o pedido e leva o cliente para o checkout |
| `/checkout/sucesso`, `/pendente`, `/falha` | Para onde o Mercado Pago devolve o cliente. Mostram o pedido e **atualizam sozinhas** até o pagamento ser confirmado              |
| `/pedido?token=...`                        | Acompanhamento do pedido. É o link do e-mail de confirmação                                                                       |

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
app/            rotas (páginas são enxutas; a lógica fica em components/)
components/     cart-provider (estado do carrinho), product-card/grid, cart-view,
                checkout-form, order-tracker, ...
lib/            api.ts (cliente do store-service), storage.ts (localStorage reativo),
                format.ts, types.ts
```

As telas são componentes de cliente que buscam os dados no navegador, de propósito: assim o `next build` não depende do `store-service` estar no ar.

## Limitações

- Sem testes automatizados.
- Sem imagens de produto (cada card usa um monograma colorido até existir `imageUrl`).
- Sem página de detalhe do produto (a API já tem `GET /api/products/{slug}`).
