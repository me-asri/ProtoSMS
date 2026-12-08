package net.mehrzad.protosms.sms;

import java.nio.ByteBuffer;
import java.nio.charset.Charset;

/**
 * Reads the common SMS and WSP framing used by the push PDU codecs.
 */
final class PushPduDecoder {
    private PushPduDecoder() {}

    static ByteBuffer wspPayload(GsmSubmitPdu pdu) {
        ByteBuffer data = ByteBuffer.wrap(pdu.encodedMessage);
        int flags = readByte(data);
        require((flags & 0x43) == 0x41); // SMS-SUBMIT with a user-data header.
        readByte(data); // Message reference.
        int addressDigits = readByte(data);
        data.position(data.position() + 1 + (addressDigits + 1) / 2);
        expect(data, GsmSubmitPdu.MESSAGE_PROTOCOL_NORMAL, 0x04); // 8-bit data.
        int validityFormat = (flags >>> 3) & 0x03;
        int validityBytes = validityFormat == 0 ? 0 : validityFormat == 2 ? 1 : 7;
        data.position(data.position() + validityBytes);
        int userDataLength = readByte(data);
        require(userDataLength == data.remaining() && userDataLength <= 140);
        expect(data, 6, 0x05, 4); // 16-bit port addressing.
        require(data.getShort() == WapPushPdu.WAP_PUSH_PORT && data.getShort() == 0);
        readByte(data); // WSP transaction ID.
        expect(data, 0x06, 0x03); // Push PDU with a three-byte header.
        return data;
    }

    static String readString(ByteBuffer data, Charset charset) {
        int start = data.position();
        //noinspection StatementWithEmptyBody
        while (readByte(data) != 0) {
            // Find the terminator within this field's bounds.
        }
        int length = data.position() - start - 1;
        return new String(data.array(), data.arrayOffset() + start, length, charset);
    }

    static int readByte(ByteBuffer data) {
        return Byte.toUnsignedInt(data.get());
    }

    static void expect(ByteBuffer data, int... values) {
        for (int value : values) {
            require(readByte(data) == value);
        }
    }

    static void require(boolean condition) {
        if (!condition) {
            throw new IllegalArgumentException("Unsupported push PDU");
        }
    }
}

