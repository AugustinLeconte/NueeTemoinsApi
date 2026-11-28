package com.nueetemoins.backend.event;

import java.util.List;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

import com.nueetemoins.backend.fresco.FrescoService;
import com.nueetemoins.backend.profile.ProfileService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class EventController {
    private final EventService events;
    private final FrescoService frescos;
    private final ProfileService profiles;

    @GetMapping("/api/events")
    public List<EventService.EventView> list(@RequestAttribute("userId") String userId) {
        var p = profiles.require(userId);
        return events.visible(userId, p.language(), p.country());
    }

    @PostMapping("/api/events/{eventId}/days/{day}/complete")
    public EventService.CompleteResult complete(@RequestAttribute("userId") String userId,
                                                @PathVariable UUID eventId, @PathVariable int day) {
        return events.complete(userId, profiles.require(userId).country(), eventId, day);
    }

    @GetMapping("/api/frescos")
    public List<FrescoService.FrescoView> myFrescos(@RequestAttribute("userId") String userId) {
        return frescos.ofPlayer(userId, profiles.require(userId).language());
    }
}