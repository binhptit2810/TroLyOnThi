package com.cohortprep.trolyonthi.pets;

import com.cohortprep.trolyonthi.auth.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pet")
class PetController {
    private final PetService service;

    PetController(PetService service) {
        this.service = service;
    }

    @GetMapping
    PetDto.Profile get(@AuthenticationPrincipal UserPrincipal user) {
        return service.get(user.getId());
    }

    @PutMapping
    PetDto.Profile save(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody PetDto.Settings data) {
        return service.save(user.getId(), data);
    }

    @PostMapping("/skip")
    PetDto.Profile skip(@AuthenticationPrincipal UserPrincipal user) {
        return service.skip(user.getId());
    }

    @PostMapping("/chat")
    PetDto.Reply chat(@AuthenticationPrincipal UserPrincipal user, @Valid @RequestBody PetDto.Chat data) {
        return service.chat(user.getId(), data);
    }
}
