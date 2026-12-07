package net.mehrzad.protosms.ui.viewmodels;

import android.app.Application;
import android.app.PendingIntent;
import android.os.Handler;
import android.os.Looper;
import android.os.RemoteException;
import android.util.Log;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import net.mehrzad.protosms.App;
import net.mehrzad.protosms.R;
import net.mehrzad.protosms.data.entities.SentSms;
import net.mehrzad.protosms.data.repository.SentSmsRepository;
import net.mehrzad.protosms.receivers.SmsSentReceiver;
import net.mehrzad.protosms.services.ITelephonyController;
import net.mehrzad.protosms.utils.ConsumableEvent;
import net.mehrzad.protosms.utils.ObjUtils;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

public class SentSmsViewModel extends AndroidViewModel {
    private static final String TAG = SentSmsViewModel.class.getSimpleName();

    private final SentSmsRepository mSentSmsRepository;
    private final Executor mSendExecutor;
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final MutableLiveData<ConsumableEvent<Integer>> mSendResult = new MutableLiveData<>();
    private boolean mSendInProgress;

    private final LiveData<List<SentSms>> mAllSentSms;

    public SentSmsViewModel(@NonNull Application application) {
        super(application);

        mSentSmsRepository = ((App) application).getAppContainer()
                .getSentSmsRepository();
        mAllSentSms = mSentSmsRepository.getAllSentSms();
        mSendExecutor = ((App) application).getAppExecutors().diskIo;
    }

    public LiveData<List<SentSms>> getAllSentSms() {
        return mAllSentSms;
    }

    public LiveData<ConsumableEvent<Integer>> getSendResult() {
        return mSendResult;
    }

    @MainThread
    public boolean isSendInProgress() {
        return mSendInProgress;
    }

    @MainThread
    public void sendSms(SentSms sms, int subscriptionId, ITelephonyController controller) {
        if (mSendInProgress) {
            return;
        }
        mSendInProgress = true;
        mSentSmsRepository.insertSentSms(sms)
                .thenComposeAsync(id -> dispatchSms(id, sms, subscriptionId, controller),
                        mSendExecutor)
                .whenComplete((error, failure) -> {
                    if (failure != null) {
                        Log.e(TAG, "Failed to create SMS history entry", failure);
                    }
                    mMainHandler.post(() -> {
                        mSendInProgress = false;
                        Integer errorMessage = failure == null ? error
                                : Integer.valueOf(R.string.error_sms_entry_create_failed);
                        mSendResult.setValue(new ConsumableEvent<>(errorMessage, null));
                    });
                });
    }

    private CompletableFuture<Integer> dispatchSms(long id, SentSms sms, int subscriptionId,
                                                   ITelephonyController controller) {
        @StringRes Integer error = null;
        try {
            Application app = getApplication();
            PendingIntent sentIntent = SmsSentReceiver.getPendingIntentForSent(app, id);
            PendingIntent deliveryIntent = sms.pdu.isStatusReportRequested()
                    ? SmsSentReceiver.getPendingIntentForDelivery(app, id) : null;
            controller.sendRawPdu(sms.pdu, sentIntent, deliveryIntent, subscriptionId);
        } catch (RemoteException e) {
            Log.e(TAG, "Telephony service connection failed", e);
            error = R.string.error_service_connection_failure;
        } catch (RuntimeException e) {
            Log.e(TAG, "Failed to send SMS", e);
            error = R.string.error_sms_send_fail;
        }

        @Nullable Integer sendError = error;
        int status = sendError == null ? SentSms.SMS_STATUS_PENDING : SentSms.SMS_STATUS_REJECTED;
        return mSentSmsRepository.setSentSmsStatusById(id, status).handle((unused, failure) -> {
            if (failure != null) {
                Log.e(TAG, "Failed to update SMS history entry " + id, failure);
            }
            return sendError;
        });
    }

    public LiveData<ConsumableEvent<Void>> deleteSentSms(SentSms sms) {
        MutableLiveData<ConsumableEvent<Void>> event = new MutableLiveData<>();

        mSentSmsRepository.deleteSentSms(sms)
                .whenComplete((unused, throwable) ->
                        event.postValue(new ConsumableEvent<>(null,
                                ObjUtils.unwrapCompletionException(throwable))));
        return event;
    }

    public LiveData<ConsumableEvent<Void>> deleteAllSentSms() {
        MutableLiveData<ConsumableEvent<Void>> event = new MutableLiveData<>();

        mSentSmsRepository.deleteAllSentSms()
                .whenComplete((unused, throwable) ->
                        event.postValue(new ConsumableEvent<>(null,
                                ObjUtils.unwrapCompletionException(throwable))));
        return event;
    }
}
