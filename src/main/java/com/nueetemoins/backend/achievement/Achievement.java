package com.nueetemoins.backend.achievement;

import static com.nueetemoins.backend.achievement.AchievementMetric.*;

enum Achievement {
    // Niveaux : en or (pas de boucle XP, et l'XP est inutile au niveau 50)
    LEVEL_2(PLAYER_LEVEL, 2, 0, 50),
    LEVEL_10(PLAYER_LEVEL, 10, 0, 250),
    LEVEL_25(PLAYER_LEVEL, 25, 0, 500),
    LEVEL_50(PLAYER_LEVEL, 50, 0, 1000),

    CARDS_10(CARDS_OWNED, 10, 25, 0),
    ARTS_5_ON_ONE_CARD(ARTS_ON_ONE_CARD, 5, 75, 0),

    COINS_100(COINS, 100, 15, 0),

    SHOP_FIRST_PURCHASE(SHOP_PURCHASES, 1, 15, 0),
    SHOP_20_PURCHASES(SHOP_PURCHASES, 20, 150, 0),

    MINIGAME_FIRST_WIN(MINIGAME_WINS, 1, 15, 0),
    MINIGAME_10_WINS(MINIGAME_WINS, 10, 75, 0),
    MINIGAME_50_WINS(MINIGAME_WINS, 50, 150, 0),
    MINIGAME_PERFECT(MINIGAME_PERFECT_WINS, 1, 75, 0),
    MINIGAME_STREAK_3(MINIGAME_STREAK, 3, 40, 0),
    MINIGAME_STREAK_7(MINIGAME_STREAK, 7, 75, 0),
    MINIGAME_STREAK_30(MINIGAME_STREAK, 30, 200, 500),
    MINIGAME_3_GAMES(MINIGAME_DISTINCT_GAMES_WON, 3, 50, 0),

    INVITE_1_FRIEND(REFERRALS_INVITED, 1, 25, 0),
    INVITE_5_FRIENDS(REFERRALS_INVITED, 5, 75, 0),
    INVITE_10_FRIENDS(REFERRALS_INVITED, 10, 150, 0),
    REFERRAL_REACHED_LEVEL_5(REFERRALS_REACHED_5, 1, 75, 0),
    REFERRAL_REACHED_LEVEL_10(REFERRALS_REACHED_10, 2, 150, 0),
    REFERRAL_REACHED_LEVEL_50(REFERRALS_REACHED_50, 5, 400, 1000);

    final AchievementMetric metric;
    final int target;
    final int xp;
    final int gold;

    Achievement(AchievementMetric metric, int target, int xp, int gold) {
        this.metric = metric;
        this.target = target;
        this.xp = xp;
        this.gold = gold;
    }
}