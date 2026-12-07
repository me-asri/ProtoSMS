package net.mehrzad.protosms.data;

import androidx.annotation.Nullable;
import androidx.room.TypeConverter;

import net.mehrzad.protosms.core.GsmSubmitPdu;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

public class Converters {
    @TypeConverter
    @Nullable
    public static String pduToString(@Nullable GsmSubmitPdu pdu) {
        return (pdu == null) ? null : pdu.toHexString();
    }

    @TypeConverter
    @Nullable
    public static GsmSubmitPdu pduFromString(@Nullable String string) {
        if (string == null) {
            return null;
        }
        try {
            return GsmSubmitPdu.fromHexString(string);
        } catch (IllegalArgumentException e) {
            // Keep history readable if an older version stored a malformed PDU.
            return null;
        }
    }

    @TypeConverter
    @Nullable
    public static Long localDateToTimestamp(@Nullable LocalDateTime date) {
        return (date == null) ? null : date.toEpochSecond(ZoneOffset.UTC);
    }

    @TypeConverter
    @Nullable
    public static LocalDateTime timestampToLocalDate(@Nullable Long timestamp) {
        return (timestamp == null) ? null : LocalDateTime.ofEpochSecond(timestamp, 0,
                ZoneOffset.UTC);
    }
}
