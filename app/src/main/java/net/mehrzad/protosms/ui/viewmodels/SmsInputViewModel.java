package net.mehrzad.protosms.ui.viewmodels;

import android.telephony.SubscriptionInfo;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.SavedStateHandle;
import androidx.lifecycle.Transformations;
import androidx.lifecycle.ViewModel;

import net.mehrzad.protosms.core.GsmSubmitPdu;
import net.mehrzad.protosms.data.entities.SentSms;

public class SmsInputViewModel extends ViewModel {
    private static final String DRAFT_ADDRESS = "draft_address";
    private static final String DRAFT_BODY = "draft_body";

    private final SavedStateHandle mSavedState;
    private @SentSms.SmsType int mSelectedSmsType = SentSms.SMS_TYPE_FLASH;
    private final MutableLiveData<SubscriptionInfo> mSelectedSub = new MutableLiveData<>();
    private final LiveData<SubscriptionInfo> mSelectedSubDistinct
            = Transformations.distinctUntilChanged(mSelectedSub);
    private final MutableLiveData<GsmSubmitPdu> mCurrentPdu = new MutableLiveData<>();

    public SmsInputViewModel(SavedStateHandle savedState) {
        mSavedState = savedState;
    }

    public void saveSharedDraft(CharSequence address, CharSequence body) {
        if (address != null) {
            mSavedState.set(DRAFT_ADDRESS, address.toString());
        }
        if (body != null) {
            mSavedState.set(DRAFT_BODY, body.toString());
        }
    }

    public String getDraftAddress() {
        return mSavedState.get(DRAFT_ADDRESS);
    }

    public String getDraftBody() {
        return mSavedState.get(DRAFT_BODY);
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
