package com.nueetemoins.backend.player;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.nueetemoins.backend.achievement.AchievementService;
import com.nueetemoins.backend.player.dto.AdminPlayerResponse;
import com.nueetemoins.backend.player.dto.GiftRequest;
import com.nueetemoins.backend.profile.AccountService;
import com.nueetemoins.backend.profile.Role;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AdminPlayerService {

    private final JdbcTemplate jdbc;
    private final PlayerWalletRepository wallets;
    private final PlayerCollectionService collection;
    private final AchievementService achievementService;
    private final AccountService accountService;

    private record Row(String userId, String pseudo, String country, String role) {}

    @Transactional(readOnly = true)
    public List<AdminPlayerResponse> list(String adminId, String q, int page, int size) {
        List<Row> rows = jdbc.query("""
            SELECT user_id, pseudo, country, role FROM profiles
            WHERE user_id <> ? AND LOWER(pseudo) LIKE ?
            ORDER BY pseudo LIMIT ? OFFSET ?""",
            (rs, i) -> new Row(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString("role").toUpperCase()),
            adminId, "%" + q.toLowerCase() + "%", size, page * size);
        return rows.stream().map(r -> toResponse(r, wallets.findById(r.userId())
            .orElseGet(() -> { var w = new PlayerWallet(); w.setUserId(r.userId()); return w; })))
            .toList();
    }

    @Transactional
    public AdminPlayerResponse gift(String adminId, String userId, GiftRequest g) {
        Row target = requireTarget(adminId, userId);
        if (g.packs() + g.coins() + g.xp() == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nothing to give");
        }
        PlayerWallet w = collection.lockWallet(userId);
        w.setPacks(w.getPacks() + g.packs());
        w.setCoins(w.getCoins() + g.coins());
        collection.addXp(w, g.xp());
        achievementService.checkAndUnlock(userId, w);
        audit(adminId, userId, "GIFT", "packs=%d coins=%d xp=%d".formatted(g.packs(), g.coins(), g.xp()));
        return toResponse(target, w);
    }

    @Transactional
    public AdminPlayerResponse resetDaily(String adminId, String userId) {
        Row target = requireTarget(adminId, userId);
        PlayerWallet w = collection.lockWallet(userId);
        w.setLastDailyPack(null);
        audit(adminId, userId, "RESET_DAILY", null);
        return toResponse(target, w);
    }

    @Transactional
    public void delete(String adminId, String userId) {
        requireTarget(adminId, userId);
        audit(adminId, userId, "DELETE_ACCOUNT", null);
        accountService.delete(userId);
    }

    private Row requireTarget(String adminId, String userId) {
        if (adminId.equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cannot target yourself");
        }
        List<Row> rows = jdbc.query("SELECT user_id, pseudo, country, role FROM profiles WHERE user_id = ?",
            (rs, i) -> new Row(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString("role").toUpperCase()), userId);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Player not found");
        return rows.get(0);
    }

    private AdminPlayerResponse toResponse(Row r, PlayerWallet w) {
        boolean daily = !LocalDate.now(PlayerCollectionService.ZONE).equals(w.getLastDailyPack());
        return new AdminPlayerResponse(r.userId(), r.pseudo(), r.country(),
            w.getCoins(), w.getPacks(), w.getXp(), collection.progressOf(w), daily, r.role());
    }

    private void audit(String adminId, String target, String action, String details) {
        jdbc.update("INSERT INTO admin_actions (id, admin_id, target_user_id, action, details) VALUES (?,?,?,?,?)",
            UUID.randomUUID(), adminId, target, action, details);
    }
}
