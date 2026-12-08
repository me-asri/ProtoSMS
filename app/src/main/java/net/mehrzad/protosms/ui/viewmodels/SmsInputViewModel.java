package net.mehrzad.protosms.ui.viewmodels;

import android.app.Application;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.telephony.SubscriptionInfo;

import androidx.annotation.MainThread;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.Transformations;

import net.mehrzad.protosms.App;
import net.mehrzad.protosms.R;
import net.mehrzad.protosms.mms.hosting.HostedMmsNotification;
import net.mehrzad.protosms.sms.GsmSubmitPdu;
import net.mehrzad.protosms.data.entities.SentSms;
import net.mehrzad.protosms.services.ITelephonyController;
import net.mehrzad.protosms.sms.SmsSender;
import net.mehrzad.protosms.utils.ConsumableEvent;

import java.util.concurrent.Callable;
import java.util.concurrent.Executor;

public class SmsInputViewModel extends AndroidViewModel {
    private static final String DRAFT_ADDRESS = "draft_address";
    private static final String DRAFT_BODY = "draft_body";
    private static final String DRAFT_REQUEST_DELIVERY_STATUS = "draft_request_delivery_status";

    private final SavedStateHandle mSavedState;
    private @SentSms.SmsType int mSelectedSmsType = SentSms.SMS_TYPE_FLASH;
    private final MutableLiveData<SubscriptionInfo> mSelectedSub = new MutableLiveData<>();
    private final LiveData<SubscriptionInfo> mSelectedSubDistinct
            = Transformations.distinctUntilChanged(mSelectedSub);
    private final MutableLiveData<GsmSubmitPdu> mCurrentPdu = new MutableLiveData<>();

    private final SmsSender mSmsSender;
    private final Executor mNetworkExecutor;
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final MutableLiveData<ConsumableEvent<Integer>> mSendResult = new MutableLiveData<>();
    private boolean mSendInProgress;
    public enum HostedMmsState { IDLE, UPLOADING, SUBMITTING }

    private final MutableLiveData<HostedMmsState> mHostedMmsState =
            new MutableLiveData<>(HostedMmsState.IDLE);
    private CancellationSignal mHostedUpload;

    public LiveData<HostedMmsState> getHostedMmsState() {
        return mHostedMmsState;
    }

    public SmsInputViewModel(@NonNull Application application, SavedStateHandle savedState) {
        super(application);
        mSavedState = savedState;
        App app = (App) application;
        mSmsSender = app.getAppContainer().getSmsSender();
        mNetworkExecutor = app.getAppExecutors().netIo;
    }

    public LiveData<ConsumableEvent<Integer>> getSendResult() {
        return mSendResult;
    }

    @MainThread
    public boolean canSendSms() {
        return canStartSend() && mCurrentPdu.getValue() != null;
    }

    @MainThread
    public boolean canStartSend() {
        return !mSendInProgress && mSelectedSubDistinct.getValue() != null;
    }

    @MainThread
    public void sendSms(@NonNull ITelephonyController controller) {
        SubscriptionInfo subscription = mSelectedSubDistinct.getValue();
        GsmSubmitPdu pdu = mCurrentPdu.getValue();
        if (mSendInProgress || subscription == null || pdu == null) {
            return;
        }

        mSendInProgress = true;
        sendPreparedSms(controller, subscription, mSelectedSmsType, pdu, null);
    }

