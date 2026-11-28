package com.nueetemoins.backend.fresco;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class FrescoService {
    private final JdbcTemplate jdbc;

    public record FrescoView(UUID id, String title, String imageUrl, List<Integer> pieces, boolean complete) {}

    public List<FrescoView> ofPlayer(String userId, String lang) {
        Map<UUID, List<Integer>> pieces = new LinkedHashMap<>();
        jdbc.query("SELECT fresco_id, piece FROM player_fresco_pieces WHERE user_id = ? ORDER BY piece",
            (RowCallbackHandler) rs -> pieces.computeIfAbsent(rs.getObject(1, UUID.class),
                k -> new ArrayList<>()).add(rs.getInt(2)), userId);

        List<FrescoView> out = new ArrayList<>();
        for (var e : pieces.entrySet()) {
            String image = jdbc.queryForObject("SELECT image_url FROM frescos WHERE id = ?", String.class, e.getKey());
            Map<String, String> tr = new HashMap<>();
            jdbc.query("SELECT language, title FROM fresco_translations WHERE fresco_id = ?",
                (RowCallbackHandler) rs -> tr.put(rs.getString(1), rs.getString(2)), e.getKey());
            String title = tr.getOrDefault(lang, tr.getOrDefault("fr", ""));
            out.add(new FrescoView(e.getKey(), title, image, e.getValue(), e.getValue().size() == 6));
        }
        return out;
    }
}