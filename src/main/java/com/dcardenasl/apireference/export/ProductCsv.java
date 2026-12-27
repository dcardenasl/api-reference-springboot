package com.dcardenasl.apireference.export;

import com.dcardenasl.apireference.product.Product;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** The CSV of Annex A.6 (RFC 4180): CRLF line ends, UTF-8 without BOM, a fixed header, one row per product. */
public final class ProductCsv {

    public static final String HEADER =
            "id,sku,name,description,price_cents,category_id,stock,active,created_at,updated_at";

    private static final String CRLF = "\r\n";

    private ProductCsv() {}

    public static void appendHeader(StringBuilder out) {
        out.append(HEADER).append(CRLF);
    }

    public static void appendRows(StringBuilder out, List<Product> products) {
        for (Product product : products) {
            out.append(product.getId()).append(',');
            out.append(text(product.getSku())).append(',');
            out.append(text(product.getName())).append(',');
            out.append(text(product.getDescription())).append(',');
            out.append(product.getPriceCents()).append(',');
            out.append(product.getCategoryId()).append(',');
            out.append(product.getStock()).append(',');
            out.append(product.isActive()).append(',');
            out.append(product.getCreatedAt()).append(',');
            out.append(product.getUpdatedAt()).append(CRLF);
        }
    }

    public static String of(List<Product> products) {
        StringBuilder out = new StringBuilder();
        appendHeader(out);
        appendRows(out, products);
        return out.toString();
    }

    public static byte[] bytes(String csv) {
        return csv.getBytes(StandardCharsets.UTF_8);
    }

    /** A text column: a leading formula character gets a single quote (Annex A.6), then the RFC 4180 quoting. */
    static String text(String value) {
        if (value != null && !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0) {
            return field("'" + value);
        }
        return field(value);
    }

    /** A null is empty; a field with a comma, a quote or a line break is quoted and its quotes are doubled. */
    static String field(String value) {
        if (value == null) {
            return "";
        }
        boolean quote = value.indexOf(',') >= 0
                || value.indexOf('"') >= 0
                || value.indexOf('\r') >= 0
                || value.indexOf('\n') >= 0;
        return quote ? '"' + value.replace("\"", "\"\"") + '"' : value;
    }
}
