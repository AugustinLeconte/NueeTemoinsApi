package com.nueetemoins.backend.minigame;

import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.nueetemoins.backend.minigame.GlobalLeaderboardService.Stat;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
class LeaderboardStatsProvider {
    private final MiniGameResultRepository repo;

    @Cacheable("leaderboardStats")
    @Transactional(readOnly = true)
    public List<Stat> stats() {
        return repo.findAveragesPerUserAndGame().stream()
            .map(a -> new Stat(a.getUserId(), a.getGame(), a.getAvgXp(),
                a.getAvgAttempts() == null ? null : round1(a.getAvgAttempts()),
                a.getAvgDurationMs() == null ? null : (double) Math.round(a.getAvgDurationMs()),
                a.getPlays()))
            .toList();
    }

    private static double round1(double v) { return Math.round(v * 10) / 10.0; }
}