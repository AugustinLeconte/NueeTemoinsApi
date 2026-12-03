package com.nueetemoins.backend.achievement;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nueetemoins.backend.card.ArtSource;
import com.nueetemoins.backend.minigame.MiniGameResultRepository;
import com.nueetemoins.backend.player.GameRules;
import com.nueetemoins.backend.player.PlayerArtRepository;
import com.nueetemoins.backend.player.PlayerCardRepository;
import com.nueetemoins.backend.player.PlayerWallet;
import com.nueetemoins.backend.player.PlayerWalletRepository;
import com.nueetemoins.backend.referral.ReferralService;
import com.nueetemoins.backend.achievement.dto.AchievementResponse;
import com.nueetemoins.backend.achievement.dto.ClaimResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AchievementService {

    private final PlayerAchievementRepository achievementRepository;
    private final PlayerCardRepository playerCardRepository;
    private final PlayerArtRepository playerArtRepository;
    private final MiniGameResultRepository miniGameResultRepository;
    private final ReferralService referrals;
    private final PlayerWalletRepository walletRepository;

    @Transactional
    public List<String> checkAndUnlock(String userId, PlayerWallet wallet) {
        // Le filleul a peut-être franchi un palier → crédite son parrain
        referrals.onLevel(userId, GameRules.levelForXp(wallet.getXp()));

        Set<String> unlocked = new HashSet<>(achievementRepository.findCodesByUserId(userId));
        Map<AchievementMetric, Integer> cache = new EnumMap<>(AchievementMetric.class);
        List<String> newly = new ArrayList<>();

        for (Achievement a : Achievement.values()) {
            if (unlocked.contains(a.name())) continue;
            int value = cache.computeIfAbsent(a.metric, m -> metricValue(m, userId, wallet));
            if (value >= a.target) {
                PlayerAchievement pa = new PlayerAchievement();
                pa.setUserId(userId);
                pa.setCode(a.name());
                achievementRepository.save(pa);
                newly.add(a.name());
            }
        }
        return newly;
    }

    /** Liste complète (débloqués + progression des autres), pour l'écran des succès. */
    @Transactional
    public List<AchievementResponse> list(String userId, PlayerWallet wallet) {
        checkAndUnlock(userId, wallet);
        Map<String, PlayerAchievement> unlocked = achievementRepository.findByUserId(userId).stream()
            .collect(Collectors.toMap(PlayerAchievement::getCode, pa -> pa));
        Map<AchievementMetric, Integer> cache = new EnumMap<>(AchievementMetric.class);

        List<AchievementResponse> out = new ArrayList<>();
        for (Achievement a : Achievement.values()) {
            PlayerAchievement pa = unlocked.get(a.name());
            boolean isUnlocked = pa != null;
            int progress = isUnlocked
                ? a.target
                : Math.min(a.target, cache.computeIfAbsent(a.metric, m -> metricValue(m, userId, wallet)));
            out.add(new AchievementResponse(a.name(), isUnlocked,
                isUnlocked ? pa.getUnlockedAt() : null, progress, a.target, a.xp, a.gold,
                isUnlocked && pa.getClaimedAt() != null));
        }
        return out;
    }

    private int currentStreak(String userId) {
        List<LocalDate> days = miniGameResultRepository.findPlayedDays(userId); // du + récent au + ancien
        LocalDate today = LocalDate.now(GameRules.GAME_ZONE);
        if (days.isEmpty() || days.get(0).isBefore(today.minusDays(1))) return 0;
        int streak = 1;
        for (int i = 1; i < days.size() && days.get(i).equals(days.get(i - 1).minusDays(1)); i++) streak++;
        return streak;
    }

    private int metricValue(AchievementMetric metric, String userId, PlayerWallet wallet) {
        return switch (metric) {
            case PLAYER_LEVEL -> GameRules.levelForXp(wallet.getXp());
            case CARDS_OWNED -> (int) playerCardRepository.countByUserId(userId);
            case ARTS_ON_ONE_CARD -> playerArtRepository.countArtsPerCard(userId).stream()
                .mapToInt(Long::intValue).max().orElse(0);
            case COINS -> wallet.getCoins();
            case SHOP_PURCHASES -> (int) playerArtRepository.countByUserIdAndArtSource(userId, ArtSource.SHOP);
            case MINIGAME_WINS -> (int) miniGameResultRepository.countByUserIdAndWonTrue(userId);
            case MINIGAME_PERFECT_WINS -> (int) miniGameResultRepository.countByUserIdAndPerfectTrue(userId);
            case MINIGAME_DISTINCT_GAMES_WON -> (int) miniGameResultRepository.countDistinctGamesWon(userId);
            case MINIGAME_STREAK -> currentStreak(userId);
            case REFERRALS_INVITED   -> referrals.countInvited(userId);
            case REFERRALS_REACHED_5  -> referrals.countReached(userId, 5);
            case REFERRALS_REACHED_10 -> referrals.countReached(userId, 10);
            case REFERRALS_REACHED_50 -> referrals.countReached(userId, 50);
        };
    }

    @Transactional(readOnly = true)
    public List<AchievementResponse> unlockedOf(String userId) {
        return achievementRepository.findByUserId(userId).stream()
            .map(pa -> {
                Achievement a = Achievement.valueOf(pa.getCode());
                return new AchievementResponse(a.name(), true, pa.getUnlockedAt(), a.target, a.target, a.xp, a.gold, pa.getClaimedAt() != null);
            })
            .toList();
    }

    @Transactional
    public ClaimResponse claim(String userId, String code, PlayerWallet wallet) {
        Achievement a;
        try {
            a = Achievement.valueOf(code);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown achievement");
        }
        // 0 ligne = jamais débloqué ou déjà récupéré
        if (achievementRepository.markClaimed(userId, code, Instant.now()) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not claimable");
        }
        wallet.setXp(wallet.getXp() + a.xp);
        wallet.setCoins(wallet.getCoins() + a.gold);
        walletRepository.save(wallet);

        // L'XP / l'or peuvent débloquer d'autres succès (niveau, pièces) et déclencher les paliers de parrainage
        List<String> newly = checkAndUnlock(userId, wallet);
        return new ClaimResponse(a.name(), a.xp, a.gold, newly);
    }
}