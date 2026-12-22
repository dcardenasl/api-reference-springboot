package com.dcardenasl.apireference.common.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.Objects;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * A PATCH field that tells three cases apart. Declare it as a record component, for example
 * {@code record ProductPatch(Patch<String> description) {}}:
 *
 * <ul>
 *   <li>the component is Java {@code null} when the client left the field out (keep the stored value);
 *   <li>{@code isNull()} is true when the client sent JSON {@code null} (clear the value);
 *   <li>otherwise {@code value()} is what the client sent.
 * </ul>
 */
@JsonDeserialize(using = Patch.Deserializer.class)
public final class Patch<T> {

    private static final Patch<?> NULL = new Patch<>(null);

    private final T value;

    private Patch(T value) {
        this.value = value;
    }

    public static <T> Patch<T> of(T value) {
        return value == null ? ofNull() : new Patch<>(value);
    }

    @SuppressWarnings("unchecked")
    public static <T> Patch<T> ofNull() {
        return (Patch<T>) NULL;
    }

    /** True when the client sent an explicit JSON {@code null}. */
    @JsonIgnore
    public boolean isNull() {
        return value == null;
    }

    /** The value sent, or {@code null} for an explicit JSON {@code null}. */
    public T value() {
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Patch<?> patch && Objects.equals(value, patch.value);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value);
    }

    @Override
    public String toString() {
        return "Patch[" + value + "]";
    }

    /** Reads the contained type from the property, so {@code Patch<Integer>} keeps the strict integer rules. */
    public static class Deserializer extends ValueDeserializer<Patch<?>> {

        private final ValueDeserializer<Object> inner;

        public Deserializer() {
            this(null);
        }

        private Deserializer(ValueDeserializer<Object> inner) {
            this.inner = inner;
        }

        @Override
        public ValueDeserializer<?> createContextual(DeserializationContext ctxt, BeanProperty property) {
            JavaType type = ctxt.getContextualType() != null ? ctxt.getContextualType() : property.getType();
            return new Deserializer(ctxt.findContextualValueDeserializer(type.containedTypeOrUnknown(0), property));
        }

        @Override
        public Patch<?> deserialize(tools.jackson.core.JsonParser parser, DeserializationContext ctxt) {
            return Patch.of(inner.deserialize(parser, ctxt));
        }

        @Override
        public Object getNullValue(DeserializationContext ctxt) {
            return Patch.ofNull();
        }

        @Override
        public Object getAbsentValue(DeserializationContext ctxt) {
            return null;
        }
    }
}
