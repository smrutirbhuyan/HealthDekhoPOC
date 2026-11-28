package com.healthdekho.insurance.claim.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.healthdekho.insurance.claim.dto.ClaimView;
import com.healthdekho.insurance.claim.dto.ReviewClaimRequest;
import com.healthdekho.insurance.claim.dto.SubmitClaimRequest;
import com.healthdekho.insurance.claim.service.ClaimService;

@RestController
@RequestMapping("/api/claims")
public class ClaimController {

    private final ClaimService claims;

    public ClaimController(ClaimService claims) {
        this.claims = claims;
    }

    @GetMapping
    public List<ClaimView> list(Authentication authentication) {
        return claims.list(authentication);
    }

    @PostMapping
    public ClaimView submit(Authentication authentication, @Valid @RequestBody SubmitClaimRequest request) {
        return claims.submit(authentication.getName(), request);
    }

    @PutMapping("/{claimNumber}/review")
    public ClaimView review(Authentication authentication, @PathVariable String claimNumber,
                            @Valid @RequestBody ReviewClaimRequest request) {
        return claims.review(claimNumber, request, authentication);
    }
}
