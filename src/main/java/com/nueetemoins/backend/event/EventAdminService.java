package com.nueetemoins.backend.event;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.nueetemoins.backend.event.dto.EventAdminDto;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EventAdminService {
    private final JdbcTemplate jdbc;

    public record Summary(UUID id, String code, String kind, boolean enabled, String title,
                          Map<String, LocalDate> countries, int days) {}

    public List<Summary> list() {
        Map<UUID, Map<String, String>> titles = new HashMap<>();
        jdbc.query("SELECT event_id, language, title FROM event_translations",
            (RowCallbackHandler) rs -> titles
                .computeIfAbsent(rs.getObject(1, UUID.class), k -> new HashMap<>())
                .put(rs.getString(2), rs.getString(3)));

        Map<UUID, Map<String, LocalDate>> countries = new HashMap<>();
        jdbc.query("SELECT event_id, country, start_date FROM event_countries",
            (RowCallbackHandler) rs -> countries
                .computeIfAbsent(rs.getObject(1, UUID.class), k -> new TreeMap<>())
                .put(rs.getString(2), rs.getObject(3, LocalDate.class)));

        return jdbc.query("""
            SELECT e.id, e.code, e.kind, e.enabled,
                   (SELECT COUNT(*) FROM event_days d WHERE d.event_id = e.id) AS days
            FROM events e ORDER BY e.code DESC""",
            (rs, i) -> {
                UUID id = rs.getObject("id", UUID.class);
                Map<String, String> t = titles.getOrDefault(id, Map.of());
                String title = t.getOrDefault("fr", t.values().stream().findFirst().orElse(rs.getString("code")));
                return new Summary(id, rs.getString("code"), rs.getString("kind"), rs.getBoolean("enabled"),
                    title, countries.getOrDefault(id, Map.of()), rs.getInt("days"));
            });
    }

    private record Head(String code, String kind, boolean enabled) {}

    public EventAdminDto get(UUID id) {
        List<Head> heads = jdbc.query("SELECT code, kind, enabled FROM events WHERE id = ?",
            (rs, i) -> new Head(rs.getString(1), rs.getString(2), rs.getBoolean(3)), id);
        if (heads.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found");
        Head h = heads.get(0);

        Map<String, EventAdminDto.TextPair> translations = new LinkedHashMap<>();
        jdbc.query("SELECT language, title, description FROM event_translations WHERE event_id = ?",
            (RowCallbackHandler) rs -> translations.put(rs.getString(1),
                new EventAdminDto.TextPair(rs.getString(2), rs.getString(3))), id);

        Map<String, LocalDate> countries = new LinkedHashMap<>();
        jdbc.query("SELECT country, start_date FROM event_countries WHERE event_id = ?",
            (RowCallbackHandler) rs -> countries.put(rs.getString(1), rs.getObject(2, LocalDate.class)), id);

        Map<UUID, Map<String, String>> challenges = new HashMap<>();
        jdbc.query("""
            SELECT t.day_id, t.language, t.challenge FROM event_day_translations t
            JOIN event_days d ON d.id = t.day_id WHERE d.event_id = ?""",
            (RowCallbackHandler) rs -> challenges
                .computeIfAbsent(rs.getObject(1, UUID.class), k -> new HashMap<>())
                .put(rs.getString(2), rs.getString(3)), id);

        List<EventAdminDto.DayDto> days = jdbc.query("""
            SELECT id, day_number, xp, coins, packs, fresco_id, fresco_piece
            FROM event_days WHERE event_id = ? ORDER BY day_number""",
            (rs, i) -> new EventAdminDto.DayDto(rs.getInt("day_number"), rs.getInt("xp"),
                rs.getInt("coins"), rs.getInt("packs"), rs.getObject("fresco_id", UUID.class),
                (Integer) rs.getObject("fresco_piece"),
                challenges.getOrDefault(rs.getObject("id", UUID.class), Map.of())), id);

        return new EventAdminDto(h.code(), h.kind(), h.enabled(), translations, countries, days);
    }

    private static void validate(EventAdminDto dto) {
        if (dto.code() == null || dto.code().isBlank() || dto.kind() == null || dto.kind().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Code and kind required");
        Set<Integer> seen = new HashSet<>();
        for (var d : dto.days()) {
            if (d.day() < 1 || !seen.add(d.day()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid day numbers");
            if (d.xp() < 0 || d.coins() < 0 || d.packs() < 0)
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Negative reward");
            if ((d.frescoId() == null) != (d.frescoPiece() == null)
                || (d.frescoPiece() != null && (d.frescoPiece() < 1 || d.frescoPiece() > 6)))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid fresco piece");
        }
    }

    @Transactional
    public UUID save(UUID id, EventAdminDto dto) {
        validate(dto);
        if (id == null) {
            id = jdbc.queryForObject(
                "INSERT INTO events (code, kind, enabled) VALUES (?,?,?) RETURNING id",
                UUID.class, dto.code(), dto.kind(), dto.enabled());
        } else {
            jdbc.update("UPDATE events SET code=?, kind=?, enabled=? WHERE id=?",
                dto.code(), dto.kind(), dto.enabled(), id);
        }
        // traductions et pays : on remplace tout
        jdbc.update("DELETE FROM event_translations WHERE event_id = ?", id);
        jdbc.update("DELETE FROM event_countries WHERE event_id = ?", id);
        for (var t : dto.translations().entrySet())
            jdbc.update("INSERT INTO event_translations VALUES (?,?,?,?)", id, t.getKey(),
                t.getValue().title(), t.getValue().description());
        for (var c : dto.countries().entrySet())
            jdbc.update("INSERT INTO event_countries VALUES (?,?,?)", id, c.getKey(), c.getValue());

        // jours : UPSERT par (event_id, day_number) pour garder l'id => on ne perd pas les validations
        for (var d : dto.days()) {
            UUID dayId = jdbc.queryForObject("""
                INSERT INTO event_days (event_id, day_number, xp, coins, packs, fresco_id, fresco_piece)
                VALUES (?,?,?,?,?,?,?)
                ON CONFLICT (event_id, day_number) DO UPDATE
                SET xp=EXCLUDED.xp, coins=EXCLUDED.coins, packs=EXCLUDED.packs,
                    fresco_id=EXCLUDED.fresco_id, fresco_piece=EXCLUDED.fresco_piece
                RETURNING id""", UUID.class, id, d.day(), d.xp(), d.coins(), d.packs(), d.frescoId(), d.frescoPiece());
            jdbc.update("DELETE FROM event_day_translations WHERE day_id = ?", dayId);
            for (var c : d.challenge().entrySet())
                if (c.getValue() != null && !c.getValue().isBlank())
                    jdbc.update("INSERT INTO event_day_translations VALUES (?,?,?)", dayId, c.getKey(), c.getValue());
        }
        int max = dto.days().stream().mapToInt(EventAdminDto.DayDto::day).max().orElse(0);
        jdbc.update("DELETE FROM event_days WHERE event_id = ? AND day_number > ?", id, max);
        return id;
    }


    @Transactional
    public void delete(UUID id) {
        jdbc.update("DELETE FROM events WHERE id = ?", id);
    }
}