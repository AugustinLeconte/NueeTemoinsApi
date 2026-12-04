package com.nueetemoins.backend.minigame;

import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nueetemoins.backend.profile.ProfileService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GlobalLeaderboardService {

    private static final int TOP = 3;
    private static final int MIN_PLAYS_OVERALL = 5;
    private static final int MIN_PLAYS_GAME = 5; // par jeu, et requis dans CHAQUE jeu pour le général

    private final MiniGameResultRepository repo;
    private final ProfileService profiles;

    /** Ligne d'un classement par jeu. */
    public record GameEntry(int rank, String player, double avgXp, Double avgAttempts,
                            Double avgDurationMs, long plays) {}
    public record GameRanking(List<GameEntry> top, GameEntry me, int minPlays, long myPlays) {}

    /** Ligne du classement général : gameRanks = rang du joueur dans chaque jeu où il est classé. */
    public record OverallEntry(int rank, String player, double score, long plays,
                               Map<MiniGameType, Integer> gameRanks) {}


    public record OverallRanking(List<OverallEntry> top, OverallEntry me, int minPlays, long myPlays, long remaining) {}

    public record GlobalLeaderboard(OverallRanking overall, Map<MiniGameType, GameRanking> byGame) {}

    private record Stat(String userId, MiniGameType game, double avgXp, Double avgAttempts,
                        Double avgDurationMs, long plays) {}
    private record Agg(String userId, double score, long plays) {}

    @Transactional(readOnly = true)
    public GlobalLeaderboard get(String userId) {
        List<Stat> stats = repo.findAveragesPerUserAndGame().stream()
            .map(a -> new Stat(a.getUserId(), a.getGame(), a.getAvgXp(),
                a.getAvgAttempts() == null ? null : round1(a.getAvgAttempts()),
                a.getAvgDurationMs() == null ? null : (double) Math.round(a.getAvgDurationMs()),
                a.getPlays()))
            .toList();

        // ---- Classement par jeu ----
        Map<MiniGameType, List<Stat>> perGame = new EnumMap<>(MiniGameType.class);
        Map<MiniGameType, Map<String, Integer>> gameRanks = new EnumMap<>(MiniGameType.class);
        for (MiniGameType g : MiniGameType.values()) {
            List<Stat> ranked = stats.stream()
                .filter(s -> s.game() == g && s.plays() >= MIN_PLAYS_GAME)
                .sorted(Comparator.comparingDouble(Stat::avgXp).reversed()
                    .thenComparing(Comparator.comparingLong(Stat::plays).reversed()))
                .toList();
            perGame.put(g, ranked);
            Map<String, Integer> ranks = new HashMap<>();
            for (int i = 0; i < ranked.size(); i++) ranks.put(ranked.get(i).userId(), i + 1);
            gameRanks.put(g, ranks);
        }

        // ---- Classement général : uniquement ceux classés dans TOUS les jeux ----
        Map<String, List<Stat>> byUser = stats.stream().collect(Collectors.groupingBy(Stat::userId));
        List<Agg> overall = byUser.entrySet().stream()
            .filter(e -> gameRanks.values().stream().allMatch(m -> m.containsKey(e.getKey())))
            .map(e -> new Agg(e.getKey(),
                e.getValue().stream().mapToDouble(Stat::avgXp).average().orElse(0),
                e.getValue().stream().mapToLong(Stat::plays).sum()))
            .sorted(Comparator.comparingDouble(Agg::score).reversed()
                .thenComparing(Comparator.comparingLong(Agg::plays).reversed()))
            .toList();

        // ---- Pseudos : tous les tops + moi, en une seule requête ----
        Set<String> ids = new HashSet<>(List.of(userId));
        overall.stream().limit(TOP).forEach(a -> ids.add(a.userId()));
        perGame.values().forEach(l -> l.stream().limit(TOP).forEach(s -> ids.add(s.userId())));
        Map<String, String> pseudos = profiles.pseudosOf(new ArrayList<>(ids));

        // ---- Assemblage ----
        List<Stat> mine = byUser.getOrDefault(userId, List.of());

        List<OverallEntry> top = new ArrayList<>();
        for (int i = 0; i < Math.min(TOP, overall.size()); i++)
            top.add(overallEntry(i + 1, overall.get(i), pseudos, gameRanks));
        OverallEntry me = null;
        for (int i = 0; i < overall.size(); i++) {
            if (overall.get(i).userId().equals(userId)) {
                me = overallEntry(i + 1, overall.get(i), pseudos, gameRanks);
                break;
            }
        }
        long remaining = Arrays.stream(MiniGameType.values())
            .mapToLong(g -> Math.max(0, MIN_PLAYS_GAME - mine.stream()
                .filter(s -> s.game() == g).mapToLong(Stat::plays).sum()))
            .sum();
        OverallRanking overallRanking = new OverallRanking(top, me, MIN_PLAYS_GAME,
            mine.stream().mapToLong(Stat::plays).sum(), remaining);

        Map<MiniGameType, GameRanking> byGame = new EnumMap<>(MiniGameType.class);
        perGame.forEach((g, ranked) -> {
            List<GameEntry> gTop = new ArrayList<>();
            for (int i = 0; i < Math.min(TOP, ranked.size()); i++)
                gTop.add(gameEntry(i + 1, ranked.get(i), pseudos));
            GameEntry gMe = null;
            for (int i = 0; i < ranked.size(); i++) {
                if (ranked.get(i).userId().equals(userId)) { gMe = gameEntry(i + 1, ranked.get(i), pseudos); break; }
            }
            long myPlays = mine.stream().filter(s -> s.game() == g).mapToLong(Stat::plays).sum();
            byGame.put(g, new GameRanking(gTop, gMe, MIN_PLAYS_GAME, myPlays));
        });

        return new GlobalLeaderboard(overallRanking, byGame);
    }

    private static OverallEntry overallEntry(int rank, Agg a, Map<String, String> pseudos,
                                             Map<MiniGameType, Map<String, Integer>> gameRanks) {
        Map<MiniGameType, Integer> ranks = new EnumMap<>(MiniGameType.class);
        gameRanks.forEach((g, m) -> {
            Integer r = m.get(a.userId());
            if (r != null) ranks.put(g, r);
        });
        return new OverallEntry(rank, pseudos.getOrDefault(a.userId(), "?"),
            round1(a.score()), a.plays(), ranks);
    }

    private static GameEntry gameEntry(int rank, Stat s, Map<String, String> pseudos) {
        return new GameEntry(rank, pseudos.getOrDefault(s.userId(), "?"), round1(s.avgXp()),
            s.avgAttempts(), s.avgDurationMs(), s.plays());
    }

    private static double round1(double v) { return Math.round(v * 10) / 10.0; }
}