package net.mehrzad.protosms.sms;

import static net.mehrzad.protosms.sms.PushPduDecoder.expect;
import static net.mehrzad.protosms.sms.PushPduDecoder.readByte;
import static net.mehrzad.protosms.sms.PushPduDecoder.readString;
import static net.mehrzad.protosms.sms.PushPduDecoder.require;
import static net.mehrzad.protosms.sms.PushPduDecoder.wspPayload;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public final class WapPushPdu {
    static final short WAP_PUSH_PORT = 2948;
    private static final int CONTENT_TYPE_SI = 0x2E;
    private static final int CONTENT_TYPE_SL = 0x30;
    private static final int WML_APPLICATION = 0x02;

    private WapPushPdu() {}

    public static final class Fields {
        public final boolean serviceIndication;
        public final String url;
        public final String text;

        private Fields(boolean serviceIndication, String url, String text) {
            this.serviceIndication = serviceIndication;
            this.url = url;
            this.text = text;
        }
    }

    public static boolean isValidUrl(@NonNull String url) {
        try {
            URI uri = new URI(url);
            return ("http".equalsIgnoreCase(uri.getScheme())
                    || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null && uri.getUserInfo() == null && uri.getFragment() == null;
        } catch (URISyntaxException e) {
            return false;
        }
    }

    @Nullable
    public static GsmSubmitPdu createServiceIndication(@NonNull String recipient,
                                                      @NonNull String url, @NonNull String text,
                                                      boolean requestDelivery) {
        if (!isValidUrl(url) || text.indexOf(0) >= 0) {
            return null;
        }
        ByteArrayOutputStream body = newWbxml(0x05);
        body.write(0x45); // si, with content.
        body.write(text.isEmpty() ? 0x86 : 0xC6); // indication, with attributes and optional text.
        body.write(0x0B); // href.
        writeInlineString(body, URI.create(url).toASCIIString());
        body.write(0x01); // End attributes.
        if (!text.isEmpty()) {
            writeInlineString(body, text);
            body.write(0x01); // End indication content.
        }
        body.write(0x01); // End si content.
        return create(recipient, CONTENT_TYPE_SI, WML_APPLICATION, body.toByteArray(),
                requestDelivery);
    }

    @Nullable
    public static GsmSubmitPdu createServiceLoading(@NonNull String recipient,
                                                   @NonNull String url, boolean requestDelivery) {
        if (!isValidUrl(url)) {
            return null;
        }
        ByteArrayOutputStream body = newWbxml(0x06);
        body.write(0x85); // sl, with attributes.
        body.write(0x05); // action="execute-low".
        body.write(0x08); // href.
        writeInlineString(body, URI.create(url).toASCIIString());
        body.write(0x01); // End attributes.
        return create(recipient, CONTENT_TYPE_SL, WML_APPLICATION, body.toByteArray(),
                requestDelivery);
    }

    @Nullable
    public static Fields decode(GsmSubmitPdu pdu) {
        try {
            ByteBuffer data = wspPayload(pdu);
            int type = readByte(data);
            boolean indication = type == (0x80 | CONTENT_TYPE_SI);
            require(indication || type == (0x80 | CONTENT_TYPE_SL));
            expect(data, 0xAF, 0x80 | WML_APPLICATION);
            expect(data, 0x02, indication ? 0x05 : 0x06, 0x6A, 0x00);

            String url;
            String text = "";
            if (indication) {
                expect(data, 0x45); // si
                int token = readByte(data);
                require(token == 0x86 || token == 0xC6); // indication, optional content
                expect(data, 0x0B, 0x03); // href, inline string
                url = readString(data, StandardCharsets.UTF_8);
                expect(data, 0x01); // End attributes.
                if (token == 0xC6) {
                    expect(data, 0x03);
                    text = readString(data, StandardCharsets.UTF_8);
                    expect(data, 0x01); // End indication content.
                }
            } else {
                expect(data, 0x85, 0x05, 0x08, 0x03); // sl, execute-low, href, inline string
                url = readString(data, StandardCharsets.UTF_8);
            }
            expect(data, 0x01);
            require(!data.hasRemaining() && isValidUrl(url));
            return new Fields(indication, url, text);
        } catch (BufferUnderflowException | IllegalArgumentException e) {
            return null;
        }
    }

    @Nullable
    static GsmSubmitPdu create(String recipient, int contentType, int application,
                               byte[] payload, boolean requestDelivery) {
        ByteArrayOutputStream push = new ByteArrayOutputStream(6 + payload.length);
        push.write(0x01); // WSP transaction ID.
        push.write(0x06); // WSP Push.
        push.write(0x03); // Length of the content type and application ID headers.
        push.write(0x80 | contentType);
        push.write(0xAF); // X-Wap-Application-Id.
        push.write(0x80 | application);
        push.write(payload, 0, payload.length);
        return GsmSubmitPdu.getSubmitPdu(null, recipient, WAP_PUSH_PORT, push.toByteArray(),
                requestDelivery);
    }

    private static ByteArrayOutputStream newWbxml(int publicId) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.write(0x02); // WBXML 1.2.
        body.write(publicId);
        body.write(0x6A); // UTF-8.
        body.write(0x00); // Empty string table.
        return body;
    }

    private static void writeInlineString(ByteArrayOutputStream body, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        body.write(0x03); // STR_I.
        body.write(bytes, 0, bytes.length);
        body.write(0x00);
    }
}
