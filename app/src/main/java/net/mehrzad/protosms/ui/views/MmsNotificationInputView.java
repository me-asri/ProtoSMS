package net.mehrzad.protosms.ui.views;

import android.annotation.SuppressLint;
import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.databinding.ViewMmsNotificationInputBinding;
import net.mehrzad.protosms.sms.GsmSubmitPdu;
import net.mehrzad.protosms.sms.MmsNotificationPdu;

public class MmsNotificationInputView extends SmsInputView {
    private final ViewMmsNotificationInputBinding mBinding;

    public MmsNotificationInputView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        mBinding = ViewMmsNotificationInputBinding.inflate(LayoutInflater.from(context), this);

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
        TextWatcher watcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable text) {
                updatePdu();
            }
        };
        mBinding.mmsExpirySeconds.addTextChangedListener(watcher);
        mBinding.mmsFrom.addTextChangedListener(watcher);
        mBinding.mmsSubject.addTextChangedListener(watcher);
        mBinding.mmsContentLocation.addTextChangedListener(watcher);
        mBinding.mmsMessageSize.addTextChangedListener(watcher);
        mBinding.smsDeliveryCheckbox.setOnCheckedChangeListener((button, checked) -> updatePdu());
    }

    @Override
    public void setListener(@Nullable Listener listener) {
        super.setListener(listener);
        updatePdu();
    }

    @Override
    public void setSmsAddress(CharSequence address) {
        mBinding.smsAddrEdit.setAddress(address);
    }

    @Override
    public CharSequence getSmsAddress() {
        return mBinding.smsAddrEdit.getAddress();
    }

    @SuppressLint("SetTextI18n")
    public void setNotificationFields(String from, String subject, String location, int size,
                                      int expirySeconds) {
        mBinding.mmsFrom.setText(from);
        mBinding.mmsSubject.setText(subject);
        mBinding.mmsContentLocation.setText(location);
        mBinding.mmsMessageSize.setText(Integer.toString(size));
        mBinding.mmsExpirySeconds.setText(Integer.toString(expirySeconds));
    }

    private void updatePdu() {
        if (mListener == null) {
            return;
        }
        String from = mBinding.mmsFrom.getText().toString().trim();
        boolean validFrom = MmsNotificationPdu.isValidFromAddress(from);
        mBinding.mmsFrom.setError(validFrom ? null
                : getContext().getText(R.string.sms_mms_invalid_from));
        String url = mBinding.mmsContentLocation.getText().toString().trim();
        String sizeText = mBinding.mmsMessageSize.getText().toString();
        boolean validUrl = MmsNotificationPdu.isValidContentLocation(url);
        int size = parseInteger(sizeText);

        mBinding.mmsMessageSize.setError(!sizeText.isEmpty() && size <= 0
                ? getContext().getText(R.string.sms_mms_invalid_message_size) : null);
        mBinding.mmsContentLocation.setError(!url.isEmpty() && !validUrl
                ? getContext().getText(R.string.sms_mms_invalid_content_location) : null);

        String expiryText = mBinding.mmsExpirySeconds.getText().toString().trim();
        int expirySeconds = parseInteger(expiryText);
        mBinding.mmsExpirySeconds.setError(!expiryText.isEmpty() && expirySeconds < 0
                ? getContext().getText(R.string.sms_mms_content_expiry_invalid) : null);

        boolean ready = validFrom && validUrl && size > 0 && expirySeconds >= 0
                && mBinding.smsAddrEdit.isAddressValid();
        GsmSubmitPdu pdu = null;
        if (ready) {
            pdu = MmsNotificationPdu.create(mBinding.smsAddrEdit.getAddress().toString(), from,
                    url, size, expirySeconds,
                    mBinding.mmsSubject.getText().toString().trim(),
                    mBinding.smsDeliveryCheckbox.isChecked());
        }
        mBinding.mmsNotificationError.setVisibility(ready && pdu == null ? View.VISIBLE : View.GONE);
        mListener.onPduUpdated(pdu);
    }

    private static int parseInteger(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
