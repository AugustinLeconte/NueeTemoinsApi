package com.nueetemoins.backend.player;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.ToIntFunction;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nueetemoins.backend.achievement.AchievementService;
import com.nueetemoins.backend.card.CardArt;
import com.nueetemoins.backend.card.CardArtRepository;
import com.nueetemoins.backend.card.CardArtService;
import com.nueetemoins.backend.card.CardRarity;
import com.nueetemoins.backend.player.dto.DrawnItem;
import com.nueetemoins.backend.player.dto.PackResult;
import com.nueetemoins.backend.player.dto.PoolArt;
import com.nueetemoins.backend.player.dto.PoolSaint;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class PackService {

    private static final String DEFAULT_COUNTRY = "FR";

    private final CardArtRepository artRepository;
    private final PlayerCollectionService collection;
    private final CardArtService cardArtService;
    private final AchievementService achievements;
    private final PackPoolProvider packPool;

    private final Random random = new SecureRandom();

    @Transactional
    public PackResult openDaily(String userId, String lang, String country) {
        PlayerWallet wallet = collection.lockWallet(userId);
        LocalDate today = LocalDate.now(PlayerCollectionService.ZONE);
        if (today.equals(wallet.getLastDailyPack())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Daily pack already opened");
        }
        wallet.setLastDailyPack(today);
        return open(userId, wallet, PackType.STANDARD, lang, country);
    }

    @Transactional
    public PackResult open(String userId, PlayerWallet wallet, PackType type, String lang, String country) {
        List<PoolSaint> pool = packPool.pool();
        if (pool.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "No art available");
        }

        boolean pityActive = wallet.getPacksSinceRare() >= GameRules.PITY_THRESHOLD;
        boolean gotRare = false;
        int cardsDrawn = 0;
        int newCards = 0;
        int newArts = 0;
        int levelBefore = GameRules.levelForXp(wallet.getXp());
        int coinsTotal = 0;
        List<DrawnItem> draws = new ArrayList<>();

        for (int i = 0; i < type.size; i++) {
            boolean last = i == type.size - 1;
            boolean pitySlot = pityActive && !gotRare && last;
            boolean mustBeCard = pitySlot || (last && cardsDrawn == 0);

            if (!mustBeCard && random.nextInt(100) < type.coinChancePercent) {
                int amount = type.coinMin + random.nextInt(type.coinMax - type.coinMin + 1);
                wallet.setCoins(wallet.getCoins() + amount);
                coinsTotal += amount;
                draws.add(DrawnItem.ofCoins(amount));
                continue;
            }

            CardRarity min = pitySlot ? GameRules.PITY_MIN : CardRarity.COMMON;
            CardRarity target = rollRarity(type, min);
            PoolArt picked = pickArt(pool, target, min, country);
            CardArt art = artRepository.findByPublicId(picked.publicId()).orElseThrow();
            if (art.getRarity().ordinal() >= GameRules.PITY_MIN.ordinal()) {
                gotRare = true;
            }
            GrantResult g = collection.grantArt(userId, art);
            cardsDrawn++;
            if (g.newCard()) newCards++; else if (g.newArt()) newArts++;
            draws.add(DrawnItem.ofArt(cardArtService.toResponse(art, lang),
                g.newArt(), g.newCard(), g.fragmentsGained(),
                g.cardFragments(), g.cardLevel(), g.nextUpgradeCost()));
        }

        wallet.setPacksSinceRare(gotRare ? 0 : wallet.getPacksSinceRare() + 1);
        int xpGained = GameRules.XP_PACK_OPENED
            + newCards * GameRules.XP_NEW_CARD + newArts * GameRules.XP_NEW_ART;
        collection.addXp(wallet, xpGained);
        List<String> newAchievements = achievements.checkAndUnlock(userId, wallet);
        return new PackResult(type.name(), draws, coinsTotal, wallet.getCoins(), wallet.getPacksSinceRare(),
            xpGained, levelBefore, collection.progressOf(wallet), newAchievements);
    }

    private CardRarity rollRarity(PackType type, CardRarity min) {
        List<CardRarity> candidates = new ArrayList<>();
        for (CardRarity r : CardRarity.values()) {
            if (r.ordinal() >= min.ordinal()) candidates.add(r);
        }
        return weighted(candidates, type::weightOf);
    }

    private PoolArt pickArt(List<PoolSaint> pool, CardRarity target, CardRarity min, String country) {
        List<PoolSaint> saints = pool.stream()
            .filter(s -> s.arts().stream().anyMatch(a -> a.rarity().ordinal() >= min.ordinal()))
            .toList();
        PoolSaint saint = weighted(saints, s -> saintWeight(s, country));

        for (CardRarity r : searchOrder(target, min)) {
            List<PoolArt> sameRarity = saint.arts().stream().filter(a -> a.rarity() == r).toList();
            if (!sameRarity.isEmpty()) {
                return weighted(sameRarity, PoolArt::dropWeight);
            }
        }
        throw new IllegalStateException("No art found for target " + target);
    }

    private List<CardRarity> searchOrder(CardRarity target, CardRarity min) {
        List<CardRarity> order = new ArrayList<>();
        for (int i = target.ordinal(); i >= min.ordinal(); i--) order.add(CardRarity.values()[i]);
        for (int i = target.ordinal() + 1; i < CardRarity.values().length; i++) order.add(CardRarity.values()[i]);
        return order;
    }

    private int saintWeight(PoolSaint saint, String country) {
        MonthDay today = MonthDay.now(PlayerCollectionService.ZONE);
        MonthDay feast = saint.feasts().getOrDefault(country, saint.feasts().get(DEFAULT_COUNTRY));
        return today.equals(feast) ? GameRules.FEAST_BOOST : 1;
    }

    private <T> T weighted(List<T> items, ToIntFunction<T> weight) {
        int sum = items.stream().mapToInt(weight).sum();
        if (sum <= 0) return items.get(random.nextInt(items.size()));
        int roll = random.nextInt(sum);
        for (T item : items) {
            roll -= weight.applyAsInt(item);
            if (roll < 0) return item;
        }
        return items.get(items.size() - 1);
    }

    @Transactional
    public PackResult openFromStock(String userId, String lang, String country) {
        PlayerWallet wallet = collection.lockWallet(userId);
        if (wallet.getPacks() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No pack in stock");
        }
        wallet.setPacks(wallet.getPacks() - 1);
        return open(userId, wallet, PackType.STANDARD, lang, country);
    }
}
