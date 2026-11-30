package jacksonmodule.protobuf;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.json.ReaderBasedJsonParser;
import com.fasterxml.jackson.core.json.UTF8StreamJsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.cfg.JsonNodeFeature;
import com.fasterxml.jackson.databind.deser.std.JsonNodeDeserializer;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.google.protobuf.Message;
import com.google.protobuf.MessageOrBuilder;
import com.google.protobuf.NullValue;
import com.google.protobuf.Value;
import com.google.protobuf.util.JsonFormat;
import java.io.IOException;
import java.io.StringWriter;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Protobuf message deserializer, use {@link JsonFormat#parser()} to deserialize protobuf message.
 *
 * @param <T> protobuf message type
 */
final class ProtobufMessageDeserializer<T extends MessageOrBuilder> extends JsonDeserializer<T> {

    private static final JsonFactory JSON = new JsonFactory();

    private final ProtobufModule.Options options;
    private final Message defaultInstance;

    public ProtobufMessageDeserializer(Class<T> clazz, ProtobufModule.Options options) {
        this.options = options;
        this.defaultInstance = getDefaultInstance(clazz);
    }

    @Override
    @SuppressWarnings("unchecked")
    public T deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {

        var json = readJson(p, ctxt);
        var builder = defaultInstance.toBuilder();

        options.parser().merge(json, builder);

        return (T) builder.build();
    }

    private static String readJson(JsonParser p, DeserializationContext ctxt) throws IOException {
        // Keep databind's tree semantics for other formats and explicit tree-read options.
        if (!(p instanceof UTF8StreamJsonParser || p instanceof ReaderBasedJsonParser)
                || ctxt.getNodeFactory() != JsonNodeFactory.instance
                || !ctxt.findRootValueDeserializer(ctxt.constructType(JsonNode.class))
                        .getClass()
                        .equals(JsonNodeDeserializer.class)
                || ctxt.isEnabled(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
                || ctxt.isEnabled(DeserializationFeature.USE_LONG_FOR_INTS)
                || ctxt.isEnabled(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
                || !ctxt.isEnabled(JsonNodeFeature.READ_NULL_PROPERTIES)) {
            return p.readValueAsTree().toString();
        }
        var json = new StringWriter();
        try (var generator = JSON.createGenerator(json)) {
            generator.copyCurrentStructure(p);
        }
        return json.toString();
    }

    @Override
    public T getNullValue(DeserializationContext ctxt) throws JsonMappingException {
        var clazz = defaultInstance.getClass();
        if (Value.class.isAssignableFrom(clazz)) {
            @SuppressWarnings("unchecked")
            var nullValue =
                    (T) Value.newBuilder().setNullValue(NullValue.NULL_VALUE).build();
            return nullValue;
        }
        return super.getNullValue(ctxt);
    }

    /**
     * Gets the default instance of a protobuf message class using reflection.
     * This method caches the default instance to avoid repeated reflection calls during deserialization.
     *
     * @param clazz the protobuf message class
     * @return the default instance of the message
     * @throws IllegalArgumentException if the class doesn't have a getDefaultInstance method or if invocation fails
     */
    private static Message getDefaultInstance(Class<?> clazz) {
        try {
            Method getDefaultInstanceMethod = clazz.getMethod("getDefaultInstance");
            Object result = getDefaultInstanceMethod.invoke(null);
            if (result instanceof Message message) {
                return message;
            } else {
                throw new IllegalArgumentException(
                        "getDefaultInstance() did not return a Message instance for class " + clazz);
            }
        } catch (NoSuchMethodException e) {
            throw new IllegalArgumentException("No getDefaultInstance method found in class " + clazz, e);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new IllegalArgumentException("Failed to invoke getDefaultInstance method for class " + clazz, e);
        }
    }
}
