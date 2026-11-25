-- Dados de EXEMPLO, carregados só com PROFILE_ACTIVE=development. Preços fictícios.
-- Migration repetível (R__): roda de novo sempre que este arquivo mudar, por isso é idempotente.
-- NOT EXISTS (e não ON CONFLICT): o slug agora é único só entre produtos não excluídos, e um
-- produto de exemplo excluído no painel não deve voltar sozinho.
INSERT INTO products (id, slug, name, description, price, image_url, active, created_at, updated_at)
SELECT gen_random_uuid(), sample.slug, sample.name, sample.description, sample.price, NULL, TRUE, now(), now()
FROM (VALUES
    ('autocad', 'AutoCAD', 'Licença do AutoCAD para projetos 2D e 3D.', 299.90),
    ('coreldraw', 'CorelDRAW', 'Licença do CorelDRAW para design gráfico vetorial.', 199.90),
    ('windows-11-pro', 'Windows 11 Pro', 'Licença do Windows 11 Pro.', 89.90),
    ('avast-premium', 'Avast Premium Security', 'Licença anual do Avast Premium Security.', 49.90)
) AS sample (slug, name, description, price)
WHERE NOT EXISTS (SELECT 1 FROM products p WHERE p.slug = sample.slug);
