package com.dcardenasl.apireference.common;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.jdk.StringDeserializer;
import tools.jackson.databind.deser.std.StdScalarDeserializer;

/**
 * Every string of a request body goes through here: PostgreSQL text cannot hold U+0000, so it is a 422
 * {@code invalid_format} on the field instead of a database error.
 */
class NulRejectingStringDeserializer extends StdScalarDeserializer<String> {

    NulRejectingStringDeserializer() {
        super(String.class);
    }

    @Override
    public String deserialize(JsonParser parser, DeserializationContext context) {
        String value = StringDeserializer.instance.deserialize(parser, context);
        if (value != null && value.indexOf('\0') >= 0) {
            return (String) context.handleWeirdStringValue(String.class, value, "U+0000 is not allowed");
        }
        return value;
    }
}
