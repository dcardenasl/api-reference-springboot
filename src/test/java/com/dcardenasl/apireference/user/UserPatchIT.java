package com.dcardenasl.apireference.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dcardenasl.apireference.auth.AccessTokenIssuer;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Runs against PostgreSQL (Docker): a PATCH with a blank email is rejected and the stored email is untouched. */
@Import(UserPatchIT.Postgres.class)
@AutoConfigureMockMvc
@SpringBootTest(
        properties = {"app.jwt-secret=integration-test-secret-of-at-least-32-chars", "app.export.poll-millis=3600000"})
class UserPatchIT {

    @TestConfiguration(proxyBeanMethods = false)
    static class Postgres {
        @Bean
        @ServiceConnection
        PostgreSQLContainer postgresContainer() {
            return new PostgreSQLContainer(DockerImageName.parse("postgres:19"));
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository users;

    @Autowired
    AccessTokenIssuer issuer;

    @Test
    void aBlankEmailIs422AndTheStoredEmailIsKept() throws Exception {
        User admin =
                users.save(new User(UUID.randomUUID() + "@example.com", "Admin", "hash", Role.ADMIN, Instant.now()));
        String storedEmail = UUID.randomUUID() + "@example.com";
        User target = users.save(new User(storedEmail, "Target", "hash", Role.USER, Instant.now()));

        for (String blank : List.of("", " ", "   ")) {
            mvc.perform(patch("/api/v1/users/" + target.getId())
                            .header("Authorization", "Bearer " + issuer.issue(admin))
                            .contentType("application/json")
                            .content("{\"email\":\"" + blank + "\"}"))
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(jsonPath("$.errors[0].field").value("email"))
                    .andExpect(jsonPath("$.errors[0].code").value("invalid_format"));

            assertThat(users.findById(target.getId()).orElseThrow().getEmail()).isEqualTo(storedEmail);
        }
    }
}
