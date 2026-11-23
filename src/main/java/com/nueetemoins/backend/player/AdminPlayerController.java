package com.nueetemoins.backend.player;

import java.util.List;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.nueetemoins.backend.player.dto.AdminPlayerResponse;
import com.nueetemoins.backend.player.dto.GiftRequest;

import org.springframework.http.HttpStatus;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin/players")
@RequiredArgsConstructor
public class AdminPlayerController {
    private final AdminPlayerService service;

    @GetMapping
    public List<AdminPlayerResponse> list(@RequestAttribute("userId") String adminId,
                                          @RequestParam(defaultValue = "") String q,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return service.list(adminId, q, page, Math.min(size, 50));
    }

    @PostMapping("/{userId}/gifts")
    public AdminPlayerResponse gift(@RequestAttribute("userId") String adminId,
                                    @PathVariable String userId, @Valid @RequestBody GiftRequest g) {
        return service.gift(adminId, userId, g);
    }

    @PostMapping("/{userId}/reset-daily")
    public AdminPlayerResponse resetDaily(@RequestAttribute("userId") String adminId,
                                          @PathVariable String userId) {
        return service.resetDaily(adminId, userId);
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestAttribute("userId") String adminId, @PathVariable String userId) {
        service.delete(adminId, userId);
    }
}