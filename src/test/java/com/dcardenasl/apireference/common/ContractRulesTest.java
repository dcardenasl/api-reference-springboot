package com.dcardenasl.apireference.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dcardenasl.apireference.category.CategoryRequests;
import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.web.ListQuery;
import com.dcardenasl.apireference.common.web.Patch;
import com.dcardenasl.apireference.product.ProductRequests;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Contract rules of v0.2: text is validated and stored as sent (names excepted) and q counts code points. */
class ContractRulesTest {

    private static final Validator VALIDATOR =
            Validation.buildDefaultValidatorFactory().getValidator();
    private static final UUID CATEGORY = UUID.fromString("5a1c7e92-0b3d-4f6a-8e21-9c4d7b3a6f10");

    private static ListQuery parse(String q) {
        return ListQuery.parse(null, null, null, q, Set.of("name"), "name");
    }

    @Test
    void skuWithSurroundingSpacesIsInvalidFormatAndNotStripped() {
        ProductRequests.Create create = new ProductRequests.Create(" KB-001 ", "K", null, 1L, CATEGORY, null, null);
        assertThat(create.sku()).isEqualTo(" KB-001 ");
        assertThat(VALIDATOR.validate(create))
                .anyMatch(v -> v.getPropertyPath().toString().equals("sku")
                        && v.getConstraintDescriptor()
                                .getAnnotation()
                                .annotationType()
                                .getSimpleName()
                                .equals("Pattern"));
        ProductRequests.Update update = new ProductRequests.Update(" KB-001", null, null, null, null, null, null);
        assertThat(VALIDATOR.validate(update)).isNotEmpty();
    }

    @Test
    void descriptionsAreKeptAsSentAndNamesStayTrimmed() {
        ProductRequests.Create product = new ProductRequests.Create("KB-001", "  K ", " d ", 1L, CATEGORY, null, null);
        assertThat(product.name()).isEqualTo("K");
        assertThat(product.description()).isEqualTo(" d ");
        assertThat(new ProductRequests.Update(null, " N ", Patch.of(" d "), null, null, null, null)
                        .description()
                        .value())
                .isEqualTo(" d ");
        CategoryRequests.Create category = new CategoryRequests.Create(" C ", " d ");
        assertThat(category.name()).isEqualTo("C");
        assertThat(category.description()).isEqualTo(" d ");
        assertThat(new CategoryRequests.Update(" C ", Patch.of(" d ")).name()).isEqualTo("C");
    }

    @Test
    void qOf200CodePointsIsAcceptedAndOf201IsTooLong() {
        String emoji = "😀";
        assertThat(parse(emoji.repeat(200)).q()).isEqualTo(emoji.repeat(200));
        assertThatThrownBy(() -> parse(emoji.repeat(201)))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.problem().errors())
                        .singleElement()
                        .satisfies(f -> {
                            assertThat(f.field()).isEqualTo("q");
                            assertThat(f.code()).isEqualTo("too_long");
                        }));
    }
}
