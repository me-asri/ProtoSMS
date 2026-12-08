package net.mehrzad.protosms.sms;

import android.annotation.SuppressLint;
import android.os.Parcel;
import android.os.Parcelable;
import android.telephony.PhoneNumberUtils;
import android.telephony.SmsMessage;

import androidx.annotation.IntDef;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.jetbrains.annotations.NotNull;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * GSM SMS-SUBMIT PDU holder.
 * <p>
 * Modeled after Android's {@link SmsMessage.SubmitPdu}
 * <p>
 * Does not support CDMA
 */
@SuppressWarnings("unused")
public class GsmSubmitPdu implements Parcelable {
    /* SMS classes */
    public static final int MESSAGE_CLASS_NONE = -1;
    public static final int MESSAGE_CLASS_0 = 0b00;
    public static final int MESSAGE_CLASS_1 = 0b01;
    public static final int MESSAGE_CLASS_2 = 0b10;
    public static final int MESSAGE_CLASS_3 = 0b11;

    @Retention(RetentionPolicy.SOURCE)
    @IntDef({MESSAGE_CLASS_NONE, MESSAGE_CLASS_0, MESSAGE_CLASS_1, MESSAGE_CLASS_2, MESSAGE_CLASS_3})
    public @interface MessageClass {}

    /* Message encoding */
    public static final int MESSAGE_ENCODING_7BIT = 0b00;
    public static final int MESSAGE_ENCODING_8BIT = 0b01;
    public static final int MESSAGE_ENCODING_UCS2 = 0b10;
    public static final int MESSAGE_ENCODING_RESERVED = 0b11;

    @Retention(RetentionPolicy.SOURCE)
    @IntDef({MESSAGE_ENCODING_7BIT, MESSAGE_ENCODING_8BIT, MESSAGE_ENCODING_UCS2,
            MESSAGE_ENCODING_RESERVED})
    public @interface MessageEncoding {}

    /* SMS protocol identifiers */
    public static final byte MESSAGE_PROTOCOL_NORMAL = 0x00;
    public static final byte MESSAGE_PROTOCOL_SM_TYPE_0 = 0x40;
    public static final byte MESSAGE_PROTOCOL_REPLACE_SM_TYPE_1 = 0x41;
    public static final byte MESSAGE_PROTOCOL_REPLACE_SM_TYPE_2 = 0x42;
    public static final byte MESSAGE_PROTOCOL_REPLACE_SM_TYPE_3 = 0x43;
    public static final byte MESSAGE_PROTOCOL_REPLACE_SM_TYPE_4 = 0x44;
    public static final byte MESSAGE_PROTOCOL_REPLACE_SM_TYPE_5 = 0x45;
    public static final byte MESSAGE_PROTOCOL_REPLACE_SM_TYPE_6 = 0x46;
    public static final byte MESSAGE_PROTOCOL_REPLACE_SM_TYPE_7 = 0x47;

    @Nullable
    public final byte[] encodedScAddress;
    public final byte[] encodedMessage;

    private static final int MAX_USER_DATA_BYTES = 140;
    private static final int MAX_TEXT_SEPTETS = 160;
    private static final int GSM_ESCAPE = 0x1B;
    private static final int GSM_EXTENSION = 0x80;

    // Each character's index is its code in the GSM 7-bit default alphabet.
    private static final String GSM_ALPHABET =
            "@£$¥èéùìòÇ\nØø\rÅåΔ_ΦΓΛΩΠΨΣΘΞ\u001BÆæßÉ"
                    + " !\"#¤%&'()*+,-./0123456789:;<=>?"
                    + "¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§"
                    + "¿abcdefghijklmnopqrstuvwxyzäöñüà";

    private SmsMessage mSmsMessage;

    private GsmSubmitPdu(@Nullable byte[] encodedScAddress, @NonNull byte[] encodedMessage) {
        this.encodedScAddress = encodedScAddress;
        this.encodedMessage = encodedMessage;
    }

    private GsmSubmitPdu(@NonNull Parcel in) {
        encodedScAddress = in.createByteArray();
        encodedMessage = in.createByteArray();
    }

    /**
     * Returns current destination address
     *
     * @return destination address
     */
    public String getDestinationAddress() {
        int size = ((Byte.toUnsignedInt(encodedMessage[2]) + 1) / 2);
        return PhoneNumberUtils.calledPartyBCDToString(encodedMessage,
                3, size + 1, PhoneNumberUtils.BCD_EXTENDED_TYPE_EF_ADN);
    }

