ALTER TABLE profiles ADD COLUMN referral_code VARCHAR(12) UNIQUE;  -- généré à la volée pour les anciens joueurs
ALTER TABLE player_wallets ADD COLUMN bonus_packs INT NOT NULL DEFAULT 0;

CREATE TABLE referrals (
    referee_id  TEXT PRIMARY KEY,           -- un joueur n'a qu'un seul parrain
    referrer_id TEXT NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_referrals_referrer ON referrals(referrer_id);

CREATE TABLE referral_rewards (
    referee_id  TEXT NOT NULL,
    milestone   INT  NOT NULL,              -- 5, 10, 25, 50
    referrer_id TEXT NOT NULL,
    packs       INT  NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (referee_id, milestone)
);
CREATE INDEX idx_referral_rewards_referrer ON referral_rewards(referrer_id, milestone);