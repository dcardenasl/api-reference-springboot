package com.dcardenasl.apireference.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class UserTest {

    @Test
    void aNewUserIsActiveAndItsEmailIsLowercase() {
        Instant now = Instant.parse("2026-12-22T12:00:00Z");
        User user = new User("Some.One@Example.COM", "Some One", "hash", Role.USER, now);

        assertThat(user.getId()).isNotNull();
        assertThat(user.getEmail()).isEqualTo("some.one@example.com");
        assertThat(user.isActive()).isTrue();
        assertThat(user.getCreatedAt()).isEqualTo(now);
        assertThat(user.getUpdatedAt()).isEqualTo(now);
    }

    @Test
    void roleIsStoredAsTheLowercaseNameTheSchemaChecks() {
        RoleConverter converter = new RoleConverter();

        assertThat(converter.convertToDatabaseColumn(Role.ADMIN)).isEqualTo("admin");
        assertThat(converter.convertToDatabaseColumn(Role.USER)).isEqualTo("user");
        assertThat(converter.convertToEntityAttribute("admin")).isEqualTo(Role.ADMIN);
        assertThat(converter.convertToEntityAttribute("user")).isEqualTo(Role.USER);
        assertThat(converter.convertToDatabaseColumn(null)).isNull();
    }
}
