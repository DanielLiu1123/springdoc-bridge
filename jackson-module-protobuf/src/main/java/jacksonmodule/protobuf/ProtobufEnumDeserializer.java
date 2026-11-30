package jacksonmodule.protobuf;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.node.TextNode;
import com.google.protobuf.NullValue;
import com.google.protobuf.ProtocolMessageEnum;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

final class ProtobufEnumDeserializer<T extends Enum<T> & ProtocolMessageEnum> extends JsonDeserializer<T> {

    private final Class<T> clazz;
    private final Map<Integer, T> numberToEnum = new HashMap<>();
    private final Map<String, T> nameToEnum = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final T unrecognizedEnum;

    public ProtobufEnumDeserializer(Class<T> clazz, boolean serializeEnumAsInt) {
        this.clazz = clazz;
        T unknown = null;
        T[] constants = clazz.getEnumConstants();
        var descriptor = constants[0].getDescriptorForType();
        for (T value : constants) {
            if (value.name().equals("UNRECOGNIZED") && descriptor.findValueByName(value.name()) == null) {
                unknown = value;
            } else {
                numberToEnum.put(value.getNumber(), value);
            }
        }
        for (var value : descriptor.getValues()) {
            nameToEnum.put(value.getName(), numberToEnum.get(value.getNumber()));
        }
        // A standalone Java enum cannot retain an unknown wire number.
        this.unrecognizedEnum = serializeEnumAsInt ? null : unknown;
    }

    @Override
    public T deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {

        if (p.hasToken(JsonToken.VALUE_NUMBER_INT) || p.hasToken(JsonToken.VALUE_NUMBER_FLOAT)) {
            if (!p.isNaN()) {
                try {
                    return resolve(numberToEnum.get(p.getDecimalValue().intValueExact()), ctxt);
                } catch (ArithmeticException ignored) {
                    // Out of range or non-integral.
                }
            }
            return ctxt.reportInputMismatch(clazz, "Expected a 32-bit integer for %s", clazz.getSimpleName());
        }

        var treeNode = p.readValueAsTree();
        if (treeNode instanceof TextNode textNode) {
            return resolve(nameToEnum.get(textNode.textValue()), ctxt);
        }

        throw new IllegalArgumentException(
                "Can't deserialize protobuf enum '" + clazz.getSimpleName() + "' from " + treeNode);
    }

    @Override
    public T getNullValue(DeserializationContext ctxt) throws JsonMappingException {
        if (NullValue.class.isAssignableFrom(clazz)) {
            return clazz.cast(NullValue.NULL_VALUE);
        }
        return super.getNullValue(ctxt);
    }

    private T resolve(T value, DeserializationContext ctxt) throws JsonMappingException {
        if (value != null) {
            return value;
        }
        if (unrecognizedEnum != null) {
            return unrecognizedEnum;
        }
        return ctxt.reportInputMismatch(clazz, "Unknown value for protobuf enum %s", clazz.getSimpleName());
    }
}
