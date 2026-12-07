package net.mehrzad.protosms.receivers;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.telephony.SmsMessage;
import android.util.Log;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.App;
import net.mehrzad.protosms.BuildConfig;
import net.mehrzad.protosms.core.GsmStatusReport;
import net.mehrzad.protosms.data.entities.SentSms;
import net.mehrzad.protosms.data.repository.SentSmsRepository;

import java.time.LocalDateTime;


public class SmsSentReceiver extends BroadcastReceiver {
    private static final String TAG = SmsSentReceiver.class.getSimpleName();

    public static final String ACTION_SMS_SENT = BuildConfig.APPLICATION_ID
            + ".action.SMS_SENT";
    public static final String ACTION_SMS_DELIVERED = BuildConfig.APPLICATION_ID
            + ".action.SMS_DELIVERED";

    public static final String EXTRA_PDU = "pdu";

    public static final String EXTRA_FORMAT = "format";

    private SentSmsRepository mSentSmsRepository;

    @Override
    public void onReceive(Context context, Intent intent) {
        mSentSmsRepository = ((App) context.getApplicationContext()).getAppContainer()
                .getSentSmsRepository();

        Long smsId;
        if (intent == null || (smsId = getIdFromIntentData(intent.getData())) == null) {
            Log.w(TAG, "onReceive: ignoring invalid intent");
            return;
        }

        String action = intent.getAction();
        if (ACTION_SMS_SENT.equals(action)) {
            onSmsSent(smsId);
        } else if (ACTION_SMS_DELIVERED.equals(action)) {
            onSmsDelivered(smsId, intent.getStringExtra(EXTRA_FORMAT),
                    intent.getByteArrayExtra(EXTRA_PDU));
        }
    }

    private void onSmsSent(long smsId) {
        int resultCode = getResultCode();

        int status = (resultCode == Activity.RESULT_OK)
                ? SentSms.SMS_STATUS_SENT : SentSms.SMS_STATUS_FAILED;

        PendingResult pending = goAsync();
        mSentSmsRepository.recordSendResult(smsId, status, resultCode)
                .whenComplete((unused, error) -> {
                    if (error != null) {
                        Log.w(TAG, "onSmsSent: failed to update SentSms #" + smsId, error);
                    }
                    pending.finish();
                });
    }

    private void onSmsDelivered(long smsId, @Nullable String format, @Nullable byte[] pdu) {
        if (pdu == null || (!"3gpp".equals(format) && !"3gpp2".equals(format))) {
            return;
        }
        SmsMessage report = SmsMessage.createFromPdu(pdu, format);
        if (report == null || !report.isStatusReportMessage()) {
            return;
        }

        boolean gsm = "3gpp".equals(format);
        int status = report.getStatus();
        int errorClass = (status >>> 24) & 0x03;
        boolean delivered = gsm ? status == 0 : errorClass == 0;
        // GSM statuses 0x40–0x7F indicate that the carrier has stopped trying.
        boolean deliveryFailed = gsm ? status >= 0x40 && status <= 0x7F : errorClass == 3;
        if (!delivered && !deliveryFailed) {
            return;
        }

        LocalDateTime dischargeTime = delivered && gsm ? GsmStatusReport.readDischargeTime(pdu) : null;
        LocalDateTime deliveredAt = delivered
                ? (dischargeTime != null ? dischargeTime : LocalDateTime.now()) : null;
        int outcome = delivered ? SentSms.SMS_STATUS_DELIVERED : SentSms.SMS_STATUS_DELIVERY_FAILED;
        PendingResult pending = goAsync();
        mSentSmsRepository.recordDeliveryOutcome(smsId, outcome, deliveredAt)
                .whenComplete((unused, error) -> {
                    if (error != null) {
                        Log.w(TAG, "onSmsDelivered: failed to update SentSms #" + smsId, error);
                    }
                    pending.finish();
                });
    }

    public static Uri getIntentDataFromId(long id) {
        return Uri.parse("sent-sms://" + id);
    }

    @Nullable
    public static Long getIdFromIntentData(Uri uri) {
        if (uri == null) {
            return null;
        }
        if (!"sent-sms".equals(uri.getScheme())) {
            return null;
        }
        String authority = uri.getAuthority();
        if (authority == null) {
            return null;
        }
        try {
            return Long.parseLong(authority);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static PendingIntent getPendingIntentForSent(Context context, long id) {
        Intent intent = new Intent(context, SmsSentReceiver.class);
        intent.setAction(ACTION_SMS_SENT);
        intent.setData(getIntentDataFromId(id));

        return PendingIntent.getBroadcast(context,
                0, intent, PendingIntent.FLAG_IMMUTABLE);
    }

    public static PendingIntent getPendingIntentForDelivery(Context context, long id) {
        Intent intent = new Intent(context, SmsSentReceiver.class);
        intent.setAction(ACTION_SMS_DELIVERED);
        intent.setData(getIntentDataFromId(id));

        return PendingIntent.getBroadcast(context,
                0, intent, PendingIntent.FLAG_MUTABLE);
    }
}
