package com.nueetemoins.backend.card;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.nueetemoins.backend.family.Family;

public interface CardRepository extends JpaRepository<Card, UUID> {
    Optional<Card> findByPublicId(String publicId);
    boolean existsByPublicId(String publicId);
    boolean existsByFamiliesContaining(Family family);

    @Query("""
    select distinct c from Card c
    join c.feastDates f
    where f.month = :month and f.day = :day
      and (f.countryCode = :country
           or (f.countryCode = :fallback
               and not exists (select 1 from CardFeastDate o
                               where o.card = c and o.countryCode = :country)))
    """)
    List<Card> findByEffectiveFeastDate(@Param("country") String country,
                                        @Param("fallback") String fallback,
                                        @Param("month") int month,
                                        @Param("day") int day);

    List<Card> findByGuessCardEnabledTrue();
}

