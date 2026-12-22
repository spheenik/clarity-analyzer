package skadistats.clarity.analyzer.util;

import skadistats.clarity.protobuf.ByteString;

public final class HexDump {

    private static final int BYTES_PER_LINE = 16;
    private static final char[] DIGITS = "0123456789abcdef".toCharArray();

    private HexDump() {
    }

    public static String dump(ByteString value) {
        var bytes = value.toByteArray();
        var offsetDigits = bytes.length > 0x10000 ? 8 : 4;
        var sb = new StringBuilder(bytes.length / BYTES_PER_LINE * 80 + 80);
        for (var offset = 0; offset < bytes.length; offset += BYTES_PER_LINE) {
            var end = Math.min(offset + BYTES_PER_LINE, bytes.length);
            if (offset > 0) {
                sb.append('\n');
            }
            appendHex(sb, offset, offsetDigits);
            sb.append(' ');
            for (var i = offset; i < offset + BYTES_PER_LINE; i++) {
                if (i % 8 == 0) {
                    sb.append(' ');
                }
                if (i < end) {
                    appendHex(sb, bytes[i] & 0xff, 2);
                    sb.append(' ');
                } else {
                    sb.append("   ");
                }
            }
            sb.append(' ');
            for (var i = offset; i < end; i++) {
                var b = bytes[i] & 0xff;
                sb.append(b >= 0x20 && b < 0x7f ? (char) b : '.');
            }
        }
        return sb.toString();
    }

    public static String start(ByteString value, int maxBytes) {
        var n = Math.min(value.size(), maxBytes);
        var sb = new StringBuilder(n * 3);
        for (var i = 0; i < n; i++) {
            if (i > 0) {
                sb.append(' ');
            }
            appendHex(sb, value.byteAt(i) & 0xff, 2);
        }
        return sb.toString();
    }

    private static void appendHex(StringBuilder sb, int v, int digits) {
        for (var shift = (digits - 1) * 4; shift >= 0; shift -= 4) {
            sb.append(DIGITS[(v >> shift) & 0xf]);
        }
    }

}
