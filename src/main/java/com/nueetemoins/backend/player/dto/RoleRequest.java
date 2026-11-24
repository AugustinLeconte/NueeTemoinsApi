package com.nueetemoins.backend.player.dto;

import com.nueetemoins.backend.profile.Role;

import jakarta.validation.constraints.NotNull;

public record RoleRequest(@NotNull Role role) {}
