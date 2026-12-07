package net.mehrzad.protosms.core;

import android.util.Patterns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class MmsNotificationPdu {
    private MmsNotificationPdu() {}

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
        if (size != null) {
            data.write(0x8E); // X-Mms-Message-Size.
            writeLongInteger(data, size);
        }
        data.write(0x88); // X-Mms-Expiry.
        data.write(2 + byteCount(expirySeconds));
        data.write(0x81); // Relative expiry.
        writeLongInteger(data, expirySeconds);
        if (location != null) {
            data.write(0x83); // X-Mms-Content-Location.
            writeText(data, URI.create(location).toASCIIString());
        }

        return WapPushPdu.createMmsNotification(recipient, data.toByteArray(),
                requestDelivery);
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
