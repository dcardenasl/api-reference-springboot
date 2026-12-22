package com.dcardenasl.apireference.product;

import com.dcardenasl.apireference.common.error.FieldError;
import com.dcardenasl.apireference.common.web.Patch;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Request bodies of the product routes (snake_case on the wire). Text fields are trimmed before they are validated.
 * In the update body an absent field is kept, a JSON null on {@code description} clears it, and a JSON null on any
 * other field counts as absent because none of them can be cleared (a body with nothing left is a 422 on
 * {@code body}).
 */
public final class ProductRequests {

    public static final String SKU_PATTERN = "^[A-Za-z0-9._-]+$";
    public static final long PRICE_MAX = 100_000_000L;
    public static final int DESCRIPTION_MAX = 2000;

    private ProductRequests() {}

    private static String trim(String text) {
        return text == null ? null : text.strip();
    }

    private static Patch<String> trimPatch(Patch<String> patch) {
        return patch == null || patch.isNull() ? patch : Patch.of(patch.value().strip());
    }

    public record Create(
            @NotBlank @Size(min = 3, max = 40) @Pattern(regexp = SKU_PATTERN)
            String sku,

            @NotBlank @Size(max = 120) String name,
            @Size(max = DESCRIPTION_MAX) String description,
            @NotNull @Min(0) @Max(PRICE_MAX) Long priceCents,
            @NotNull UUID categoryId,
            @Min(0) Integer stock,
            Boolean active) {

        public Create {
            sku = trim(sku);
            name = trim(name);
            description = trim(description);
        }

        public int stockOrDefault() {
            return stock == null ? 0 : stock;
        }

        public boolean activeOrDefault() {
            return active == null || active;
        }
    }

    public record Update(
            @Size(min = 3, max = 40) @Pattern(regexp = SKU_PATTERN)
            String sku,

            @Size(min = 1, max = 120) String name,
            Patch<String> description,
            @Min(0) @Max(PRICE_MAX) Long priceCents,
            UUID categoryId,
            @Min(0) Integer stock,
            Boolean active) {

        public Update {
            sku = trim(sku);
            name = trim(name);
            description = trimPatch(description);
        }

        public boolean isEmpty() {
            return sku == null
                    && name == null
                    && description == null
                    && priceCents == null
                    && categoryId == null
                    && stock == null
                    && active == null;
        }

        /** Length problems of the description, which Bean Validation cannot see inside a {@link Patch}. */
        public List<FieldError> descriptionErrors() {
            List<FieldError> errors = new ArrayList<>();
            if (description != null
                    && !description.isNull()
                    && description.value().length() > DESCRIPTION_MAX) {
                errors.add(FieldError.of("description", FieldError.TOO_LONG));
            }
            return errors;
        }
    }
}
