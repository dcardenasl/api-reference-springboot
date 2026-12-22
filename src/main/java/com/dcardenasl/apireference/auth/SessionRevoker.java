package com.dcardenasl.apireference.auth;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ends every session of a user by revoking all their refresh tokens. The user feature calls it when an account is
 * deactivated, deleted or changes its password (Annex A.6); it joins the caller's transaction.
 */
@Service
public class SessionRevoker {

    private final RefreshTokenRepository refreshTokens;
    private final Clock clock;

    public SessionRevoker(RefreshTokenRepository refreshTokens, Clock clock) {
        this.refreshTokens = refreshTokens;
        this.clock = clock;
    }

    /** Pending changes are flushed and the persistence context is cleared (see the repository query). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void revokeAll(UUID userId) {
        refreshTokens.revokeAllOfUser(userId, clock.instant());
    }
}
