package com.dailycollection.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TokenRevocationService {
    private final RevokedTokenRepository repository;
    private final JwtService jwtService;

    @Transactional
    public void revoke(String token) {
        Instant now = Instant.now();
        repository.deleteByExpiresAtBefore(now);
        RevokedToken revokedToken = new RevokedToken();
        revokedToken.setTokenHash(hash(token));
        revokedToken.setExpiresAt(jwtService.extractExpiration(token));
        revokedToken.setRevokedAt(now);
        repository.save(revokedToken);
    }

    @Transactional(readOnly = true)
    public boolean isRevoked(String token) {
        return repository.existsById(hash(token));
    }

    private String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }
}
