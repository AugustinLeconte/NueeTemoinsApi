package com.nueetemoins.backend.card;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.nueetemoins.backend.card.dto.CardAdminResponse;
import com.nueetemoins.backend.card.dto.CardRequest;
import com.nueetemoins.backend.card.dto.CardResponse;
import com.nueetemoins.backend.card.dto.FeastDateRequest;
import com.nueetemoins.backend.card.dto.TranslationRequest;
import com.nueetemoins.backend.profile.RequireRole;
import com.nueetemoins.backend.profile.Role;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;

    @GetMapping
    public List<CardResponse> getAll(@RequestParam(required = false) String lang,
                                     @RequestParam(required = false) String country) {
        return cardService.findAll(lang, country);
    }

    @GetMapping("/{publicId}")
    public CardResponse getOne(@PathVariable String publicId,
                               @RequestParam(required = false) String lang,
                               @RequestParam(required = false) String country) {
        return cardService.findByPublicId(publicId, lang, country);
    }

    @GetMapping("/today")
    public List<CardResponse> getSaintsOfTheDay(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String lang,
            @RequestParam(required = false) String country) {
        return cardService.findSaintsOfTheDay(date, lang, country);
    }

    @GetMapping("/{publicId}/admin")
    @RequireRole({Role.ADMIN, Role.TRANSLATOR})
    public CardAdminResponse getAdmin(@PathVariable String publicId) { return cardService.findAdmin(publicId); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @RequireRole({Role.ADMIN, Role.TRANSLATOR})
    public CardResponse create(@Valid @RequestBody CardRequest request,
                               @RequestParam(required = false) String lang,
                               @RequestParam(required = false) String country) {
        return cardService.create(request, lang, country);
    }

    @PutMapping("/{publicId}/translations/{locale}")
    @RequireRole({Role.ADMIN, Role.TRANSLATOR})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void putTranslation(@PathVariable String publicId, @PathVariable String locale,
                               @Valid @RequestBody TranslationRequest request) {
        cardService.putTranslation(publicId, locale, request);
    }

    @PutMapping("/{publicId}/families")
    @RequireRole({Role.ADMIN, Role.TRANSLATOR})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void putFamilies(@PathVariable String publicId,
                            @RequestBody @NotEmpty List<String> families) {
        cardService.putFamilies(publicId, families);
    }

    @PutMapping("/{publicId}/feast-dates/{countryCode}")
    @RequireRole({Role.ADMIN, Role.TRANSLATOR})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void putFeastDate(@PathVariable String publicId, @PathVariable String countryCode,
                             @Valid @RequestBody FeastDateRequest request) {
        cardService.putFeastDate(publicId, countryCode, request);
    }

    @PutMapping("/{publicId}")
    @RequireRole({Role.ADMIN, Role.TRANSLATOR})
    public CardResponse update(@PathVariable String publicId, @Valid @RequestBody CardRequest request,
                               @RequestParam(required = false) String lang,
                               @RequestParam(required = false) String country) {
        return cardService.update(publicId, request, lang, country);
    }

    @DeleteMapping("/{publicId}")
    @RequireRole({Role.ADMIN})
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String publicId) { cardService.delete(publicId); }
}
