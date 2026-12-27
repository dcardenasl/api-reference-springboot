package com.dcardenasl.apireference.export;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ProductCsvTest {

    @Test
    void aLeadingFormulaCharacterGetsASingleQuote() {
        for (String start : new String[] {"=", "+", "-", "@", "\t"}) {
            assertThat(ProductCsv.text(start + "1+1")).isEqualTo("'" + start + "1+1");
        }
    }

    @Test
    void aLeadingCrGetsTheQuoteBeforeTheRfc4180Quoting() {
        assertThat(ProductCsv.text("\rx")).isEqualTo("\"'\rx\"");
    }

    @Test
    void theQuoteComesBeforeTheCommaQuoting() {
        assertThat(ProductCsv.text("=SUM(A1,A2)")).isEqualTo("\"'=SUM(A1,A2)\"");
    }

    @Test
    void otherValuesAreUntouched() {
        assertThat(ProductCsv.text("plain")).isEqualTo("plain");
        assertThat(ProductCsv.text("a=b")).isEqualTo("a=b");
        assertThat(ProductCsv.text("")).isEqualTo("");
        assertThat(ProductCsv.text(null)).isEqualTo("");
    }
}
