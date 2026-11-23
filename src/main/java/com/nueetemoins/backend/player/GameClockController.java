package com.nueetemoins.backend.player;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/clock")
public class GameClockController {

    public record GameClockResponse(long nextResetAt, long serverNow) {}

    @GetMapping
    public GameClockResponse clock() {
        return new GameClockResponse(
            GameRules.nextResetAt().toEpochMilli(),
            System.currentTimeMillis());
    }
}