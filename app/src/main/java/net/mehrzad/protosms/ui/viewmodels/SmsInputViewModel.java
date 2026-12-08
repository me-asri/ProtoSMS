package net.mehrzad.protosms.ui.viewmodels;

import android.app.Application;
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
import net.mehrzad.protosms.sms.GsmSubmitPdu;
import net.mehrzad.protosms.data.entities.SentSms;
import net.mehrzad.protosms.services.ITelephonyController;
import net.mehrzad.protosms.sms.SmsSender;
import net.mehrzad.protosms.utils.ConsumableEvent;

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
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final MutableLiveData<ConsumableEvent<Integer>> mSendResult = new MutableLiveData<>();
    private boolean mSendInProgress;

    public SmsInputViewModel(@NonNull Application application, SavedStateHandle savedState) {
        super(application);
        mSavedState = savedState;
        mSmsSender = ((App) application).getAppContainer().getSmsSender();
    }

    public LiveData<ConsumableEvent<Integer>> getSendResult() {
        return mSendResult;
    }

    @MainThread
    public boolean canSendSms() {
        return !mSendInProgress && mSelectedSubDistinct.getValue() != null
                && mCurrentPdu.getValue() != null;
    }

    @MainThread
    public void sendSms(@NonNull ITelephonyController controller) {
        SubscriptionInfo subscription = mSelectedSubDistinct.getValue();
        GsmSubmitPdu pdu = mCurrentPdu.getValue();
        if (mSendInProgress || subscription == null || pdu == null) {
            return;
        }

        SentSms sms = new SentSms();
        sms.type = mSelectedSmsType;
        sms.pdu = pdu;
        sms.simSlotIndex = subscription.getSimSlotIndex();

        mSendInProgress = true;
        mSmsSender.sendSms(sms, subscription.getSubscriptionId(), controller)
                .whenComplete((error, failure) -> mMainHandler.post(() -> {
                    mSendInProgress = false;
                    Integer errorMessage = failure == null ? error
                            : Integer.valueOf(R.string.error_sms_entry_create_failed);
                    mSendResult.setValue(new ConsumableEvent<>(errorMessage, null));
                }));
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
