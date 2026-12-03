package com.nueetemoins.backend.referral;

import java.security.SecureRandom;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReferralService {

    public record Milestone(int level, int packs) {}
    public record Invited(String pseudo, Instant joinedAt, int reached, long packs) {}
    public record Overview(String code, List<Milestone> milestones, List<Invited> invited, long totalPacks) {}

    public static final List<Milestone> MILESTONES = List.of(
        new Milestone(5, 1), new Milestone(10, 2), new Milestone(25, 5), new Milestone(50, 10));

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // sans 0/O/1/I
    private static final SecureRandom RNG = new SecureRandom();

    private final JdbcTemplate jdbc;

    /* ---------- Code de parrainage ---------- */

    public String newUniqueCode() {
        while (true) {
            StringBuilder sb = new StringBuilder(8);
            for (int i = 0; i < 8; i++) sb.append(ALPHABET.charAt(RNG.nextInt(ALPHABET.length())));
            String code = sb.toString();
            Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM profiles WHERE referral_code = ?", Integer.class, code);
            if (n != null && n == 0) return code;
        }
    }

    /** Retourne le code du joueur, le génère s'il n'existe pas encore (anciens comptes). */
    public String codeOf(String userId) {
        List<String> rows = jdbc.queryForList("SELECT referral_code FROM profiles WHERE user_id = ?", String.class, userId);
        if (!rows.isEmpty() && rows.get(0) != null) return rows.get(0);
        String code = newUniqueCode();
        jdbc.update("UPDATE profiles SET referral_code = ? WHERE user_id = ? AND referral_code IS NULL", code, userId);
        return jdbc.queryForObject("SELECT referral_code FROM profiles WHERE user_id = ?", String.class, userId);
    }

    /** Appelé à la création du profil. Ne bloque jamais l'inscription si le code est invalide. */
    public void register(String refereeId, String code) {
        if (code == null || code.isBlank()) return;
        List<String> r = jdbc.queryForList(
            "SELECT user_id FROM profiles WHERE referral_code = ?", String.class, code.trim().toUpperCase());
        if (r.isEmpty()) return;
        String referrerId = r.get(0);
        if (referrerId.equals(refereeId)) return;
        // Anti-cycle : A ne peut pas parrainer B si B a déjà parrainé A
        Integer cycle = jdbc.queryForObject(
            "SELECT COUNT(*) FROM referrals WHERE referee_id = ? AND referrer_id = ?", Integer.class, referrerId, refereeId);
        if (cycle != null && cycle > 0) return;
        jdbc.update("INSERT INTO referrals (referee_id, referrer_id) VALUES (?, ?) ON CONFLICT DO NOTHING",
            refereeId, referrerId);
    }

    /* ---------- Paliers ---------- */

    /** À appeler avec le niveau actuel du filleul : crédite les packs du parrain pour chaque palier franchi. */
    @Transactional
    public void onLevel(String userId, int level) {
        List<String> ref = jdbc.queryForList("SELECT referrer_id FROM referrals WHERE referee_id = ?", String.class, userId);
        if (ref.isEmpty()) return;
        String referrerId = ref.get(0);
        for (Milestone m : MILESTONES) {
            if (level < m.level()) break;
            int inserted = jdbc.update("""
                INSERT INTO referral_rewards (referee_id, milestone, referrer_id, packs)
                VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING""", userId, m.level(), referrerId, m.packs());
            if (inserted == 1) {
                int credited = jdbc.update(
                    "UPDATE player_wallets SET packs = packs + ? WHERE user_id = ?", m.packs(), referrerId);
                if (credited == 0) { // le parrain n'a pas encore de wallet : on annule pour réessayer plus tard
                    jdbc.update("DELETE FROM referral_rewards WHERE referee_id = ? AND milestone = ?", userId, m.level());
                }
            }
        }
    }

    /* ---------- Métriques pour les achievements ---------- */

    public int countInvited(String referrerId) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM referrals WHERE referrer_id = ?", Integer.class, referrerId);
        return n == null ? 0 : n;
    }

    /** Nombre de filleuls ayant atteint (au moins) ce palier. */
    public int countReached(String referrerId, int milestone) {
        Integer n = jdbc.queryForObject(
            "SELECT COUNT(*) FROM referral_rewards WHERE referrer_id = ? AND milestone = ?",
            Integer.class, referrerId, milestone);
        return n == null ? 0 : n;
    }

    /* ---------- Écran front ---------- */

    public Overview overview(String userId) {
        String code = codeOf(userId);
        List<Invited> invited = jdbc.query("""
            SELECT p.pseudo, r.created_at,
                   COALESCE(MAX(rw.milestone), 0) AS reached,
                   COALESCE(SUM(rw.packs), 0)     AS packs
            FROM referrals r
            JOIN profiles p ON p.user_id = r.referee_id
            LEFT JOIN referral_rewards rw ON rw.referee_id = r.referee_id AND rw.referrer_id = r.referrer_id
            WHERE r.referrer_id = ?
            GROUP BY p.pseudo, r.created_at
            ORDER BY r.created_at DESC""",
            (rs, i) -> {
                Timestamp ts = rs.getTimestamp("created_at");
                return new Invited(rs.getString("pseudo"), ts.toInstant(), rs.getInt("reached"), rs.getLong("packs"));
            }, userId);
        long total = invited.stream().mapToLong(Invited::packs).sum();
        return new Overview(code, MILESTONES, invited, total);
    }
}