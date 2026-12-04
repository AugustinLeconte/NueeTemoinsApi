package com.nueetemoins.backend.minigame;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nueetemoins.backend.minigame.GlobalLeaderboardService.GlobalLeaderboard;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/minigames")
@RequiredArgsConstructor
public class MiniGameController {

    private final GlobalLeaderboardService globalLeaderboard;

    @GetMapping("/leaderboard")
    public GlobalLeaderboard leaderboard(@RequestAttribute("userId") String userId) {
        return globalLeaderboard.get(userId);
    }
}