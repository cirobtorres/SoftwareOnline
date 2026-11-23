-- Dados de EXEMPLO, carregados só com PROFILE_ACTIVE=development. Preços fictícios.
-- Migration repetível (R__): roda de novo sempre que este arquivo mudar, por isso é idempotente.
INSERT INTO products (id, slug, name, description, price, image_url, active, created_at, updated_at)
VALUES
    (gen_random_uuid(), 'autocad', 'AutoCAD', 'Licença do AutoCAD para projetos 2D e 3D.', 299.90, NULL, TRUE, now(), now()),
    (gen_random_uuid(), 'coreldraw', 'CorelDRAW', 'Licença do CorelDRAW para design gráfico vetorial.', 199.90, NULL, TRUE, now(), now()),
    (gen_random_uuid(), 'windows-11-pro', 'Windows 11 Pro', 'Licença do Windows 11 Pro.', 89.90, NULL, TRUE, now(), now()),
    (gen_random_uuid(), 'avast-premium', 'Avast Premium Security', 'Licença anual do Avast Premium Security.', 49.90, NULL, TRUE, now(), now())
ON CONFLICT (slug) DO NOTHING;
