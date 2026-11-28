package com.nueetemoins.backend.fresco;

import java.util.List;
import java.util.Map;
import java.util.UUID;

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

import com.nueetemoins.backend.profile.RequireRole;
import com.nueetemoins.backend.profile.Role;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/admin")
@RequireRole(Role.ADMIN)
@RequiredArgsConstructor
public class FrescoAdminController {
    private final FrescoAdminService frescos;

    @GetMapping("/frescos")
    public List<FrescoAdminService.FrescoAdminView> frescos(@RequestAttribute("userId") String u) {
        return frescos.list();
    }

    @PostMapping("/frescos")
    public Map<String, UUID> createFresco(@RequestAttribute("userId") String u,
                                          @RequestBody FrescoAdminService.FrescoDto dto) {
        return Map.of("id", frescos.save(null, dto));
    }

    @PutMapping("/frescos/{id}")
    public Map<String, UUID> updateFresco(@RequestAttribute("userId") String u, @PathVariable UUID id,
                                          @RequestBody FrescoAdminService.FrescoDto dto) {
        return Map.of("id", frescos.save(id, dto));
    }

    @DeleteMapping("/frescos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFresco(@RequestAttribute("userId") String u, @PathVariable UUID id) {
        frescos.delete(id);
    }
}
