package com.dcardenasl.apireference.category;

import com.dcardenasl.apireference.common.error.FieldError;
import com.dcardenasl.apireference.common.web.Patch;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;

/**
 * Request bodies of the category routes (snake_case on the wire). Names are trimmed before they are validated. In
 * the update body an absent field is kept, a JSON null on {@code description} clears it, and a JSON null on
 * {@code name} counts as absent because a name cannot be cleared.
 */
public final class CategoryRequests {

    public static final int NAME_MAX = 80;
    public static final int DESCRIPTION_MAX = 500;

    private CategoryRequests() {}

    private static String trim(String text) {
        return text == null ? null : text.strip();
    }

    private static Patch<String> trimPatch(Patch<String> patch) {
        return patch == null || patch.isNull() ? patch : Patch.of(patch.value().strip());
    }

    public record Create(
            @NotBlank @Size(max = NAME_MAX) String name,
            @Size(max = DESCRIPTION_MAX) String description) {

        public Create {
            name = trim(name);
            description = trim(description);
        }
    }

    public record Update(@Size(min = 1, max = NAME_MAX) String name, Patch<String> description) {

        public Update {
            name = trim(name);
            description = trimPatch(description);
        }

        public boolean isEmpty() {
            return name == null && description == null;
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
