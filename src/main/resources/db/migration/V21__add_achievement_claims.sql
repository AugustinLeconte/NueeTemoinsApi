ALTER TABLE player_achievements ADD COLUMN claimed_at TIMESTAMPTZ;
ALTER TABLE player_wallets DROP COLUMN IF EXISTS bonus_packs;