package com.securebank.controller;

import com.securebank.dto.BankingDtos.*;
import com.securebank.security.UserPrincipal;
import com.securebank.service.BeneficiaryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/beneficiaries")
public class BeneficiaryController {
    private final BeneficiaryService service;

    public BeneficiaryController(BeneficiaryService service) {
        this.service = service;
    }

    @GetMapping
    public List<BeneficiaryView> list(@AuthenticationPrincipal UserPrincipal me) {
        return service.list(me.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BeneficiaryView add(@AuthenticationPrincipal UserPrincipal me, @Valid @RequestBody AddBeneficiary request) {
        return service.add(me.id(), request);
    }

    @PutMapping("/{id}")
    public BeneficiaryView rename(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                                  @Valid @RequestBody UpdateBeneficiary request) {
        return service.rename(me.id(), id, request.nickname());
    }

    @PostMapping("/{id}/verify")
    public BeneficiaryView verify(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id,
                                  @Valid @RequestBody PasswordConfirm request) {
        return service.verify(me.id(), id, request.password());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@AuthenticationPrincipal UserPrincipal me, @PathVariable Long id) {
        service.remove(me.id(), id);
    }
}
