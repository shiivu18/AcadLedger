package com.acadledger.controller;

import com.acadledger.dto.TranscriptDtos.PublicVerificationResponse;
import com.acadledger.service.TranscriptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/verify")
@Tag(name = "Public Verification", description = "Unauthenticated cryptographic transcript verification")
public class PublicVerificationController {

    private final TranscriptService transcriptService;

    public PublicVerificationController(TranscriptService transcriptService) {
        this.transcriptService = transcriptService;
    }

    @GetMapping("/{verificationCode}")
    @Operation(summary = "Verify a published transcript snapshot using its HMAC-SHA256 signature")
    public PublicVerificationResponse verify(@PathVariable String verificationCode) {
        return transcriptService.verifyByCode(verificationCode);
    }
}
