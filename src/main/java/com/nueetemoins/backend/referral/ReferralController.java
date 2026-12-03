package com.nueetemoins.backend.referral;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/referral")
@RequiredArgsConstructor
public class ReferralController {
    private final ReferralService referrals;

    @GetMapping
    public ReferralService.Overview overview(@RequestAttribute("userId") String userId) {
        return referrals.overview(userId);
    }
}