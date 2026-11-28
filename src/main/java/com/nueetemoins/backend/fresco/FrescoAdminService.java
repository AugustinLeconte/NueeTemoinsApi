package com.nueetemoins.backend.fresco;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FrescoAdminService {
    private final JdbcTemplate jdbc;

    public record FrescoDto(String imageUrl, Map<String, String> titles) {}
    public record FrescoAdminView(UUID id, String imageUrl, Map<String, String> titles) {}

    public List<FrescoAdminView> list() {
        Map<UUID, Map<String, String>> titles = new HashMap<>();
        jdbc.query("SELECT fresco_id, language, title FROM fresco_translations",
            (RowCallbackHandler) rs -> titles
                .computeIfAbsent(rs.getObject(1, UUID.class), k -> new LinkedHashMap<>())
                .put(rs.getString(2), rs.getString(3)));
        return jdbc.query("SELECT id, image_url FROM frescos ORDER BY id",
            (rs, i) -> {
                UUID id = rs.getObject("id", UUID.class);
                return new FrescoAdminView(id, rs.getString("image_url"), titles.getOrDefault(id, Map.of()));
            });
    }

    @Transactional
    public UUID save(UUID id, FrescoDto dto) {
        if (dto.imageUrl() == null || dto.imageUrl().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Image required");
        if (id == null) {
            id = jdbc.queryForObject("INSERT INTO frescos (image_url) VALUES (?) RETURNING id",
                UUID.class, dto.imageUrl());
        } else {
            int n = jdbc.update("UPDATE frescos SET image_url = ? WHERE id = ?", dto.imageUrl(), id);
            if (n == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Fresco not found");
        }
        jdbc.update("DELETE FROM fresco_translations WHERE fresco_id = ?", id);
        for (var t : dto.titles().entrySet()) {
            if (t.getValue() != null && !t.getValue().isBlank())
                jdbc.update("INSERT INTO fresco_translations VALUES (?,?,?)", id, t.getKey(), t.getValue());
        }
        return id;
    }

    public void delete(UUID id) {
        Integer used = jdbc.queryForObject(
            "SELECT COUNT(*) FROM event_days WHERE fresco_id = ?", Integer.class, id);
        if (used != null && used > 0)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Fresco used by an event day");
        jdbc.update("DELETE FROM frescos WHERE id = ?", id); // cascade sur pièces joueurs + traductions
    }
}