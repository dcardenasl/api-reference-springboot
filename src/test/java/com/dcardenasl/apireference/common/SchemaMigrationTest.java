package com.dcardenasl.apireference.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Offline checks of the initial migration and compose.yaml; the real run against PostgreSQL is ApplicationIT. */
class SchemaMigrationTest {

    private static final String SQL = read("src/main/resources/db/migration/V1__init.sql");

    private static String read(String path) {
        try {
            return Files.readString(Path.of(path), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String table(String name) {
        Matcher m = Pattern.compile("CREATE TABLE " + name + " \\((.*?)\\n\\);", Pattern.DOTALL)
                .matcher(SQL);
        assertThat(m.find()).as("table %s exists", name).isTrue();
        return m.group(1);
    }

    @Test
    void createsExactlyTheSixTables() {
        Matcher m = Pattern.compile("CREATE TABLE (\\w+) ").matcher(SQL);
        java.util.List<String> names = new java.util.ArrayList<>();
        while (m.find()) {
            names.add(m.group(1));
        }
        assertThat(names)
                .containsExactlyInAnyOrder(
                        "users", "refresh_tokens", "categories", "products", "audit_entries", "jobs");
    }

    @Test
    void usersHaveModelColumnsAndCaseInsensitiveEmail() {
        String t = table("users");
        assertThat(t).contains("email", "name", "password_hash", "role", "active", "created_at", "updated_at");
        assertThat(SQL).contains("UNIQUE INDEX users_email_lower_uq ON users (lower(email))");
    }

    @Test
    void refreshTokensCascadeWithUserAndStoreOnlyAHash() {
        String t = table("refresh_tokens");
        assertThat(t).contains("REFERENCES users (id) ON DELETE CASCADE", "family_id", "token_hash", "revoked_at");
        assertThat(t).doesNotContain("token ", "refresh_token ");
    }

    @Test
    void categoriesAndProductsAreUniqueIgnoringCaseAndRestrictDelete() {
        assertThat(SQL).contains("UNIQUE INDEX categories_name_lower_uq ON categories (lower(name))");
        assertThat(SQL).contains("UNIQUE INDEX products_sku_lower_uq ON products (lower(sku))");
        assertThat(table("products"))
                .contains("REFERENCES categories (id) ON DELETE RESTRICT", "price_cents", "stock", "active");
    }

    @Test
    void auditKeepsActorWithoutForeignKeyAndChangesAreJsonb() {
        String t = table("audit_entries");
        assertThat(t).contains("actor_id    uuid,", "changes     jsonb");
        assertThat(t).doesNotContain("REFERENCES");
    }

    @Test
    void jobsStoreTheCsvResult() {
        String t = table("jobs");
        assertThat(t).contains("result", "status", "started_at", "finished_at", "error");
    }

    @Test
    void composeRunsPostgres19() {
        assertThat(read("compose.yaml")).contains("image: postgres:19");
    }

    @Test
    void settingsComeFromTheAnnexA7Variables() {
        String p = read("src/main/resources/application.properties");
        assertThat(p)
                .contains("DATABASE_URL", "JWT_SECRET", "ACCESS_TOKEN_TTL_SECONDS:900")
                .contains("REFRESH_TOKEN_TTL_SECONDS:604800", "ADMIN_EMAIL", "ADMIN_PASSWORD")
                .contains("ddl-auto=validate");
    }
}