    /**
     * Set message class
     * <p>
     * See {@link MessageClass}
     *
     * @param clazz message class
     */
    public GsmSubmitPdu setMessageClass(@MessageClass int clazz) {
        int pos = ((Byte.toUnsignedInt(encodedMessage[2]) + 1) / 2) + 5;
        byte tpdcs = encodedMessage[pos];
        switch (clazz) {
            case MESSAGE_CLASS_NONE:
                tpdcs &= ~(1 << 4);
                tpdcs &= ~1 & ~(1 << 1);
                break;
            case MESSAGE_CLASS_0:
                tpdcs |= (1 << 4);
                tpdcs &= ~1 & ~(1 << 1);
                break;
            case MESSAGE_CLASS_1:
                tpdcs |= (1 << 4);
                tpdcs = (byte) ((tpdcs & ~0b11) | 0b01);
                break;
            case MESSAGE_CLASS_2:
                tpdcs |= (1 << 4);
                tpdcs &= ~1;
                tpdcs |= (1 << 1);
                break;
            case MESSAGE_CLASS_3:
                tpdcs |= (1 << 4);
                tpdcs |= 1 | (1 << 1);
        }

        byte[] encCopy = Arrays.copyOf(encodedMessage, encodedMessage.length);
        encCopy[pos] = tpdcs;
        return new GsmSubmitPdu(encodedScAddress, encCopy);
    }

    /**
     * Returns the current message class
     * <p>
     * See {@link MessageClass}
     *
     * @return message class
     */
    @SuppressLint("WrongConstant")
    @MessageClass
    public int getMessageClass() {
        int pos = ((Byte.toUnsignedInt(encodedMessage[2]) + 1) / 2) + 5;
        byte tpdcs = encodedMessage[pos];

        if (((tpdcs >> 4) & 1) == 0) {
            return MESSAGE_CLASS_NONE;
        }
        return (tpdcs & 0b11);
    }

    /**
     * Returns message encoding
     * <p>
     * See {@link MessageEncoding}
     *
     * @return message encoding
     */
    @SuppressLint("WrongConstant")
    @MessageEncoding
    public int getMessageEncoding() {
        return (getDataCodingScheme() >>> 2) & 0b11;
    }

    public int getDataCodingScheme() {
        int pos = ((Byte.toUnsignedInt(encodedMessage[2]) + 1) / 2) + 5;
        return Byte.toUnsignedInt(encodedMessage[pos]);
    }

    /**
     * @return whether message is text or not
     */
    public boolean isText() {
        int encoding = getMessageEncoding();
        return (encoding == MESSAGE_ENCODING_7BIT) || (encoding == MESSAGE_ENCODING_UCS2);
    }

    /**
     * @return SmsMessage object for this PDU
     */
    @Nullable
    public synchronized SmsMessage getSmsMessage() {
        if (mSmsMessage == null) {
            int pduLength = ((encodedScAddress == null) ? 1 : encodedScAddress.length)
                    + encodedMessage.length;
            byte[] pdu = new byte[pduLength];

            if (encodedScAddress == null) {
                pdu[0] = 0;
                System.arraycopy(encodedMessage, 0, pdu, 1, encodedMessage.length);
            } else {
                System.arraycopy(encodedScAddress, 0, pdu, 0, encodedScAddress.length);
                System.arraycopy(encodedMessage, 0, pdu, encodedScAddress.length,
                        encodedMessage.length);
            }
            mSmsMessage = SmsMessage.createFromPdu(pdu, "3gpp");
        }

        return mSmsMessage;
    }

    /**
     * @return message reference
     */
    public byte getMessageRef() {
        return encodedMessage[1];
    }


    /**
     * @return message protocol (TP-PID)
     */
    public byte getMessageProtocol() {
        int pos = ((Byte.toUnsignedInt(encodedMessage[2]) + 1) / 2) + 4;
        return encodedMessage[pos];
    }

    /**
     * Set message protocol (TP-PID) field
     *
     * @param protocol protocol
     */
    public GsmSubmitPdu setMessageProtocol(byte protocol) {
        int pos = ((Byte.toUnsignedInt(encodedMessage[2]) + 1) / 2) + 4;

        byte[] encCopy = Arrays.copyOf(encodedMessage, encodedMessage.length);
        encCopy[pos] = protocol;
        return new GsmSubmitPdu(encodedScAddress, encCopy);
    }

