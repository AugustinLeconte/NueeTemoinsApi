package com.nueetemoins.backend.card;

import java.lang.annotation.*;
import org.springframework.cache.annotation.CacheEvict;

@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@CacheEvict(cacheNames = {"cardList", "cardOne", "saintsOfDay", "shopPool",
                          "packPool", "cardSummary", "cardNames"}, allEntries = true)
public @interface EvictCardCaches {}