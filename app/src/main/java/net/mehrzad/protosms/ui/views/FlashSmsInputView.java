package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.text.Editable;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.CompoundButton;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.core.GsmSubmitPdu;
import net.mehrzad.protosms.databinding.ViewFlashSmsInputBinding;

public class FlashSmsInputView extends SmsInputView {
    private ViewFlashSmsInputBinding mBinding;

    public FlashSmsInputView(Context context) {
        super(context);
        init(context);
    }

    public FlashSmsInputView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public FlashSmsInputView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setOrientation(VERTICAL);

        mBinding = ViewFlashSmsInputBinding.inflate(
                LayoutInflater.from(context), this);

        mBinding.smsAddrEdit.setListener(mAddrListener);
        mBinding.smsBodyEdit.setListener(mBodyListener);
        mBinding.smsDeliveryCheckbox.setOnCheckedChangeListener(mOnDeliveryChecked);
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
    public void applySharedDraft(@Nullable String address, @Nullable String body) {
        if (body != null) {
            mBinding.smsBodyEdit.setBody(body);
        }
        super.applySharedDraft(address, body);
    }

    private void updatePdu() {
        if (mListener != null) {
            GsmSubmitPdu pdu = null;

            if (mBinding.smsAddrEdit.isAddressValid()) {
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

    private final SmsBodyEditView.Listener mBodyListener = s -> updatePdu();

    private final CompoundButton.OnCheckedChangeListener mOnDeliveryChecked
            = (buttonView, isChecked) -> updatePdu();
}
