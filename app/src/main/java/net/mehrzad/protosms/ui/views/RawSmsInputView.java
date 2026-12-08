package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.LayoutInflater;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.databinding.ViewRawSmsInputBinding;
import net.mehrzad.protosms.sms.GsmSubmitPdu;

public class RawSmsInputView extends SmsInputView {
    private final ViewRawSmsInputBinding mBinding;

    public RawSmsInputView(Context context) {
        super(context);
        setOrientation(VERTICAL);

        mBinding = ViewRawSmsInputBinding.inflate(LayoutInflater.from(context),
                this);
        mBinding.smsPduEdit.addTextChangedListener(new TextWatcher() {
            @Override
            public void afterTextChanged(Editable s) {
                GsmSubmitPdu pdu = null;
                mBinding.smsPduEdit.setError(null);
                if (!TextUtils.isEmpty(s)) {
                    try {
                        pdu = GsmSubmitPdu.fromRawHexString(s.toString());
                    } catch (IllegalArgumentException e) {
                        mBinding.smsPduEdit.setError(
                                getContext().getString(R.string.error_invalid_sms_submit_pdu));
                    }
                }
                if (mListener != null) {
                    mListener.onPduUpdated(pdu);
                }
            }

            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}
        });
    }

    public void setPdu(GsmSubmitPdu pdu) {
        mBinding.smsPduEdit.setText(pdu.toHexString());
    }

    @Override
    public void setSmsAddress(CharSequence address) {
        throw new UnsupportedOperationException();
    }
}
