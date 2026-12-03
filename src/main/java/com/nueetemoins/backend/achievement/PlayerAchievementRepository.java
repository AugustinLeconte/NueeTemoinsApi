package com.nueetemoins.backend.achievement;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlayerAchievementRepository extends JpaRepository<PlayerAchievement, UUID> {

    List<PlayerAchievement> findByUserId(String userId);

    @Query("select a.code from PlayerAchievement a where a.userId = :userId")
    Set<String> findCodesByUserId(@Param("userId") String userId);

    @Modifying
    @Query("update PlayerAchievement a set a.claimedAt = :now " +
        "where a.userId = :userId and a.code = :code and a.claimedAt is null")
    int markClaimed(@Param("userId") String userId, @Param("code") String code, @Param("now") Instant now);
}