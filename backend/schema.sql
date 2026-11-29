CREATE TABLE IF NOT EXISTS votos (
  meal_id TEXT NOT NULL,
  install_id TEXT NOT NULL,
  gostou INTEGER NOT NULL CHECK (gostou IN (0, 1)),
  updated_at INTEGER NOT NULL,
  PRIMARY KEY (meal_id, install_id)
);

CREATE TABLE IF NOT EXISTS resumo_refeicao (
  meal_id TEXT PRIMARY KEY,
  positivos INTEGER NOT NULL DEFAULT 0,
  negativos INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS curva_fila (
  restaurante TEXT NOT NULL CHECK (restaurante IN ('RU', 'RA', 'RS')),
  dia_semana INTEGER NOT NULL CHECK (dia_semana BETWEEN 1 AND 7),
  slot_15min TEXT NOT NULL,
  soma_pessoas INTEGER NOT NULL DEFAULT 0,
  amostras INTEGER NOT NULL DEFAULT 0,
  hoje_data TEXT,
  hoje_pessoas INTEGER,
  PRIMARY KEY (restaurante, dia_semana, slot_15min)
);

CREATE TABLE IF NOT EXISTS remote_config (
  chave TEXT PRIMARY KEY,
  valor TEXT NOT NULL
);

INSERT OR IGNORE INTO remote_config (chave, valor) VALUES
  ('minSupportedVersion', '1.0.0'),
  ('bannerAviso', ''),
  (
    'precos',
    '{"ESTUDANTE":{"refeicao":3.0,"cafe":2.0},"BOLSISTA":{"refeicao":0.0,"cafe":0.0},"SERVIDOR_ATE_4_SM":{"refeicao":10.0,"cafe":3.3},"SERVIDOR_ACIMA_4_SM":{"refeicao":16.25,"cafe":5.35},"VISITANTE":{"refeicao":21.0,"cafe":7.0}}'
  );
