package com.nueetemoins.backend.player;

import java.time.MonthDay;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.nueetemoins.backend.card.ArtSource;
import com.nueetemoins.backend.card.CardArtRepository;
import com.nueetemoins.backend.card.CardFeastDate;
import com.nueetemoins.backend.player.dto.PoolArt;
import com.nueetemoins.backend.player.dto.PoolSaint;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class PackPoolProvider {
    private final CardArtRepository artRepository;

    @Cacheable("packPool")
    @Transactional(readOnly = true)
    public List<PoolSaint> pool() {
        return artRepository.findPackPool(Set.of(ArtSource.DEFAULT, ArtSource.PACK)).stream()
            .collect(Collectors.groupingBy(a -> a.getCard().getId())).values().stream()
            .map(arts -> new PoolSaint(
                arts.get(0).getCard().getFeastDates().stream().collect(Collectors.toMap(
                    CardFeastDate::getCountryCode,
                    f -> MonthDay.of(f.getMonth(), f.getDay()),
                    (a, b) -> a)),
                arts.stream().map(a -> new PoolArt(a.getPublicId(), a.getRarity(), a.getDropWeight())).toList()))
            .toList();
    }
}