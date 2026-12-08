package net.mehrzad.protosms.sms;

import static net.mehrzad.protosms.sms.PushPduDecoder.expect;
import static net.mehrzad.protosms.sms.PushPduDecoder.readByte;
import static net.mehrzad.protosms.sms.PushPduDecoder.readString;
import static net.mehrzad.protosms.sms.PushPduDecoder.require;
import static net.mehrzad.protosms.sms.PushPduDecoder.wspPayload;

import android.util.Patterns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;

public final class MmsNotificationPdu {
    private static final int CONTENT_TYPE_MMS = 0x3E;
    private static final int MMS_APPLICATION = 0x04;
    private static final int ABSOLUTE_EXPIRY = 0x80;
    private static final int RELATIVE_EXPIRY = 0x81;

    private MmsNotificationPdu() {}

    public static final class Fields {
        public final String from;
        public final String subject;
        public final String location;
        public final int size;
        public final int expirySeconds;
        @Nullable public final Instant expiresAt;

        private Fields(String from, String subject, String location, int size,
                       int expirySeconds, @Nullable Instant expiresAt) {
            this.from = from;
            this.subject = subject;
            this.location = location;
            this.size = size;
            this.expirySeconds = expirySeconds;
            this.expiresAt = expiresAt;
        }
    }

    public static boolean isValidContentLocation(@NonNull String location) {
        return WapPushPdu.isValidUrl(location);
    }

    public static boolean isValidFromAddress(@NonNull String from) {
        // The same PLMN address format covers phone numbers and numeric short codes.
        return from.isEmpty() || isPlmnAddress(from)
                || from.matches("[A-Za-z0-9 ]{1,11}")
                || (from.length() <= 120 && from.matches("[!-~]+")
                        && Patterns.EMAIL_ADDRESS.matcher(from).matches());
    }

    private static boolean isPlmnAddress(String address) {
        return address.matches("\\+?[0-9]{1,15}");
    }

    @Nullable
    public static GsmSubmitPdu create(@NonNull String recipient, @NonNull String from,
                                      @Nullable String location, @Nullable Integer size,
                                      int expirySeconds, @NonNull String subject,
                                      boolean requestDelivery) {
        return create(recipient, from, location, size, expirySeconds, RELATIVE_EXPIRY,
                subject, requestDelivery);
    }

    @Nullable
    public static GsmSubmitPdu createWithAbsoluteExpiry(@NonNull String recipient,
            @NonNull String from, @Nullable String location, @Nullable Integer size,
            @NonNull Instant expiresAt, @NonNull String subject, boolean requestDelivery) {
        return create(recipient, from, location, size, expiresAt.getEpochSecond(),
                ABSOLUTE_EXPIRY, subject, requestDelivery);
    }

    @Nullable
    private static GsmSubmitPdu create(String recipient, String from, String location, Integer size,
                                       long expirySeconds, int expiryToken, String subject,
                                       boolean requestDelivery) {
        byte[] subjectBytes = subject.getBytes(StandardCharsets.UTF_8);
        // Even without optional headers, a larger subject cannot fit one port-addressed SMS.
        if (!isValidFromAddress(from) || subjectBytes.length > 120 || subject.indexOf(0) >= 0
                || (location != null && !isValidContentLocation(location))
                || (size != null && size <= 0) || expirySeconds < 0) {
            return null;
        }

        ByteArrayOutputStream data = new ByteArrayOutputStream();
        data.write(0x8C); // X-Mms-Message-Type.
        data.write(0x82); // M-Notification.ind.
        data.write(0x98); // X-Mms-Transaction-ID.
        writeText(data, UUID.randomUUID().toString().substring(0, 8));
        data.write(0x8D); // X-Mms-MMS-Version.
        data.write(0x91); // MMS 1.1.
        data.write(0x8A); // X-Mms-Message-Class.
        data.write(0x80); // Personal.

        writeFromAndSubject(data, from, subjectBytes);
        if (size != null) {
            data.write(0x8E); // X-Mms-Message-Size.
            writeLongInteger(data, size);
        }
        data.write(0x88); // X-Mms-Expiry.
        data.write(2 + byteCount(expirySeconds));
        data.write(expiryToken);
        writeLongInteger(data, expirySeconds);
        if (location != null) {
            data.write(0x83); // X-Mms-Content-Location.
            writeText(data, URI.create(location).toASCIIString());
        }

        return WapPushPdu.create(recipient, CONTENT_TYPE_MMS, MMS_APPLICATION,
                data.toByteArray(), requestDelivery);
    }

