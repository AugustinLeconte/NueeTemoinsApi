CREATE TABLE frescos (
  id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  image_url TEXT NOT NULL
);
CREATE TABLE fresco_translations (
  fresco_id UUID NOT NULL REFERENCES frescos(id) ON DELETE CASCADE,
  language  VARCHAR(5) NOT NULL,
  title     TEXT NOT NULL,
  PRIMARY KEY (fresco_id, language)
);

CREATE TABLE events (
  id      UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  code    VARCHAR(40) NOT NULL UNIQUE,      -- 'advent-2026'
  kind    VARCHAR(30) NOT NULL,             -- 'ADVENT', 'LENT'...
  enabled BOOLEAN NOT NULL DEFAULT TRUE
);
CREATE TABLE event_translations (
  event_id    UUID NOT NULL REFERENCES events(id) ON DELETE CASCADE,
  language    VARCHAR(5) NOT NULL,
  title       TEXT NOT NULL,
  description TEXT,
  PRIMARY KEY (event_id, language)
);
-- disponibilité par pays : pas de ligne = évènement invisible dans ce pays
CREATE TABLE event_countries (
  event_id   UUID NOT NULL REFERENCES events(id) ON DELETE CASCADE,
  country    VARCHAR(2) NOT NULL,
  start_date DATE NOT NULL,
  PRIMARY KEY (event_id, country)
);
CREATE TABLE event_days (
  id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  event_id     UUID NOT NULL REFERENCES events(id) ON DELETE CASCADE,
  day_number   SMALLINT NOT NULL,
  xp           INT NOT NULL DEFAULT 0,
  coins        INT NOT NULL DEFAULT 0,
  packs        INT NOT NULL DEFAULT 0,
  fresco_id    UUID REFERENCES frescos(id),
  fresco_piece SMALLINT CHECK (fresco_piece BETWEEN 1 AND 6),
  UNIQUE (event_id, day_number),
  CHECK ((fresco_id IS NULL) = (fresco_piece IS NULL))
);
CREATE TABLE event_day_translations (
  day_id    UUID NOT NULL REFERENCES event_days(id) ON DELETE CASCADE,
  language  VARCHAR(5) NOT NULL,
  challenge TEXT NOT NULL,
  PRIMARY KEY (day_id, language)
);
CREATE TABLE event_completions (
  user_id      TEXT NOT NULL,
  day_id       UUID NOT NULL REFERENCES event_days(id) ON DELETE CASCADE,
  completed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, day_id)
);
CREATE TABLE player_fresco_pieces (
  user_id     TEXT NOT NULL,
  fresco_id   UUID NOT NULL REFERENCES frescos(id) ON DELETE CASCADE,
  piece       SMALLINT NOT NULL CHECK (piece BETWEEN 1 AND 6),
  obtained_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (user_id, fresco_id, piece)
);