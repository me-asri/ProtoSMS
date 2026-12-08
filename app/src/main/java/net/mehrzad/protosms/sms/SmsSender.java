package net.mehrzad.protosms.sms;

import android.app.PendingIntent;
import android.content.Context;
import android.os.RemoteException;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.data.entities.SentSms;
import net.mehrzad.protosms.data.repository.SentSmsRepository;
import net.mehrzad.protosms.receivers.SmsSentReceiver;
import net.mehrzad.protosms.services.ITelephonyController;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public class SmsSender {
    private static final String TAG = SmsSender.class.getSimpleName();

    private final Context mContext;
    private final SentSmsRepository mSentSmsRepository;
    private final Executor mSendExecutor;

    public SmsSender(Context context, SentSmsRepository sentSmsRepository, Executor sendExecutor) {
        mContext = context.getApplicationContext();
        mSentSmsRepository = sentSmsRepository;
        mSendExecutor = sendExecutor;
    }

    /**
     * Returns an error string resource, or null when dispatch is accepted.
     */
    public CompletableFuture<Integer> sendSms(SentSms sms, int subscriptionId,
                                              ITelephonyController controller) {
        return mSentSmsRepository.insertSentSms(sms)
                .whenComplete((id, failure) -> {
                    if (failure != null) {
                        Log.e(TAG, "sendSms: Failed to create SMS history entry", failure);
                    }
                })
                .thenComposeAsync(id -> dispatchSms(id, sms, subscriptionId, controller),
                        mSendExecutor);
    }

    private CompletableFuture<Integer> dispatchSms(long id, SentSms sms, int subscriptionId,
                                                   ITelephonyController controller) {
        @StringRes Integer error = null;
        try {
            PendingIntent sentIntent = SmsSentReceiver.getPendingIntentForSent(mContext, id);
            PendingIntent deliveryIntent = sms.pdu.isStatusReportRequested()
                    ? SmsSentReceiver.getPendingIntentForDelivery(mContext, id) : null;
            controller.sendRawPdu(sms.pdu, sentIntent, deliveryIntent, subscriptionId);
        } catch (RemoteException e) {
            Log.e(TAG, "dispatchSms: Telephony service connection failed", e);
            error = R.string.error_service_connection_failure;
        } catch (RuntimeException e) {
            Log.e(TAG, "dispatchSms: Failed to send SMS", e);
            error = R.string.error_sms_send_fail;
        }

        @Nullable Integer sendError = error;
        int status = sendError == null ? SentSms.SMS_STATUS_PENDING : SentSms.SMS_STATUS_REJECTED;
        return mSentSmsRepository.setSentSmsStatusById(id, status).handle(
                (unused, failure) -> {
                    if (failure != null) {
                        Log.e(TAG, "dispatchSms: Failed to update SMS history entry " + id, failure);
                    }
                    return sendError;
                });
    }
}
