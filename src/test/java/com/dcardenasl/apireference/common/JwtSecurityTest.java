package com.dcardenasl.apireference.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dcardenasl.apireference.auth.AccessTokenIssuer;
import com.dcardenasl.apireference.common.error.GlobalExceptionHandler;
import com.dcardenasl.apireference.user.Role;
import com.dcardenasl.apireference.user.User;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** The real chain with real signed tokens: 401 and 403 are problems and only 401 carries the Bearer challenge. */
@WebMvcTest(value = ProbeController.class, properties = "app.jwt-secret=0123456789abcdef0123456789abcdef")
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, JsonConfig.class, AccessTokenIssuer.class
})
class JwtSecurityTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    AccessTokenIssuer issuer;

    private String token(Role role) {
        return issuer.issue(new User("someone@example.com", "Someone", "hash", role, Instant.now()));
    }

    @Test
    void adminTokenReachesAnAdminRoute() throws Exception {
        mvc.perform(get("/probe/admin").header("Authorization", "Bearer " + token(Role.ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.area").value("admin"));
    }

    @Test
    void userTokenOnAnAdminRouteIs403ProblemWithoutChallenge() throws Exception {
        mvc.perform(get("/probe/admin").header("Authorization", "Bearer " + token(Role.USER)))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:forbidden"))
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void invalidTokenIs401ProblemWithBearerChallenge() throws Exception {
        mvc.perform(get("/probe/admin").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:unauthorized"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void tokenSignedWithAnotherSecretIs401() throws Exception {
        String forged = new AccessTokenIssuer(
                        JwtConfig.encoder(JwtConfig.signingKey("ffffffffffffffffffffffffffffffff")),
                        new AppProperties("x", 900, 3600, "", ""),
                        java.time.Clock.systemUTC())
                .issue(new User("a@example.com", "A", "hash", Role.ADMIN, Instant.now()));
        mvc.perform(get("/probe/admin").header("Authorization", "Bearer " + forged))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void expiredTokenIs401() throws Exception {
        java.time.Clock past = java.time.Clock.fixed(Instant.now().minusSeconds(7200), java.time.ZoneOffset.UTC);
        String expired = new AccessTokenIssuer(
                        JwtConfig.encoder(JwtConfig.signingKey("0123456789abcdef0123456789abcdef")),
                        new AppProperties("x", 900, 3600, "", ""),
                        past)
                .issue(new User("a@example.com", "A", "hash", Role.ADMIN, Instant.now()));
        mvc.perform(get("/probe/admin").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }

    @Test
    void missingTokenIs401() throws Exception {
        mvc.perform(get("/probe/admin"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"));
    }
}
