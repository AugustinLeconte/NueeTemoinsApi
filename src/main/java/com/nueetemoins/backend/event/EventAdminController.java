package com.nueetemoins.backend.event;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.nueetemoins.backend.event.dto.EventAdminDto;
import com.nueetemoins.backend.profile.RequireRole;
import com.nueetemoins.backend.profile.Role;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin")
@RequireRole(Role.ADMIN) 
@RequiredArgsConstructor
public class EventAdminController {
    private final EventAdminService events;

    @GetMapping("/events")
    public List<EventAdminService.Summary> list(@RequestAttribute("userId") String u) {
        return events.list();
    }

    @GetMapping("/events/{id}")
    public EventAdminDto get(@RequestAttribute("userId") String u, @PathVariable UUID id) {
        return events.get(id);
    }

    @PostMapping("/events")
    public Map<String, UUID> create(@RequestAttribute("userId") String u, @RequestBody EventAdminDto dto) {
        return Map.of("id", saveOrConflict(null, dto));
    }

    @PutMapping("/events/{id}")
    public Map<String, UUID> update(@RequestAttribute("userId") String u,
                                    @PathVariable UUID id, @RequestBody EventAdminDto dto) {
        return Map.of("id", saveOrConflict(id, dto));
    }

    @DeleteMapping("/events/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestAttribute("userId") String u, @PathVariable UUID id) {
        events.delete(id);
    }

    private UUID saveOrConflict(UUID id, EventAdminDto dto) {
        try { return events.save(id, dto); }
        catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Code already used");
        }
    }
}