ALTER TABLE player_wallets ADD COLUMN packs int NOT NULL DEFAULT 0;

-- Les packs de niveau déjà « en stock » deviennent des packs dans le portefeuille
UPDATE player_wallets w SET packs = packs + (
  SELECT count(*) FROM player_pack_claims c WHERE c.user_id = w.user_id AND c.opened = false);
UPDATE player_pack_claims SET opened = true WHERE opened = false;

CREATE TABLE admin_actions (
  id uuid PRIMARY KEY,
  admin_id varchar NOT NULL,
  target_user_id varchar NOT NULL,   -- pas de FK : on garde la trace même après suppression
  action varchar NOT NULL,
  details varchar,
  created_at timestamp NOT NULL DEFAULT CURRENT_TIMESTAMP
);