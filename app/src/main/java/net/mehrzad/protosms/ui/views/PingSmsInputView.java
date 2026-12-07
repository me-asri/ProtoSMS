package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.text.Editable;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.CompoundButton;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.core.GsmSubmitPdu;
import net.mehrzad.protosms.databinding.ViewPingSmsInputBinding;

public class PingSmsInputView extends SmsInputView {
    private ViewPingSmsInputBinding mBinding;

    public PingSmsInputView(Context context) {
        super(context);
        init(context);
    }

    public PingSmsInputView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public PingSmsInputView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    @Override
    public void setSmsAddress(CharSequence address) {
        mBinding.smsAddrEdit.setAddress(address);
    }

    @Override
    public CharSequence getSmsAddress() {
        return mBinding.smsAddrEdit.getAddress();
    }

    public void init(Context context) {
        setOrientation(VERTICAL);

        mBinding = ViewPingSmsInputBinding.inflate(LayoutInflater.from(context), this);

        mBinding.smsAddrEdit.setListener(mAddrListener);
        mBinding.smsDeliveryCheckbox.setOnCheckedChangeListener(mOnDeliveryChecked);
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

    private final SmsAddressEditView.Listener mAddrListener = new SmsAddressEditView.Listener() {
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
    };

    private final CompoundButton.OnCheckedChangeListener mOnDeliveryChecked
            = (buttonView, isChecked) -> updatePdu();
}