    @Nullable
    public static Fields decode(GsmSubmitPdu pdu) {
        try {
            ByteBuffer data = wspPayload(pdu);
            expect(data, 0x80 | CONTENT_TYPE_MMS,
                    0xAF, 0x80 | MMS_APPLICATION);
            expect(data, 0x8C, 0x82, 0x98); // M-Notification.ind and transaction ID.
            readString(data, StandardCharsets.US_ASCII);
            expect(data, 0x8D, 0x91, 0x8A, 0x80); // MMS 1.1, personal message class.

            String from = "";
            if (consume(data, 0x89)) {
                ByteBuffer value = readValue(data);
                expect(value, 0x80); // Address-present token.
                from = readString(value, StandardCharsets.US_ASCII);
                String suffix = "/TYPE=PLMN";
                if (from.endsWith(suffix)) {
                    from = from.substring(0, from.length() - suffix.length());
                }
                require(!value.hasRemaining() && isValidFromAddress(from));
            }
            String subject = "";
            if (consume(data, 0x96)) {
                ByteBuffer value = readValue(data);
                expect(value, 0xEA); // UTF-8 charset.
                // The encoder quotes a subject only when its first UTF-8 byte has bit 7 set.
                if (value.remaining() >= 2 && value.get(value.position()) == 0x7F
                        && value.get(value.position() + 1) < 0) {
                    readByte(value);
                }
                subject = readString(value, StandardCharsets.UTF_8);
                require(!value.hasRemaining());
            }

            expect(data, 0x8E); // Message size, required by the compose form.
            int size = (int) readLongInteger(data, 4);
            require(size > 0);
            expect(data, 0x88);
            ByteBuffer expiry = readValue(data);
            int expiryToken = readByte(expiry);
            require(expiryToken == ABSOLUTE_EXPIRY || expiryToken == RELATIVE_EXPIRY);
            boolean absolute = expiryToken == ABSOLUTE_EXPIRY;
            long expiryValue = readLongInteger(expiry, absolute ? 8 : 4);
            require(expiryValue <= (absolute ? Instant.MAX.getEpochSecond() : Integer.MAX_VALUE));
            Instant expiresAt = absolute ? Instant.ofEpochSecond(expiryValue) : null;
            int expirySeconds = absolute ? 0 : (int) expiryValue;
            require(!expiry.hasRemaining());

            expect(data, 0x83); // Content location, required by the compose form.
            String location = readString(data, StandardCharsets.US_ASCII);
            require(!data.hasRemaining() && isValidContentLocation(location));
            return new Fields(from, subject, location, size, expirySeconds, expiresAt);
        } catch (BufferUnderflowException | IllegalArgumentException e) {
            return null;
        }
    }

