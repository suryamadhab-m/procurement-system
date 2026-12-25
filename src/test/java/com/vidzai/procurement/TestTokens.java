package com.vidzai.procurement;

import com.vidzai.procurement.security.JwtService;
import org.springframework.stereotype.Component;

/** Test helper: a valid "Bearer ..." header value for a user id. */
@Component
public class TestTokens {

    private final JwtService jwtService;

    public TestTokens(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    public String bearer(Object userId) {
        return "Bearer " + jwtService.generate(Long.valueOf(String.valueOf(userId)));
    }
}