package com.nueetemoins.backend.event.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record EventAdminDto(
    String code, String kind, boolean enabled,
    Map<String, TextPair> translations,
    Map<String, LocalDate> countries,
    List<DayDto> days) {
  public record TextPair(String title, String description) {}
  public record DayDto(int day, int xp, int coins, int packs,
                       UUID frescoId, Integer frescoPiece, Map<String, String> challenge) {}
}