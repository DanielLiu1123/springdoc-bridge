package jacksonmodule.protobuf.internal;

import com.google.protobuf.MessageOrBuilder;
import com.google.protobuf.util.JsonFormat;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Buffers printer output in chunks so failure never leaves a partial JSON value in the generator. */
public final class ProtoJsonChunks implements Appendable {
    private final StringBuilder pending = new StringBuilder();
    private final List<String> chunks = new ArrayList<>();

    private ProtoJsonChunks() {}

    public static List<String> print(JsonFormat.Printer printer, MessageOrBuilder message) throws IOException {
        var output = new ProtoJsonChunks();
        printer.appendTo(message, output);
        if (!output.pending.isEmpty()) {
            output.chunks.add(output.pending.toString());
        }
        return output.chunks;
    }

    @Override
    public Appendable append(CharSequence text) {
        return append(text, 0, text.length());
    }

    @Override
    public Appendable append(char c) {
        pending.append(c);
        return this;
    }

    @Override
    public Appendable append(CharSequence text, int start, int end) {
        pending.append(text, start, end);
        if (pending.length() >= 8192 && !Character.isHighSurrogate(pending.charAt(pending.length() - 1))) {
            chunks.add(pending.toString());
            pending.setLength(0);
        }
        return this;
    }
}
