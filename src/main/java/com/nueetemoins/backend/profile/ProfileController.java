package com.nueetemoins.backend.profile;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.nueetemoins.backend.profile.ProfileService.Info;
import com.nueetemoins.backend.profile.dto.LanguageRequest;
import com.nueetemoins.backend.profile.dto.ProfileRequest;
import com.nueetemoins.backend.profile.dto.TutorialRequest;
import com.nueetemoins.backend.referral.ReferralService;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class ProfileController {
    private final JdbcTemplate jdbc;
    private final ProfileService profileService;
    private final AccountService accountService;
    private final ReferralService referralService;

    record PatronRequest(String cardId) {}

    @PostMapping("/api/profile")
    public ResponseEntity<?> create(@RequestAttribute("userId") String userId,
                                    @RequestBody ProfileRequest p) {
        if (!p.acceptTerms()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Terms must be accepted");
        }
        try {
            String pseudo = p.pseudo().replaceAll("[\\s\\u00A0]+", " ").trim();
            jdbc.update("""
                INSERT INTO profiles (user_id, pseudo, country, language, terms_accepted_version, terms_accepted_at, referral_code)
                VALUES (?,?,?,?,?,CURRENT_TIMESTAMP,?)""",
                userId, pseudo, p.country(), p.language(), ProfileService.TERMS_VERSION, referralService.newUniqueCode());
            referralService.register(userId, p.referralCode());
            return ResponseEntity.ok().build();
        } catch (DuplicateKeyException e) {
            return ResponseEntity.status(409).body("Pseudo déjà pris");
        }
    }

    @GetMapping("/api/profile")
    public Info me(@RequestAttribute("userId") String userId) {
        return profileService.require(userId);
    }

    @PutMapping("/api/profile/patron")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setPatron(@RequestAttribute("userId") String userId, @RequestBody PatronRequest r) {
        profileService.setPatron(userId, r.cardId());
    }

    @PutMapping("/api/profile/terms")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void acceptTerms(@RequestAttribute("userId") String userId) {
        profileService.acceptTerms(userId);
    }

    @DeleteMapping("/api/profile")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAccount(@RequestAttribute("userId") String userId) {
        accountService.delete(userId);
    }

    @PutMapping("/api/profile/language")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setLanguage(@RequestAttribute("userId") String userId, @RequestBody LanguageRequest r) {
        profileService.setLanguage(userId, r.language());
    }

    @PutMapping("/api/profile/tutorial")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setTutorial(@RequestAttribute("userId") String userId, @RequestBody TutorialRequest r) {
        profileService.setTutorialCompleted(userId, r.completed());
    }

    @GetMapping("/api/profile/patron")
    public ResponseEntity<ProfileService.PatronDto> getPatron(
            @RequestAttribute("userId") String userId,
            @RequestParam(defaultValue = "en") String lang) {
        return profileService.patronOf(userId, lang)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.noContent().build());
    }
}