    @MainThread
    public void sendHostedMms(@NonNull ITelephonyController controller,
                              CancellationSignal upload,
                              Callable<HostedMmsNotification> prepareNotification) {
        SubscriptionInfo subscription = mSelectedSubDistinct.getValue();
        if (mSendInProgress || subscription == null) {
            return;
        }
        mSendInProgress = true;
        mHostedUpload = upload;
        mHostedMmsState.setValue(HostedMmsState.UPLOADING);
        mNetworkExecutor.execute(() -> {
            if (upload.isCanceled()) {
                return;
            }
            HostedMmsNotification notification;
            try {
                notification = prepareNotification.call();
            } catch (Exception e) {
                mMainHandler.post(() -> {
                    if (mHostedUpload == upload) {
                        finishSend(R.string.sms_mms_upload_failed);
                    }
                });
                return;
            }
            mMainHandler.post(() -> {
                if (mHostedUpload != upload) {
                    if (notification != null) {
                        mNetworkExecutor.execute(notification::deleteQuietly);
                    }
                    return;
                }
                if (notification == null) {
                    finishSend(R.string.sms_mms_notification_too_long);
                } else {
                    mHostedUpload = null;
                    mHostedMmsState.setValue(HostedMmsState.SUBMITTING);
                    sendPreparedSms(controller, subscription, SentSms.SMS_TYPE_MMS_NOTIFICATION,
                            notification.pdu, notification);
                }
            });
        });
    }

    @MainThread
    public void cancelHostedMmsUpload() {
        CancellationSignal upload = mHostedUpload;
        if (upload == null) {
            return;
        }

        mHostedUpload = null;
        upload.cancel();
        mSendInProgress = false;
        mHostedMmsState.setValue(HostedMmsState.IDLE);
    }

    @Override
    protected void onCleared() {
        cancelHostedMmsUpload();
        super.onCleared();
    }

    private void sendPreparedSms(ITelephonyController controller, SubscriptionInfo subscription,
                                 int type, GsmSubmitPdu pdu,
                                 @Nullable HostedMmsNotification hosted) {
        SentSms sms = new SentSms();
        sms.type = type;
        sms.pdu = pdu;
        sms.simSlotIndex = subscription.getSimSlotIndex();

        mSmsSender.sendSms(sms, subscription.getSubscriptionId(), controller)
                .whenComplete((error, failure) -> {
                    if (hosted != null && (error != null || failure != null)) {
                        mNetworkExecutor.execute(hosted::deleteQuietly);
                    }
                    mMainHandler.post(() -> finishSend(failure == null ? error
                            : Integer.valueOf(R.string.error_sms_entry_create_failed)));
                });
    }

    private void finishSend(@Nullable Integer error) {
        mSendInProgress = false;
        mHostedUpload = null;
        if (mHostedMmsState.getValue() != HostedMmsState.IDLE) {
            mHostedMmsState.setValue(HostedMmsState.IDLE);
        }
        mSendResult.setValue(new ConsumableEvent<>(error, null));
    }

    public void saveSharedDraft(CharSequence address, CharSequence body,
                                @Nullable Boolean requestDeliveryStatus) {
        if (address != null) {
            mSavedState.set(DRAFT_ADDRESS, address.toString());
        }
        if (body != null) {
            mSavedState.set(DRAFT_BODY, body.toString());
        }
        if (requestDeliveryStatus != null) {
            mSavedState.set(DRAFT_REQUEST_DELIVERY_STATUS, requestDeliveryStatus);
        }
    }

    public String getDraftAddress() {
        return mSavedState.get(DRAFT_ADDRESS);
    }

    public String getDraftBody() {
        return mSavedState.get(DRAFT_BODY);
    }

    @Nullable
    public Boolean getDraftRequestDeliveryStatus() {
        return mSavedState.get(DRAFT_REQUEST_DELIVERY_STATUS);
    }

    public void setSelectedSmsType(@SentSms.SmsType int type) {
        mSelectedSmsType = type;
        mCurrentPdu.setValue(null);
    }

    @SentSms.SmsType
    public int getSelectedSmsType() {
        return mSelectedSmsType;
    }

    public void setSelectedSubscription(SubscriptionInfo sub) {
        mSelectedSub.setValue(sub);
    }

    public LiveData<SubscriptionInfo> getSelectedSubscription() {
        return mSelectedSubDistinct;
    }

    public void setCurrentPdu(GsmSubmitPdu pdu) {
        mCurrentPdu.setValue(pdu);
    }

    public LiveData<GsmSubmitPdu> getCurrentPdu() {
        return mCurrentPdu;
    }
}
