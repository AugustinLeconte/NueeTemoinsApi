package com.nueetemoins.backend.profile.dto;

public record ProfileRequest(String pseudo, String country, String language, boolean acceptTerms, String referralCode) {}