    /**
     * Set whether status report is requested for this message or not
     *
     * @param state whether to request or not
     */
    public GsmSubmitPdu setStatusReportRequested(boolean state) {
        byte[] encCopy = Arrays.copyOf(encodedMessage, encodedMessage.length);
        if (state) {
            encCopy[0] |= 0x20;
        } else {
            encCopy[0] &= ~0x20;
        }
        return new GsmSubmitPdu(encodedScAddress, encCopy);
    }

    /**
     * @return is status report requested
     */
    public boolean isStatusReportRequested() {
        return (encodedMessage[0] & 0x20) != 0;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(@NonNull Parcel dest, int flags) {
        dest.writeByteArray(encodedScAddress);
        dest.writeByteArray(encodedMessage);
    }

    @NonNull
    @Override
    public String toString() {
        return "PDU{" + toHexString() + "}";
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        GsmSubmitPdu pdu = (GsmSubmitPdu) o;
        return Arrays.equals(encodedScAddress, pdu.encodedScAddress)
                && Arrays.equals(encodedMessage, pdu.encodedMessage);
    }

    @Override
    public int hashCode() {
        return Objects.hash(Arrays.hashCode(encodedScAddress), Arrays.hashCode(encodedMessage));
    }

    /**
     * Create SubmitPdu instance from PDU hex string
     * <p>
     * Tools such as <a href="https://www.nobbi.com/pduspy.html">PDUspy</a> may be used to create such hex string.
     *
     * @param hex PDU in hex format
     * @return a <code>SubmitPdu</code> instance wrapping specified input
     */
    @NotNull
    public static GsmSubmitPdu fromHexString(@NonNull String hex) throws IllegalArgumentException {
        try {
            byte[] bytes = bytesFromHex(hex);
            int tpduStart = Byte.toUnsignedInt(bytes[0]) + 1;
            if (bytes.length - tpduStart < 3) {
                throw new IllegalArgumentException("Invalid PDU length");
            }

            byte[] smsc = tpduStart == 1 ? null : Arrays.copyOfRange(bytes, 0, tpduStart);
            byte[] tpdu = Arrays.copyOfRange(bytes, tpduStart, bytes.length);
            int addressBytes = (Byte.toUnsignedInt(tpdu[2]) + 1) / 2;
            if (tpdu.length < addressBytes + 6) {
                throw new IllegalArgumentException("PDU is missing TP-DCS");
            }

            return new GsmSubmitPdu(smsc, tpdu);
        } catch (ArrayIndexOutOfBoundsException | IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid PDU string", e);
        }
    }

    /**
     * Parses user-entered SMS-SUBMIT bytes and verifies the declared user-data length.
     */
    @NonNull
    public static GsmSubmitPdu fromRawHexString(@NonNull String hex) {
        GsmSubmitPdu pdu = fromHexString(hex);
        byte[] tpdu = pdu.encodedMessage;
        int flags = Byte.toUnsignedInt(tpdu[0]);
        if ((flags & 0x03) != 0x01) {
            throw new IllegalArgumentException("Expected SMS-SUBMIT");
        }

        int addressBytes = (Byte.toUnsignedInt(tpdu[2]) + 1) / 2;
        int dcs = Byte.toUnsignedInt(tpdu[addressBytes + 5]);
        int validityFormat = (flags >>> 3) & 0x03;
        int validityBytes = validityFormat == 0 ? 0 : validityFormat == 2 ? 1 : 7;
        int lengthOffset = addressBytes + 6 + validityBytes;
        if (lengthOffset >= tpdu.length) {
            throw new IllegalArgumentException("Missing validity period or user-data length");
        }

        int userDataLength = Byte.toUnsignedInt(tpdu[lengthOffset]);
        int userDataBytes = usesSeptetLength(dcs) ? (userDataLength * 7 + 7) / 8 : userDataLength;
        if (userDataBytes > MAX_USER_DATA_BYTES
                || tpdu.length - lengthOffset - 1 != userDataBytes) {
            throw new IllegalArgumentException("Invalid user-data length");
        }
        if ((flags & 0x40) != 0 && (userDataBytes == 0
                || Byte.toUnsignedInt(tpdu[lengthOffset + 1]) >= userDataBytes)) {
            throw new IllegalArgumentException("Invalid user-data header length");
        }
        return pdu;
    }

    private static boolean usesSeptetLength(int dcs) {
        // General and automatic-deletion groups use the alphabet bits, unless compressed.
        if (dcs < 0x80) {
            return (dcs & 0x2C) == 0;
        }
        int group = dcs >>> 4;
        if (group == 0x0F) {
            return (dcs & 0x04) == 0;
        }
        // Discard/store GSM MWI groups and reserved coding groups use the default alphabet.
        return group <= 0x0D;
    }

    /**
     * @return PDU in hex format
     */
    public String toHexString() {
        String smsc = encodedScAddress == null ? "00" : bytesToHex(encodedScAddress);
        String tpdu = bytesToHex(encodedMessage);

        return smsc + tpdu;
    }

    /**
     * Gets an SMS-SUBMIT PDU for a destination address and a message.
     * This method will not attempt to use any GSM national language 7 bit encodings.
     *
     * @param scAddress             Service Centre address. Null means use default.
     * @param destinationAddress    the address of the destination for the message.
     * @param message               string representation of the message payload.
     * @param statusReportRequested indicates whether a report is requested for this message.
     * @return a <code>SubmitPdu</code> containing the encoded SC address if applicable and the
     * encoded message. Returns null on encode error.
     */
    @Nullable
    public static GsmSubmitPdu getSubmitPdu(@Nullable String scAddress,
                                            @NonNull String destinationAddress,
                                            @NonNull String message,
                                            boolean statusReportRequested) {
        int septets = countGsmSeptets(message);
        if (septets >= 0) {
            if (septets > MAX_TEXT_SEPTETS) {
                return null;
            }
            byte[] userData = new byte[(septets * 7 + 7) / 8];
            int bit = 0;
            for (int i = 0; i < message.length(); i++) {
                int code = gsmCode(message.charAt(i));
                if ((code & GSM_EXTENSION) != 0) {
                    packSeptet(userData, bit, GSM_ESCAPE);
                    bit += 7;
                }
                packSeptet(userData, bit, code & 0x7F);
                bit += 7;
            }
            return encodeSubmit(scAddress, destinationAddress, statusReportRequested,
                    false, 0x00, septets, userData);
        }

        if (message.length() > MAX_USER_DATA_BYTES / 2) {
            return null;
        }
        byte[] userData = message.getBytes(StandardCharsets.UTF_16BE);
        return encodeSubmit(scAddress, destinationAddress, statusReportRequested,
                false, 0x08, userData.length, userData);
    }

    /**
     * Gets an SMS-SUBMIT PDU for a data message to a destination address &amp; port.
     * This method will not attempt to use any GSM national language 7 bit encodings.
     *
     * @param scAddress             Service Centre address. Null means use default.
     * @param destinationAddress    the address of the destination for the message.
     * @param destinationPort       the port to deliver the message to at the destination.
     * @param data                  the data for the message.
     * @param statusReportRequested indicates whether a report is requested for this message.
     * @return a <code>SubmitPdu</code> containing the encoded SC address if applicable and the
     * encoded message. Returns null on encode error.
     */
    @Nullable
    public static GsmSubmitPdu getSubmitPdu(@Nullable String scAddress,
                                            @NonNull String destinationAddress,
                                            short destinationPort,
                                            byte[] data,
                                            boolean statusReportRequested) {
        // UDHL, 16-bit port addressing IE, destination port and source port (zero).
        final int headerBytes = 7;
        if (data.length > MAX_USER_DATA_BYTES - headerBytes) {
            return null;
        }
        byte[] userData = ByteBuffer.allocate(headerBytes + data.length)
                .put((byte) 6)
                .put((byte) 0x05)
                .put((byte) 4)
                .putShort(destinationPort)
                .putShort((short) 0)
                .put(data)
                .array();
        return encodeSubmit(scAddress, destinationAddress, statusReportRequested,
                true, 0x04, userData.length, userData);
    }

    /** Builds a discard-message MWI for voicemail, fax, email, or other (types 0 through 3). */
    @Nullable
    public static GsmSubmitPdu getMwiSubmitPdu(@NonNull String destinationAddress,
                                              int indicationType, boolean active,
                                              boolean statusReportRequested) {
        if (indicationType < 0 || indicationType > 3) {
            return null;
        }
        int dcs = 0xC0 | (active ? 0x08 : 0) | indicationType;
        return encodeSubmit(null, destinationAddress, statusReportRequested,
                false, dcs, 0, new byte[0]);
    }

    /** Returns the remaining GSM septets or UTF-16 code units for one message. */
    public static int getRemainingTextUnits(@NonNull CharSequence message) {
        int septets = countGsmSeptets(message);
        return septets >= 0 ? MAX_TEXT_SEPTETS - septets
                : MAX_USER_DATA_BYTES / 2 - message.length();
    }

    private static int countGsmSeptets(CharSequence message) {
        int count = 0;
        for (int i = 0; i < message.length(); i++) {
            int code = gsmCode(message.charAt(i));
            if (code < 0) {
                return -1;
            }
            count += (code & GSM_EXTENSION) != 0 ? 2 : 1;
        }
        return count;
    }

    private static int gsmCode(char character) {
        switch (character) {
            case '\f': return GSM_EXTENSION | 0x0A;
            case '^': return GSM_EXTENSION | 0x14;
            case '{': return GSM_EXTENSION | 0x28;
            case '}': return GSM_EXTENSION | 0x29;
            case '\\': return GSM_EXTENSION | 0x2F;
            case '[': return GSM_EXTENSION | 0x3C;
            case '~': return GSM_EXTENSION | 0x3D;
            case ']': return GSM_EXTENSION | 0x3E;
            case '|': return GSM_EXTENSION | 0x40;
            case '€': return GSM_EXTENSION | 0x65;
            default:
                int code = GSM_ALPHABET.indexOf(character);
                return code == GSM_ESCAPE ? -1 : code;
        }
    }

    private static void packSeptet(byte[] packed, int bit, int code) {
        int index = bit / 8;
        int shift = bit % 8;
        packed[index] |= (byte) (code << shift);
        if (shift > 1) {
            packed[index + 1] |= (byte) (code >>> (8 - shift));
        }
    }

    @Nullable
    private static GsmSubmitPdu encodeSubmit(@Nullable String scAddress,
                                             @NonNull String destinationAddress,
                                             boolean statusReportRequested, boolean hasHeader,
                                             int codingScheme, int userDataLength, byte[] userData) {
        byte[] destination = PhoneNumberUtils.networkPortionToCalledPartyBCD(destinationAddress);
        if (destination == null || destination.length < 2 || destination.length > 11) {
            return null;
        }
        int addressDigits = (destination.length - 1) * 2;
        if ((destination[destination.length - 1] & 0xF0) == 0xF0) {
            addressDigits--;
        }
        byte[] smsc = scAddress == null ? null
                : PhoneNumberUtils.networkPortionToCalledPartyBCDWithLength(scAddress);
        if (scAddress != null && smsc == null) {
            return null;
        }
        // TP-MTI=SUBMIT, no validity period, and optional TP-SRR and TP-UDHI.
        int flags = 0x01 | (statusReportRequested ? 0x20 : 0) | (hasHeader ? 0x40 : 0);
        byte[] tpdu = ByteBuffer.allocate(6 + destination.length + userData.length)
                .put((byte) flags)
                .put((byte) 0) // TP-MR, assigned by the dispatcher.
                .put((byte) addressDigits)
                .put(destination)
                .put(MESSAGE_PROTOCOL_NORMAL)
                .put((byte) codingScheme)
                .put((byte) userDataLength)
                .put(userData)
                .array();
        return new GsmSubmitPdu(smsc, tpdu);
    }

    public static final Creator<GsmSubmitPdu> CREATOR = new Creator<>() {
        public GsmSubmitPdu createFromParcel(Parcel in) {
            return new GsmSubmitPdu(in);
        }

        public GsmSubmitPdu[] newArray(int size) {
            return new GsmSubmitPdu[size];
        }
    };

    @NonNull
    private static String bytesToHex(@NonNull byte[] bytes) {
        char[] hexDigits = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'A', 'B',
                'C', 'D', 'E', 'F'};

        char[] hex = new char[bytes.length * 2];
        for (int j = 0; j < bytes.length; j++) {
            int v = bytes[j] & 0xFF;
            hex[j * 2] = hexDigits[v >>> 4];
            hex[j * 2 + 1] = hexDigits[v & 0x0F];
        }
        return new String(hex);
    }

    @NonNull
    private static byte[] bytesFromHex(@NonNull String s) throws IllegalArgumentException {
        int len = s.length();
        if (len % 2 != 0) {
            throw new IllegalArgumentException("Input must have even length");
        }

        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            int hi = Character.digit(s.charAt(i), 16);
            int lo = Character.digit(s.charAt(i + 1), 16);
            if (hi == -1 || lo == -1) {
                throw new IllegalArgumentException("Input contains invalid hex character(s)");
            }
            data[i / 2] = (byte) ((hi << 4) + lo);
        }
        return data;
    }
}
