package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.text.Editable;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.databinding.ViewReplaceSmsInputBinding;
import net.mehrzad.protosms.sms.GsmSubmitPdu;
import net.mehrzad.protosms.ui.adapters.IntRangeAdapter;

import org.jetbrains.annotations.NotNull;

public class ReplaceSmsInputView extends SmsInputView {
    private final ViewReplaceSmsInputBinding mBinding;

    public ReplaceSmsInputView(Context context) {
        super(context);
        setOrientation(VERTICAL);

        mBinding = ViewReplaceSmsInputBinding.inflate(LayoutInflater.from(context), this);

        mBinding.smsAddrEdit.setListener(new SmsAddressEditView.Listener() {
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
        });
        mBinding.smsBodyEdit.setListener(s -> updatePdu());

        mBinding.smsReplaceIdxSpinner.setAdapter(new IntRangeAdapter(
                mBinding.smsReplaceIdxSpinner.getContext(), 1, 8));
        mBinding.smsReplaceIdxSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updatePdu();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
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

    public void setReplaceIndex(int index) {
        mBinding.smsReplaceIdxSpinner.setSelection(index - 1);
    }

    public void updatePdu() {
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
                    int index = (int) mBinding.smsReplaceIdxSpinner.getSelectedItem();
                    pdu = pdu.setMessageProtocol(
                            (byte) (GsmSubmitPdu.MESSAGE_PROTOCOL_REPLACE_SM_TYPE_1 + (index - 1)));
                }
            }
            mListener.onPduUpdated(pdu);
        }
    }
}
