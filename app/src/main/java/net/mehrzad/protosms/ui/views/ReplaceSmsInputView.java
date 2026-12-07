package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.text.Editable;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.CompoundButton;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.core.GsmSubmitPdu;
import net.mehrzad.protosms.databinding.ViewReplaceSmsInputBinding;
import net.mehrzad.protosms.ui.adapters.IntRangeAdapter;

import org.jetbrains.annotations.NotNull;

public class ReplaceSmsInputView extends SmsInputView {
    private ViewReplaceSmsInputBinding mBinding;

    public ReplaceSmsInputView(Context context) {
        super(context);
        init(context);
    }

    public ReplaceSmsInputView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public ReplaceSmsInputView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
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

    public void init(Context context) {
        setOrientation(VERTICAL);

        mBinding = ViewReplaceSmsInputBinding.inflate(LayoutInflater.from(context), this);

        mBinding.smsAddrEdit.setListener(mAddrListener);
        mBinding.smsBodyEdit.setListener(mBodyListener);

        mBinding.smsReplaceIdxSpinner.setAdapter(new IntRangeAdapter(
                mBinding.smsReplaceIdxSpinner.getContext(), 1, 8));
        mBinding.smsReplaceIdxSpinner.setOnItemSelectedListener(mOnIndexSelected);

        mBinding.smsDeliveryCheckbox.setOnCheckedChangeListener(mOnDeliveryChecked);
    }

    public void updatePdu() {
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
                    int index = (int) mBinding.smsReplaceIdxSpinner.getSelectedItem();
                    pdu = pdu.setMessageProtocol(
                            (byte) (GsmSubmitPdu.MESSAGE_PROTOCOL_REPLACE_SM_TYPE_1 + (index - 1)));
                }
            }
            mListener.onPduUpdated(pdu);
        }
    }

    private final SmsBodyEditView.Listener mBodyListener = s -> updatePdu();

    private final SmsAddressEditView.Listener mAddrListener = new SmsAddressEditView.Listener() {
        @Override
        public void onPickContact() {
            if (mListener != null) {
                mListener.onPickContact();
            }
        }

        @Override
        public void onAddressUpdated(@NotNull Editable address, boolean isValid) {
            updatePdu();
        }
    };

    private final AdapterView.OnItemSelectedListener mOnIndexSelected
            = new AdapterView.OnItemSelectedListener() {
        @Override
        public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
            updatePdu();
        }

        @Override
        public void onNothingSelected(AdapterView<?> parent) {}
    };

    private final CompoundButton.OnCheckedChangeListener mOnDeliveryChecked
            = (buttonView, isChecked) -> updatePdu();
}
