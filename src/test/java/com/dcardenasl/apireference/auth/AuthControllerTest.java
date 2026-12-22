package com.dcardenasl.apireference.auth;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dcardenasl.apireference.common.JsonConfig;
import com.dcardenasl.apireference.common.JwtConfig;
import com.dcardenasl.apireference.common.SecurityConfig;
import com.dcardenasl.apireference.common.error.GlobalExceptionHandler;
import com.dcardenasl.apireference.user.Role;
import com.dcardenasl.apireference.user.User;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(value = AuthController.class, properties = "app.jwt-secret=0123456789abcdef0123456789abcdef")
@Import({SecurityConfig.class, JwtConfig.class, GlobalExceptionHandler.class, JsonConfig.class, AccessTokenIssuer.class
})
class AuthControllerTest {

    private static final String PROBLEM = "application/problem+json";

    @Autowired
    MockMvc mvc;

    @Autowired
    AccessTokenIssuer issuer;

    @MockitoBean
    AuthService service;

    private ResultActions send(String path, String body) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static String login(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    @Test
    void loginReturnsAccessAndRefreshTokensWithoutAToken() throws Exception {
        when(service.login("admin@example.com", "correct-horse-battery"))
                .thenReturn(TokenPair.of("jwt.value.here", "r".repeat(43), 900));
        send("/api/v1/auth/login", login("admin@example.com", "correct-horse-battery"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.access_token").value("jwt.value.here"))
                .andExpect(jsonPath("$.refresh_token").value("r".repeat(43)))
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andExpect(jsonPath("$.expires_in").value(900));
    }

    @Test
    void badUnknownAndInactiveCredentialsGiveTheSame401() throws Exception {
        // The service raises one exception type for all three causes (see AuthServiceTest).
        when(service.login(anyString(), anyString())).thenThrow(new BadCredentialsException("Invalid credentials."));
        String first = send("/api/v1/auth/login", login("admin@example.com", "wrong-password"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:unauthorized"))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.errors").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String second = send("/api/v1/auth/login", login("nobody@example.com", "whatever-password"))
                .andExpect(status().isUnauthorized())
                .andReturn()
                .getResponse()
                .getContentAsString();
        org.assertj.core.api.Assertions.assertThat(second).isEqualTo(first);
    }

    @Test
    void refreshWithAReusedOrUnknownTokenIs401Problem() throws Exception {
        when(service.refresh(anyString())).thenThrow(new BadCredentialsException("Invalid credentials."));
        send("/api/v1/auth/refresh", "{\"refresh_token\":\"used-token\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(PROBLEM))
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:unauthorized"));
    }

    @Test
    void refreshReturnsANewPair() throws Exception {
        when(service.refresh("old")).thenReturn(TokenPair.of("new.jwt", "n".repeat(43), 900));
        send("/api/v1/auth/refresh", "{\"refresh_token\":\"old\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.refresh_token").value("n".repeat(43)));
    }

    @Test
    void logoutWithOnlyTheRefreshTokenIs204WithNoBody() throws Exception {
        send("/api/v1/auth/logout", "{\"refresh_token\":\"abc\"}")
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(service).logout("abc");
    }

    @Test
    void logoutWithoutARefreshTokenIs422() throws Exception {
        send("/api/v1/auth/logout", "{}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[?(@.field=='refresh_token' && @.code=='required')]")
                        .isNotEmpty());
    }

    @Test
    void logoutWithAccessTokenIs204WithNoBody() throws Exception {
        String access = issuer.issue(new User("a@example.com", "A", "hash", Role.USER, Instant.now()));
        mvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + access)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refresh_token\":\"abc\"}"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(service).logout("abc");
    }

    @Test
    void validationAndMalformedBodies() throws Exception {
        send("/api/v1/auth/login", "{\"email\":\"admin@example.com\"}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[?(@.field=='password' && @.code=='required')]")
                        .isNotEmpty());
        send("/api/v1/auth/login", login("not-an-email", "x"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[?(@.field=='email' && @.code=='invalid_format')]")
                        .isNotEmpty());
        send("/api/v1/auth/login", "{\"email\":\"a@example.com\",\"password\":\"x\",\"extra\":true}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[?(@.field=='extra' && @.code=='unknown_field')]")
                        .isNotEmpty());
        send("/api/v1/auth/login", "{\"email\":")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.type").value("urn:api-reference:problem:bad-request"));
        send("/api/v1/auth/refresh", "{}")
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.errors[?(@.field=='refresh_token' && @.code=='required')]")
                        .isNotEmpty());
    }
}
