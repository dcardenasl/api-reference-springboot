# 0003. JWT access tokens with refresh token rotation

Status: Accepted

## Context

Clients need short-lived credentials that the API can check without a database lookup, and a way to end a session
and to detect a stolen refresh token.

## Decision

- Access tokens are JWTs signed with HS256 (`NimbusJwtEncoder` and the Spring Security resource server). The secret
  comes from `JWT_SECRET` and must have at least 32 characters.
- Refresh tokens are 32 random bytes, opaque to the client. Only their SHA-256 is stored, in `refresh_tokens`, with a
  `family_id`.
- Each refresh revokes the used token and issues a new one in the same family. Presenting an already revoked token
  revokes the whole family and answers 401.
- Logout revokes the family of the given token. Passwords are hashed with BCrypt.

## Consequences

A leaked database does not expose usable refresh tokens, and reuse of a rotated token ends the session. Access
tokens cannot be revoked before they expire (900 seconds by default).
