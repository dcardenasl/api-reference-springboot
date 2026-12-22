package com.dcardenasl.apireference.auth;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dcardenasl.apireference.common.JsonConfig;
import com.dcardenasl.apireference.common.JwtConfig;
import com.dcardenasl.apireference.common.SecurityConfig;
import com.dcardenasl.apireference.common.error.GlobalExceptionHandler;
import com.dcardenasl.apireference.health.HealthController;
import com.dcardenasl.apireference.user.Role;
import com.dcardenasl.apireference.user.User;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(
        value = {AuthController.class, HealthController.class},
        properties = "app.jwt-secret=0123456789abcdef0123456789abcdef")
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, JsonConfig.class, AccessTokenIssuer.class
})
class LogoutSecurityTest {

    private static final String LOGOUT = "/api/v1/auth/logout";

    @Autowired
    MockMvc mvc;

    @Autowired
    AccessTokenIssuer issuer;

    @MockitoBean
    AuthService service;

    private ResultActions anonymous(String body) throws Exception {
        return mvc.perform(post(LOGOUT).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectUnauthorized(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:unauthorized"))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void withoutATokenAndAValidBodyIs401Problem() throws Exception {
        expectUnauthorized(anonymous("{\"refresh_token\":\"abc\"}"));
        verifyNoInteractions(service);
    }

    @Test
    void withoutATokenAndAnEmptyBodyIs401Problem() throws Exception {
        expectUnauthorized(anonymous("{}"));
        expectUnauthorized(mvc.perform(post(LOGOUT)));
        verifyNoInteractions(service);
    }

    @Test
    void withAnInvalidTokenIs401Problem() throws Exception {
        expectUnauthorized(mvc.perform(post(LOGOUT)
                .header("Authorization", "Bearer not.a.jwt")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"refresh_token\":\"abc\"}")));
        verifyNoInteractions(service);
    }

    @Test
    void withATokenIs204() throws Exception {
        String access = issuer.issue(new User("a@example.com", "A", "hash", Role.USER, Instant.now()));
        mvc.perform(post(LOGOUT)
                        .header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refresh_token\":\"abc\"}"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(service).logout("abc");
    }

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/api/v1/health")).andExpect(status().isOk());
    }

    @Test
    void loginAndRefreshArePublic() throws Exception {
        // An empty body fails validation (422), which proves the request passed the security filter.
        for (String path : new String[] {"/api/v1/auth/login", "/api/v1/auth/refresh"}) {
            mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isUnprocessableContent());
        }
    }

    @Test
    void anyOtherRouteRequiresAuthentication() throws Exception {
        expectUnauthorized(mvc.perform(get("/api/v1/users")));
        expectUnauthorized(mvc.perform(get("/api/v1/auth/me")));
    }
}
