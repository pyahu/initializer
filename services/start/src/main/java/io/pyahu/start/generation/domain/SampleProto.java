package io.pyahu.start.generation.domain;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * The sample contract, {@code ping_service.proto}, as the descriptor protoc-gen-es embeds in the TypeScript it
 * generates. The project ships that file already generated, as {@code buf generate} would write it (gRPC behind a
 * Next.js frontend guide, step 2); its CI generates it again and fails when the two differ.
 */
final class SampleProto {

    private static final int VARINT = 0;
    private static final int LENGTH_DELIMITED = 2;
    private static final int TYPE_INT64 = 3;
    private static final int TYPE_STRING = 9;
    private static final int LABEL_OPTIONAL = 1;

    private SampleProto() {}

    /**
     * The serialized {@code FileDescriptorProto} of the sample, in base64 without padding, the form of {@code
     * fileDesc("...")}: no comments and no JSON names, fields in field-number order.
     *
     * @param file the file's path in the module, such as {@code com/example/orders/v1/ping_service.proto}
     * @param protoPackage such as {@code com.example.orders.v1}
     * @param javaPackage the {@code java_package} option
     * @param count whether the response has the {@code count} field of a service with a database
     */
    static String descriptor(String file, String protoPackage, String javaPackage, boolean count) {
        Writer response = new Writer().string(1, "PingResponse").message(2, field("message", 1, TYPE_STRING));
        if (count) {
            response.message(2, field("count", 2, TYPE_INT64));
        }
        Writer method = new Writer()
                .string(1, "Ping")
                .string(2, "." + protoPackage + ".PingRequest")
                .string(3, "." + protoPackage + ".PingResponse");
        Writer options = new Writer()
                .string(1, javaPackage)
                .string(8, "PingServiceProto")
                .varint(10, 1);
        Writer descriptor = new Writer()
                .string(1, file)
                .string(2, protoPackage)
                .message(4, new Writer().string(1, "PingRequest"))
                .message(4, response)
                .message(6, new Writer().string(1, "PingService").message(2, method))
                .message(8, options)
                .string(12, "proto3");
        return Base64.getEncoder().withoutPadding().encodeToString(descriptor.bytes());
    }

    private static Writer field(String name, int number, int type) {
        return new Writer()
                .string(1, name)
                .varint(3, number)
                .varint(4, LABEL_OPTIONAL)
                .varint(5, type);
    }

    /** The Protocol Buffers wire format, for the few field kinds a descriptor needs here. */
    private static final class Writer {

        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        Writer string(int field, String value) {
            return bytes(field, value.getBytes(StandardCharsets.UTF_8));
        }

        Writer message(int field, Writer message) {
            return bytes(field, message.bytes());
        }

        Writer varint(int field, long value) {
            raw((field << 3) | VARINT);
            raw(value);
            return this;
        }

        private Writer bytes(int field, byte[] value) {
            raw((field << 3) | LENGTH_DELIMITED);
            raw(value.length);
            out.writeBytes(value);
            return this;
        }

        private void raw(long value) {
            long v = value;
            while ((v & ~0x7FL) != 0) {
                out.write((int) ((v & 0x7F) | 0x80));
                v >>>= 7;
            }
            out.write((int) v);
        }

        byte[] bytes() {
            return out.toByteArray();
        }
    }
}
