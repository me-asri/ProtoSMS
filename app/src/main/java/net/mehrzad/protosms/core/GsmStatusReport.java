package net.mehrzad.protosms.core;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

public final class GsmStatusReport {
    private GsmStatusReport() {}

    /** Returns the discharge time in the device's local zone, or null for an invalid report. */
    @Nullable
    public static LocalDateTime readDischargeTime(@NonNull byte[] pdu) {
        if (pdu.length == 0) {
            return null;
        }
        int tpduStart = Byte.toUnsignedInt(pdu[0]) + 1;
        int addressStart = tpduStart + 2; // Skip TP-MTI and TP-MR.
        if (addressStart >= pdu.length || (pdu[tpduStart] & 0x03) != 0x02) {
            return null;
        }
        int addressDigits = Byte.toUnsignedInt(pdu[addressStart]);
        // Skip the address length, type and value, then the seven-octet TP-SCTS.
        int offset = addressStart + 2 + (addressDigits + 1) / 2 + 7;
        if (pdu.length - offset < 8) { // Seven TP-DT octets followed by TP-Status.
            return null;
        }

        try {
            int year = readGsmDecimal(pdu[offset]);
            int month = readGsmDecimal(pdu[offset + 1]);
            int day = readGsmDecimal(pdu[offset + 2]);
            int hour = readGsmDecimal(pdu[offset + 3]);
            int minute = readGsmDecimal(pdu[offset + 4]);
            int second = readGsmDecimal(pdu[offset + 5]);
            int zoneByte = Byte.toUnsignedInt(pdu[offset + 6]);
            int quarterHours = readGsmDecimal(zoneByte & ~0x08);
            if ((zoneByte & 0x08) != 0) {
                quarterHours = -quarterHours;
            }

            LocalDateTime carrierTime = LocalDateTime.of(year + (year >= 90 ? 1900 : 2000),
                    month, day, hour, minute, second);
            return LocalDateTime.ofInstant(
                    carrierTime.toInstant(ZoneOffset.UTC).minusSeconds(quarterHours * 15L * 60L),
                    ZoneId.systemDefault());
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static int readGsmDecimal(int value) {
        int tens = value & 0x0F;
        int ones = (value >>> 4) & 0x0F;
        if (tens > 9 || ones > 9) {
            throw new DateTimeException("Invalid GSM timestamp digit");
        }
        return tens * 10 + ones;
    }
}
