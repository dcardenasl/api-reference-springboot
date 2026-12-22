package com.dcardenasl.apireference.auth;

import com.dcardenasl.apireference.common.AppProperties;
import com.dcardenasl.apireference.user.User;
import com.dcardenasl.apireference.user.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sign in, renewal with rotation and sign out. Every credential failure raises the same
 * {@link BadCredentialsException}, which the security entry point turns into the one 401 problem.
 */
@Service
public class AuthService {

    private static final int REFRESH_TOKEN_BYTES = 32;

    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final AccessTokenIssuer accessTokens;
    private final AppProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    /** Compared when the email is unknown, so that an unknown email costs as much as a wrong password. */
    private final String decoyHash;

    public AuthService(
            UserRepository users,
            RefreshTokenRepository refreshTokens,
            PasswordEncoder passwordEncoder,
            AccessTokenIssuer accessTokens,
            AppProperties properties,
            Clock clock) {
        this.users = users;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
        this.accessTokens = accessTokens;
        this.properties = properties;
        this.clock = clock;
        this.decoyHash = passwordEncoder.encode("decoy-password-never-used");
    }

    @Transactional
    public TokenPair login(String email, String password) {
        Optional<User> found = users.findByEmailIgnoreCase(email);
        String hash = found.map(User::getPasswordHash).orElse(decoyHash);
        boolean matches = passwordMatches(password, hash);
        if (found.isEmpty() || !matches || !found.get().isActive()) {
            throw invalidCredentials();
        }
        return issuePair(found.get(), UUID.randomUUID());
    }

    /**
     * The 401 of a reused token must not roll back the revocation of its family, hence {@code noRollbackFor}.
     */
    @Transactional(noRollbackFor = BadCredentialsException.class)
    public TokenPair refresh(String refreshToken) {
        RefreshToken stored = refreshTokens.findByTokenHash(hash(refreshToken)).orElseThrow(this::invalidCredentials);
        Instant now = clock.instant();
        if (stored.isRevoked()) {
            refreshTokens.revokeFamily(stored.getFamilyId(), now);
            throw invalidCredentials();
        }
        if (stored.isExpired(now)) {
            throw invalidCredentials();
        }
        Optional<User> user = users.findById(stored.getUserId());
        if (user.isEmpty() || !user.get().isActive()) {
            refreshTokens.revokeFamily(stored.getFamilyId(), now);
            throw invalidCredentials();
        }
        stored.revoke(now);
        refreshTokens.save(stored);
        return issuePair(user.get(), stored.getFamilyId());
    }

    /** Revokes the whole family of the token; an unknown token is not an error. */
    @Transactional
    public void logout(String refreshToken) {
        refreshTokens
                .findByTokenHash(hash(refreshToken))
                .ifPresent(stored -> refreshTokens.revokeFamily(stored.getFamilyId(), clock.instant()));
    }

    private TokenPair issuePair(User user, UUID familyId) {
        Instant now = clock.instant();
        String opaque = newOpaqueToken();
        refreshTokens.save(new RefreshToken(
                user.getId(), familyId, hash(opaque), now, now.plusSeconds(properties.refreshTokenTtlSeconds())));
        return TokenPair.of(accessTokens.issue(user), opaque, accessTokens.expiresInSeconds());
    }

    private boolean passwordMatches(String password, String hash) {
        try {
            return passwordEncoder.matches(password, hash);
        } catch (IllegalArgumentException tooLongForBcrypt) {
            return false;
        }
    }

    private String newOpaqueToken() {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** The lowercase hex SHA-256 that is stored in {@code refresh_tokens.token_hash}. */
    static String hash(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private BadCredentialsException invalidCredentials() {
        return new BadCredentialsException("Invalid credentials.");
    }
}
