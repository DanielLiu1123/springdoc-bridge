package jacksonmodule.protobuf;

import com.fasterxml.jackson.core.JsonFactory;
import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.core.json.JsonGeneratorImpl;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.google.protobuf.MessageOrBuilder;
import com.google.protobuf.util.JsonFormat;
import jacksonmodule.protobuf.internal.ProtoJsonChunks;
import java.io.IOException;

/**
 * Protobuf message serializer, use {@link JsonFormat#printer()} to serialize protobuf message.
 *
 * @param <T> protobuf message type
 */
final class ProtobufMessageSerializer<T extends MessageOrBuilder> extends JsonSerializer<T> {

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
    public void serialize(T value, JsonGenerator gen, SerializerProvider serializers) throws IOException {

        if (gen instanceof JsonGeneratorImpl) {
            var chunks = ProtoJsonChunks.print(options.printer(), value);
            gen.writeRawValue(chunks.get(0));
            for (int i = 1; i < chunks.size(); i++) {
                gen.writeRaw(chunks.get(i));
            }
            return;
        }
        String json = options.printer().print(value);
        try (var parser = JSON.createParser(json)) {
            parser.nextToken();
            gen.copyCurrentStructure(parser);
        }
    }
}
