package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.text.Editable;
import android.view.LayoutInflater;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.databinding.ViewPingSmsInputBinding;
import net.mehrzad.protosms.sms.GsmSubmitPdu;

public class PingSmsInputView extends SmsInputView {
    private final ViewPingSmsInputBinding mBinding;

    public PingSmsInputView(Context context) {
        super(context);
        setOrientation(VERTICAL);

        mBinding = ViewPingSmsInputBinding.inflate(LayoutInflater.from(context), this);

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

    private void updatePdu() {
        if (mListener != null) {
            GsmSubmitPdu pdu = null;

            if (mBinding.smsAddrEdit.isAddressValid()) {
                pdu = GsmSubmitPdu.getSubmitPdu(
                        null,
                        mBinding.smsAddrEdit.getAddress().toString(),
                        (short) 0,
                        new byte[0],
                        mBinding.smsDeliveryCheckbox.isChecked()
                );
                if (pdu != null) {
                    pdu = pdu.setMessageProtocol(GsmSubmitPdu.MESSAGE_PROTOCOL_SM_TYPE_0);
                }
            }
            mListener.onPduUpdated(pdu);
        }
    }
}
