package com.nueetemoins.backend.achievement.dto;

import java.util.List;

public record ClaimResponse(String code, int xpGained, int goldGained, List<String> newAchievements) {}