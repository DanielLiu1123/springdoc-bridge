package jacksonmodule.protobuf.internal;

import java.io.CharArrayReader;
import java.io.CharArrayWriter;
import java.io.Reader;

/** Internal character buffer shared by Jackson and JsonFormat without copying the whole document. */
public final class ProtoJsonBuffer extends CharArrayWriter {
    public Reader reader() {
        return new CharArrayReader(buf, 0, count);
    }
}
