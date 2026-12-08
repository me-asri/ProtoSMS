package net.mehrzad.protosms.mms.hosting;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.sms.GsmSubmitPdu;
import net.mehrzad.protosms.sms.MmsNotificationPdu;

import java.io.IOException;
import java.time.Instant;

public final class HostedMmsNotification {
    public final GsmSubmitPdu pdu;
    private final MmsHostingProvider.HostedContent mHosted;

    private HostedMmsNotification(GsmSubmitPdu pdu, MmsHostingProvider.HostedContent hosted) {
        this.pdu = pdu;
        mHosted = hosted;
    }

    public void deleteQuietly() {
        mHosted.deleteQuietly();
    }

    @Nullable
    public static HostedMmsNotification prepare(MmsHostingProvider provider, String recipient, String from,
                                     String subject, String body, boolean requestDelivery)
            throws IOException {
        if (MmsNotificationPdu.create(recipient, from, null,
                1, 0, subject, requestDelivery) == null) {
            return null;
        }

        byte[] content = MmsNotificationPdu.createRetrieveConf(from, subject, body);
        MmsHostingProvider.HostedContent hosted = provider.upload(content);
        HostedMmsNotification notification = null;
        try {
            if (hosted.expiresAt.getEpochSecond() <= Instant.now().getEpochSecond()) {
                throw new IOException("Invalid upload expiry");
            }
            GsmSubmitPdu pdu = MmsNotificationPdu.createWithAbsoluteExpiry(recipient, from,
                    hosted.url, content.length, hosted.expiresAt, subject, requestDelivery);
            if (pdu != null) {
                notification = new HostedMmsNotification(pdu, hosted);
            }
            return notification;
        } finally {
            if (notification == null) {
                hosted.deleteQuietly();
            }
        }
    }
}
