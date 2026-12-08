package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.text.Editable;
import android.text.TextUtils;
import android.view.LayoutInflater;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.databinding.ViewFlashSmsInputBinding;
import net.mehrzad.protosms.sms.GsmSubmitPdu;

public class FlashSmsInputView extends SmsInputView {
    private final ViewFlashSmsInputBinding mBinding;

    public FlashSmsInputView(Context context) {
        super(context);
        setOrientation(VERTICAL);

        mBinding = ViewFlashSmsInputBinding.inflate(
                LayoutInflater.from(context), this);

        mBinding.smsAddrEdit.setListener(new SmsAddressEditView.Listener() {
            @Override
            public void onPickContact() {
                if (mListener != null) {
                    mListener.onPickContact();
                }
            }

            @Override
            public void onAddressUpdated(@Nullable Editable address, boolean isValid) {
                updatePdu();
            }
        });
        mBinding.smsBodyEdit.setListener(s -> updatePdu());
        mBinding.smsDeliveryCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> updatePdu());
    }

    @Override
    public void setSmsAddress(CharSequence address) {
        mBinding.smsAddrEdit.setAddress(address);
    }

    @Override
    public CharSequence getSmsAddress() {
        return mBinding.smsAddrEdit.getAddress();
    }

    @Override
    public CharSequence getSmsBody() {
        return mBinding.smsBodyEdit.getBody();
    }

    @Override
    public void applySharedDraft(@Nullable String address, @Nullable String body,
                                 @Nullable Boolean requestDeliveryStatus) {
        if (body != null) {
            mBinding.smsBodyEdit.setBody(body);
        }
        super.applySharedDraft(address, body, requestDeliveryStatus);
    }

    private void updatePdu() {
        if (mListener != null) {
            GsmSubmitPdu pdu = null;

            if (mBinding.smsAddrEdit.isAddressValid() && !TextUtils.isEmpty(getSmsBody())) {
                pdu = GsmSubmitPdu.getSubmitPdu(
                        null,
                        mBinding.smsAddrEdit.getAddress().toString(),
                        mBinding.smsBodyEdit.getBody().toString(),
                        mBinding.smsDeliveryCheckbox.isChecked()
                );
                if (pdu != null) {
                    pdu = pdu.setMessageClass(GsmSubmitPdu.MESSAGE_CLASS_0);
                }
            }
            mListener.onPduUpdated(pdu);
        }
    }

}
