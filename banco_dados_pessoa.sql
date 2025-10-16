
CREATE TABLE IF NOT EXISTS pessoa (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    face_id TEXT NOT NULL UNIQUE,
    idade REAL,
    cor_cabelo TEXT,
    confianca_cor REAL,
    calvicie REAL,
    image_url TEXT,
    data_deteccao TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS analise_completa (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    image_url TEXT NOT NULL,
    total_faces INTEGER,
    json_resposta TEXT,
    data_analise TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_pessoa_face_id ON pessoa(face_id);
CREATE INDEX IF NOT EXISTS idx_pessoa_idade ON pessoa(idade);
CREATE INDEX IF NOT EXISTS idx_pessoa_data ON pessoa(data_deteccao);
CREATE INDEX IF NOT EXISTS idx_analise_data ON analise_completa(data_analise);


CREATE VIEW IF NOT EXISTS vw_pessoas_detalhadas AS
SELECT 
    p.id,
    p.face_id,
    CAST(p.idade AS INTEGER) || ' anos' AS idade_formatada,
    p.cor_cabelo,
    ROUND(p.confianca_cor * 100, 2) || '%' AS confianca_percentual,
    CASE 
        WHEN p.calvicie > 0.5 THEN 'Sim'
        ELSE 'Não'
    END AS tem_calvicie,
    p.image_url,
    datetime(p.data_deteccao, 'localtime') AS data_hora_deteccao
FROM pessoa p
ORDER BY p.data_deteccao DESC;