    public static byte[] createRetrieveConf(String from, String subject, String body) {
        byte[] text = body.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        data.write(0x8C); // X-Mms-Message-Type.
        data.write(0x84); // M-Retrieve.conf.
        data.write(0x8D); // X-Mms-MMS-Version.
        data.write(0x91); // MMS 1.1.
        data.write(0x85); // Date.
        writeLongInteger(data, System.currentTimeMillis() / 1000);
        data.write(0x8B); // Message-ID.
        writeText(data, UUID.randomUUID().toString());
        data.write(0x99); // X-Mms-Retrieve-Status.
        data.write(0x80); // Ok.
        writeFromAndSubject(data, from, subject.getBytes(StandardCharsets.UTF_8));

        data.write(0x84); // Content-Type.
        data.write(0xA3); // application/vnd.wap.multipart.mixed.
        data.write(1); // One body part.

        ByteArrayOutputStream headers = new ByteArrayOutputStream();
        headers.write(3); // Content-Type value length.
        headers.write(0x83); // text/plain.
        headers.write(0x81); // Charset parameter.
        headers.write(0xEA); // UTF-8.
        headers.write(0x8E); // Part Content-Location.
        writeText(headers, "body.txt");

        writeUintvar(data, headers.size());
        writeUintvar(data, text.length);
        byte[] headerBytes = headers.toByteArray();
        data.write(headerBytes, 0, headerBytes.length);
        data.write(text, 0, text.length);
        return data.toByteArray();
    }

    private static void writeFromAndSubject(ByteArrayOutputStream data, String from,
                                            byte[] subjectBytes) {
        if (!from.isEmpty()) {
            String address = isPlmnAddress(from) ? from + "/TYPE=PLMN" : from;
            data.write(0x89); // From.
            writeValueLength(data, address.length() + 2);
            data.write(0x80); // Address-present token.
            writeText(data, address);
        }
        if (subjectBytes.length > 0) {
            data.write(0x96); // Subject.
            boolean quote = (subjectBytes[0] & 0x80) != 0;
            int length = subjectBytes.length + (quote ? 3 : 2);
            writeValueLength(data, length);
            data.write(0xEA); // UTF-8 charset.
            if (quote) {
                data.write(0x7F); // WSP text-string quote.
            }
            data.write(subjectBytes, 0, subjectBytes.length);
            data.write(0);
        }
    }

    private static void writeUintvar(ByteArrayOutputStream data, int value) {
        int shift = 0;
        while ((value >>> shift) > 0x7F) {
            shift += 7;
        }
        for (; shift > 0; shift -= 7) {
            data.write((value >>> shift) | 0x80);
        }
        data.write(value & 0x7F);
    }

    private static ByteBuffer readValue(ByteBuffer data) {
        int length = readByte(data);
        require(length <= 31);
        if (length == 31) {
            length = readByte(data); // The encoder emits a single-octet uintvar.
            require(length < 128);
        }
        require(length <= data.remaining());
        ByteBuffer value = data.slice();
        value.limit(length);
        data.position(data.position() + length);
        return value;
    }

    private static long readLongInteger(ByteBuffer data, int maxBytes) {
        int count = readByte(data);
        require(count >= 1 && count <= maxBytes);
        long value = 0;
        for (int i = 0; i < count; i++) {
            value = (value << 8) | readByte(data);
        }
        require(value >= 0);
        return value;
    }

    private static boolean consume(ByteBuffer data, int value) {
        if (!data.hasRemaining() || Byte.toUnsignedInt(data.get(data.position())) != value) {
            return false;
        }
        data.get();
        return true;
    }

    private static void writeValueLength(ByteArrayOutputStream data, int length) {
        if (length > 30) {
            data.write(31); // Length-quote followed by a one-octet uintvar.
        }
        data.write(length);
    }

    private static void writeText(ByteArrayOutputStream data, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.US_ASCII);
        data.write(bytes, 0, bytes.length);
        data.write(0);
    }

    private static int byteCount(long value) {
        return Math.max(1, (Long.SIZE - Long.numberOfLeadingZeros(value) + 7) / 8);
    }

    private static void writeLongInteger(ByteArrayOutputStream data, long value) {
        int count = byteCount(value);
        data.write(count);
        for (int shift = (count - 1) * 8; shift >= 0; shift -= 8) {
            data.write((int) (value >>> shift));
        }
    }
}
