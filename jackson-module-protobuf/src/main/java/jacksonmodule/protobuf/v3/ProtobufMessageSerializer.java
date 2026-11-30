package jacksonmodule.protobuf.v3;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.MessageOrBuilder;
import com.google.protobuf.util.JsonFormat;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.ObjectReadContext;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.json.JsonGeneratorBase;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * Protobuf message serializer, use {@link JsonFormat#printer()} to serialize protobuf message.
 *
 * @param <T> protobuf message type
 */
final class ProtobufMessageSerializer<T extends MessageOrBuilder> extends ValueSerializer<T> {

    // Only parses output already produced in memory by JsonFormat.Printer.
    private static final JsonFactory JSON = JsonFactory.builder()
            .streamReadConstraints(StreamReadConstraints.builder()
                    .maxStringLength(Integer.MAX_VALUE)
                    .maxNameLength(Integer.MAX_VALUE)
                    .maxNestingDepth(Integer.MAX_VALUE)
                    .build())
            .build();

    private final ProtobufModule.Options options;

    public ProtobufMessageSerializer(ProtobufModule.Options options) {
        this.options = options;
    }

    @Override
    public void serialize(T value, JsonGenerator gen, SerializationContext ctxt) throws JacksonException {
        try {
            String json = options.printer().print(value);
            if (gen instanceof JsonGeneratorBase) {
                gen.writeRawValue(json);
                return;
            }
            try (var parser = JSON.createParser(ObjectReadContext.empty(), json)) {
                parser.nextToken();
                gen.copyCurrentStructure(parser);
            }
        } catch (InvalidProtocolBufferException e) {
            throw new IllegalStateException("Failed to serialize protobuf message", e);
        }
    }
}
