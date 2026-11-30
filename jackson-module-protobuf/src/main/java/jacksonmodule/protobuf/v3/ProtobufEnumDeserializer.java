package jacksonmodule.protobuf.v3;

import com.google.protobuf.NullValue;
import com.google.protobuf.ProtocolMessageEnum;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.node.NumericNode;
import tools.jackson.databind.node.StringNode;

final class ProtobufEnumDeserializer<T extends Enum<T> & ProtocolMessageEnum> extends ValueDeserializer<T> {

    private final Class<T> clazz;
    private final Map<Integer, T> numberToEnum = new HashMap<>();
    private final Map<String, T> nameToEnum = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final T unrecognizedEnum;

    public ProtobufEnumDeserializer(Class<T> clazz) {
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
        this.unrecognizedEnum = unknown;
    }

    @Override
    public T deserialize(JsonParser p, DeserializationContext ctxt) throws JacksonException {
        var treeNode = p.readValueAsTree();

        if (treeNode.isValueNode()) {
            if (treeNode instanceof NumericNode numericNode) {
                return resolve(numberToEnum.get(numericNode.intValue()), ctxt);
            }
            if (treeNode instanceof StringNode stringNode) {
                return resolve(nameToEnum.get(stringNode.asString()), ctxt);
            }
        }

        throw new IllegalArgumentException(
                "Can't deserialize protobuf enum '" + clazz.getSimpleName() + "' from " + treeNode);
    }

    @Override
    public Object getNullValue(DeserializationContext ctxt) {
        if (NullValue.class.isAssignableFrom(clazz)) {
            return NullValue.NULL_VALUE;
        }
        return super.getNullValue(ctxt);
    }

    private T resolve(T value, DeserializationContext ctxt) throws JacksonException {
        if (value != null) {
            return value;
        }
        if (unrecognizedEnum != null) {
            return unrecognizedEnum;
        }
        return ctxt.reportInputMismatch(clazz, "Unknown value for closed protobuf enum %s", clazz.getSimpleName());
    }
}
