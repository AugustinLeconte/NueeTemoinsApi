package com.nueetemoins.backend.profile;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final JdbcTemplate jdbc;

    @Transactional
    public void delete(String userId) {
        //  Mini-jeux : tables enfants (ElementCollection) d'abord, puis les parties
        jdbc.update("""
            DELETE FROM guess_card_attempts
            WHERE game_id IN (SELECT id FROM guess_card_games WHERE user_id = ?)""", userId);
        jdbc.update("DELETE FROM guess_card_games WHERE user_id = ?", userId);

        jdbc.update("""
            DELETE FROM memory_game_matched
            WHERE game_id IN (SELECT id FROM memory_games WHERE user_id = ?)""", userId);
        jdbc.update("DELETE FROM memory_games WHERE user_id = ?", userId);

        jdbc.update("DELETE FROM minigame_results WHERE user_id = ?", userId);

        //  Succès
        jdbc.update("DELETE FROM player_achievements WHERE user_id = ?", userId);

        //  Collection : cartes, illustrations, packs réclamés, portefeuille
        jdbc.update("DELETE FROM player_cards WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM player_arts WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM player_pack_claims WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM player_wallets WHERE user_id = ?", userId);

        //  Amitiés (dans les deux sens)
        jdbc.update("DELETE FROM friendships WHERE requester_id = ? OR addressee_id = ?", userId, userId);

        // Evenements
        jdbc.update("DELETE FROM event_completions WHERE user_id = ?", userId);
        jdbc.update("DELETE FROM player_fresco_pieces WHERE user_id = ?", userId);

        // Parrainage
        jdbc.update("DELETE FROM referral_rewards WHERE referrer_id = ? OR referee_id = ?", userId, userId);
        jdbc.update("DELETE FROM referrals WHERE referrer_id = ? OR referee_id = ?", userId, userId);

        //  Profil
        jdbc.update("DELETE FROM profiles WHERE user_id = ?", userId);
    }
}