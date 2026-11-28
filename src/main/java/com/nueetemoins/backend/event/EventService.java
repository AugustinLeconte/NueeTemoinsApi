package com.nueetemoins.backend.event;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.nueetemoins.backend.event.dto.EventAdminDto;
import com.nueetemoins.backend.player.PlayerCollectionService;
import com.nueetemoins.backend.player.PlayerWallet;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class EventService {
    static final int PREVIEW_DAYS = 7;
    static final int REVIEW_DAYS = 7;

    private final JdbcTemplate jdbc;
    private final PlayerCollectionService collection;

    public enum Status { UPCOMING, ACTIVE, ENDED }
    public enum DayState { LOCKED, AVAILABLE, DONE }

    public record Reward(int xp, int coins, int packs, UUID frescoId, Integer frescoPiece) {}
    public record DayView(int day, LocalDate date, DayState state, String challenge, Reward reward) {}
    public record EventView(UUID id, String code, String kind, String title, String description,
                            Status status, LocalDate startDate, LocalDate endDate, List<DayView> days) {}
    public record CompleteResult(Reward reward, int coins, int packs, Object progress) {}

    public static ZoneId zoneOf(String country) {
        return switch (country) {
            case "CL" -> ZoneId.of("America/Santiago");
            default -> ZoneId.of("Europe/Paris");
        };
    }

    private static String pick(Map<String, String> m, String lang) {
        String v = m.get(lang);
        if (v == null) v = m.get("fr");
        if (v == null && !m.isEmpty()) v = m.values().iterator().next();
        return v;
    }

    private Map<String, String> translations(String sql, Object id) {
        Map<String, String> m = new HashMap<>();
        jdbc.query(sql, (RowCallbackHandler) rs -> m.put(rs.getString(1), rs.getString(2)), id);
        return m;
    }

    private record Row(UUID id, String code, String kind, LocalDate start, LocalDate end) {}

    public List<EventView> visible(String userId, String lang, String country) {
        LocalDate today = LocalDate.now(zoneOf(country));
        Set<UUID> done = new HashSet<>(jdbc.queryForList(
            "SELECT day_id FROM event_completions WHERE user_id = ?", UUID.class, userId));

        List<Row> rows = jdbc.query("""
            SELECT e.id, e.code, e.kind, ec.start_date,
                   ec.start_date + MAX(d.day_number)::int - 1 AS end_date
            FROM events e
            JOIN event_countries ec ON ec.event_id = e.id AND ec.country = ?
            JOIN event_days d ON d.event_id = e.id
            WHERE e.enabled
            GROUP BY e.id, ec.start_date""",
            (rs, i) -> new Row(rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("kind"),
                rs.getObject("start_date", LocalDate.class), rs.getObject("end_date", LocalDate.class)),
            country);

        List<EventView> out = new ArrayList<>();
        for (Row r : rows) {
            if (today.isBefore(r.start().minusDays(PREVIEW_DAYS))
                || today.isAfter(r.end().plusDays(REVIEW_DAYS))) continue;

            Status st = today.isBefore(r.start()) ? Status.UPCOMING
                      : today.isAfter(r.end()) ? Status.ENDED : Status.ACTIVE;
            String title = pick(translations(
                "SELECT language, title FROM event_translations WHERE event_id = ?", r.id()), lang);
            String desc = pick(translations(
                "SELECT language, description FROM event_translations WHERE event_id = ?", r.id()), lang);
            List<DayView> days = st == Status.UPCOMING ? List.of() : loadDays(r, today, done, lang);
            out.add(new EventView(r.id(), r.code(), r.kind(), title, desc, st, r.start(), r.end(), days));
        }
        out.sort(Comparator.comparing(EventView::startDate));
        return out;
    }

    private List<DayView> loadDays(Row ev, LocalDate today, Set<UUID> done, String lang) {
        Map<UUID, Map<String, String>> challenges = new HashMap<>();
        jdbc.query("""
            SELECT t.day_id, t.language, t.challenge FROM event_day_translations t
            JOIN event_days d ON d.id = t.day_id WHERE d.event_id = ?""",
            (RowCallbackHandler) rs -> challenges
                .computeIfAbsent(rs.getObject(1, UUID.class), k -> new HashMap<>())
                .put(rs.getString(2), rs.getString(3)), ev.id());

        return jdbc.query("""
            SELECT id, day_number, xp, coins, packs, fresco_id, fresco_piece
            FROM event_days WHERE event_id = ? ORDER BY day_number""", (rs, i) -> {
                UUID id = rs.getObject("id", UUID.class);
                int n = rs.getInt("day_number");
                LocalDate date = ev.start().plusDays(n - 1);
                DayState state = done.contains(id) ? DayState.DONE
                    : today.isBefore(date) ? DayState.LOCKED : DayState.AVAILABLE;
                if (state == DayState.LOCKED) return new DayView(n, date, state, null, null);
                Reward reward = new Reward(rs.getInt("xp"), rs.getInt("coins"), rs.getInt("packs"),
                    rs.getObject("fresco_id", UUID.class), (Integer) rs.getObject("fresco_piece"));
                return new DayView(n, date, state,
                    pick(challenges.getOrDefault(id, Map.of()), lang), reward);
            }, ev.id());
    }

    private record DayRow(UUID id, int xp, int coins, int packs, UUID frescoId, Integer piece,
                          LocalDate start, int lastDay) {}

    @Transactional
    public CompleteResult complete(String userId, String country, UUID eventId, int dayNumber) {
        PlayerWallet wallet = collection.lockWallet(userId);   // même verrou que les packs
        LocalDate today = LocalDate.now(zoneOf(country));

        List<DayRow> rows = jdbc.query("""
            SELECT d.id, d.xp, d.coins, d.packs, d.fresco_id, d.fresco_piece, ec.start_date,
                   (SELECT MAX(day_number) FROM event_days WHERE event_id = d.event_id) AS last_day
            FROM event_days d
            JOIN events e ON e.id = d.event_id AND e.enabled
            JOIN event_countries ec ON ec.event_id = d.event_id AND ec.country = ?
            WHERE d.event_id = ? AND d.day_number = ?""",
            (rs, i) -> new DayRow(rs.getObject("id", UUID.class), rs.getInt("xp"), rs.getInt("coins"),
                rs.getInt("packs"), rs.getObject("fresco_id", UUID.class), (Integer) rs.getObject("fresco_piece"),
                rs.getObject("start_date", LocalDate.class), rs.getInt("last_day")),
            country, eventId, dayNumber);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Day not found");

        DayRow d = rows.get(0);
        LocalDate date = d.start().plusDays(dayNumber - 1);
        LocalDate end = d.start().plusDays(d.lastDay() - 1);
        if (today.isBefore(date)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Day not available yet");
        if (today.isAfter(end)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Event ended");

        int inserted = jdbc.update(
            "INSERT INTO event_completions (user_id, day_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
            userId, d.id());
        if (inserted == 0) throw new ResponseStatusException(HttpStatus.CONFLICT, "Already completed");

        wallet.setCoins(wallet.getCoins() + d.coins());
        wallet.setPacks(wallet.getPacks() + d.packs());
        collection.addXp(wallet, d.xp());
        if (d.frescoId() != null) {
            jdbc.update("""
                INSERT INTO player_fresco_pieces (user_id, fresco_id, piece) VALUES (?,?,?)
                ON CONFLICT DO NOTHING""", userId, d.frescoId(), d.piece());
        }
        return new CompleteResult(new Reward(d.xp(), d.coins(), d.packs(), d.frescoId(), d.piece()),
            wallet.getCoins(), wallet.getPacks(), collection.progressOf(wallet));
    }

}