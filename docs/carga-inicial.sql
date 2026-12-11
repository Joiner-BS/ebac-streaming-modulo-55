-- Carga de demonstração do módulo 55.
-- Executar no banco ebac_streaming_modulo55 após a criação das tabelas.
-- Evita duplicações por título, sem alterar registros existentes.

BEGIN;

INSERT INTO filmes (
    titulo,
    classificacao_etaria,
    plano_minimo,
    duracao_segundos
)
SELECT
    dados.titulo,
    dados.classificacao,
    dados.plano,
    dados.duracao
FROM (
         VALUES
             ('M55 - Aventura Livre',        0, 'BASIC',    1),
             ('M55 - Comedia Familia',      12, 'BASIC',    0),
             ('M55 - Acao Adolescente',     16, 'STANDARD', 1),
             ('M55 - Suspense Adulto',      18, 'STANDARD', 1),
             ('M55 - Exclusivo Premium',     0, 'PREMIUM',  1),
             ('M55 - Drama Premium Adulto', 18, 'PREMIUM',  1)
     ) AS dados(titulo, classificacao, plano, duracao)
WHERE NOT EXISTS (
    SELECT 1
    FROM filmes f
    WHERE f.titulo = dados.titulo
);

INSERT INTO filme_generos (filme_id, genero)
SELECT f.id, 'Aventura'
FROM filmes f
WHERE f.titulo LIKE 'M55 - %'
  AND NOT EXISTS (
    SELECT 1
    FROM filme_generos g
    WHERE g.filme_id = f.id
      AND g.genero = 'Aventura'
);

COMMIT;

-- Consulta os IDs gerados para utilização nas requisições.
SELECT
    id,
    titulo,
    classificacao_etaria,
    plano_minimo,
    duracao_segundos
FROM filmes
WHERE titulo LIKE 'M55 - %'
ORDER BY id;