package com.nueetemoins.backend.player.dto;

import java.time.MonthDay;
import java.util.List;
import java.util.Map;

public record PoolSaint(Map<String, MonthDay> feasts, List<PoolArt> arts) {}

