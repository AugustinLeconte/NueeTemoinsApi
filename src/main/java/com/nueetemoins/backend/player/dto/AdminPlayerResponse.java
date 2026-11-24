package com.nueetemoins.backend.player.dto;

public record AdminPlayerResponse(String userId, String pseudo, String country,
                                  int coins, int packs, int xp, ProgressResponse progress,
                                  boolean dailyAvailable, String role) {}