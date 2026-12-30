package com.nueetemoins.backend.shop;

import java.util.ArrayList;
import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.nueetemoins.backend.card.ArtSource;
import com.nueetemoins.backend.card.CardArt;
import com.nueetemoins.backend.card.CardArtRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class ShopPoolProvider {
    private final CardArtRepository cardArtRepository;

    @Cacheable("shopPool")
    @Transactional(readOnly = true)
    public List<String> poolIds() {
        List<CardArt> pool = new ArrayList<>(cardArtRepository.findBySourceWithCard(ArtSource.SHOP));
        pool.addAll(cardArtRepository.findBySourceWithCard(ArtSource.PACK));
        return pool.stream().filter(CardArt::isObtainable)
            .map(CardArt::getPublicId).sorted().toList();
    }
}
