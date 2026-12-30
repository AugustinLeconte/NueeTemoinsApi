package com.nueetemoins.backend.player.dto;

import com.nueetemoins.backend.card.CardRarity;

public record PoolArt(String publicId, CardRarity rarity, int dropWeight) {}
