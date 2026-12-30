package com.nueetemoins.backend.shop;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nueetemoins.backend.achievement.AchievementService;
import com.nueetemoins.backend.card.ArtSource;
import com.nueetemoins.backend.card.CardArt;
import com.nueetemoins.backend.card.CardArtRepository;
import com.nueetemoins.backend.card.CardArtService;
import com.nueetemoins.backend.player.GameRules;
import com.nueetemoins.backend.player.PlayerArtRepository;
import com.nueetemoins.backend.player.PlayerCollectionService;
import com.nueetemoins.backend.player.PlayerWallet;
import com.nueetemoins.backend.player.dto.WalletResponse;
import com.nueetemoins.backend.shop.dto.ShopItemResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ShopService {

    private final CardArtRepository cardArtRepository;
    private final PlayerArtRepository playerArtRepository;
    private final PlayerCollectionService collection;
    private final CardArtService cardArtService;
    private final AchievementService achievementService;

    private final ShopPoolProvider shopPool;

    /** Même joueur + même jour = mêmes illustrations. */
    private List<CardArt> dailyShopArts(String userId) {
        List<String> ids = new ArrayList<>(shopPool.poolIds());
        long seed = LocalDate.now(PlayerCollectionService.ZONE).toEpochDay() * 31L + userId.hashCode();
        Collections.shuffle(ids, new Random(seed));
        List<String> picked = ids.stream().limit(GameRules.SHOP_ART_COUNT).toList();

        Map<String, CardArt> byId = cardArtRepository.findByPublicIdIn(picked).stream()
            .collect(Collectors.toMap(CardArt::getPublicId, a -> a));
        return picked.stream().map(byId::get).filter(Objects::nonNull).toList();
    }

    @Transactional(readOnly = true)
    public List<ShopItemResponse> shop(String userId, String lang) {
        Set<UUID> owned = playerArtRepository.findOwnedArtIds(userId);
        return dailyShopArts(userId).stream()
            .map(a -> new ShopItemResponse(
                cardArtService.toResponse(a, lang),
                GameRules.priceOf(a.getRarity()),
                owned.contains(a.getId())))
            .toList();
    }

    @Transactional
    public WalletResponse buy(String userId, String artPublicId) {
        CardArt art = dailyShopArts(userId).stream()
            .filter(a -> a.getPublicId().equals(artPublicId))
            .findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Not in today's offer"));

        PlayerWallet wallet = collection.lockWallet(userId);
        if (playerArtRepository.existsByUserIdAndArtId(userId, art.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Art already owned");
        }
        int price = GameRules.priceOf(art.getRarity());
        if (wallet.getCoins() < price) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough coins");
        }
        wallet.setCoins(wallet.getCoins() - price);
        collection.grantArt(userId, art);
        List<String> newAch = achievementService.checkAndUnlock(userId, wallet);
        return collection.toResponse(wallet, newAch);
    }

    @Transactional
    public WalletResponse buyPack(String userId) {
        PlayerWallet wallet = collection.lockWallet(userId);
        if (wallet.getCoins() < GameRules.PACK_PRICE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough coins");
        }
        wallet.setCoins(wallet.getCoins() - GameRules.PACK_PRICE);
        wallet.setPacks(wallet.getPacks() + 1);
        return collection.toResponse(wallet, List.of());
    }
}