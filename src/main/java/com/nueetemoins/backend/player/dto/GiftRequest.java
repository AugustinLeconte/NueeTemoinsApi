package com.nueetemoins.backend.player.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record GiftRequest(@Min(0) @Max(100000) int packs,
                          @Min(0) @Max(100000) int coins,
                          @Min(0) @Max(100000) int xp) {}