package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.sms.GsmSubmitPdu;
import net.mehrzad.protosms.sms.WapPushPdu;
import net.mehrzad.protosms.databinding.ViewWapPushInputBinding;

public class WapPushInputView extends SmsInputView {
    private final ViewWapPushInputBinding mBinding;

    public WapPushInputView(Context context) {
        super(context);
        setOrientation(VERTICAL);
        mBinding = ViewWapPushInputBinding.inflate(LayoutInflater.from(context), this);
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

        mBinding.wapKind.setAdapter(ArrayAdapter.createFromResource(
                mBinding.wapKind.getContext(), R.array.sms_wap_kinds,
                androidx.appcompat.R.layout.support_simple_spinner_dropdown_item));
        mBinding.wapKind.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updatePdu();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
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
        mBinding.wapUrl.addTextChangedListener(watcher);
        mBinding.wapText.addTextChangedListener(watcher);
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

    public void setPushFields(boolean serviceIndication, String url, String text) {
        mBinding.wapKind.setSelection(serviceIndication ? 0 : 1);
        mBinding.wapUrl.setText(url);
        mBinding.wapText.setText(text);
    }

    private void updatePdu() {
        int kind = mBinding.wapKind.getSelectedItemPosition();
        boolean isIndication = kind == 0;
        mBinding.wapIndication.setVisibility(isIndication ? VISIBLE : GONE);
        if (mListener == null) {
            return;
        }

        String url = mBinding.wapUrl.getText().toString().trim();
        boolean validUrl = WapPushPdu.isValidUrl(url);
        mBinding.wapUrl.setError(!url.isEmpty() && !validUrl
                ? getContext().getText(R.string.sms_wap_invalid_url) : null);
        boolean ready = kind != AdapterView.INVALID_POSITION && validUrl
                && mBinding.smsAddrEdit.isAddressValid();
        GsmSubmitPdu pdu = null;
        if (ready) {
            String recipient = mBinding.smsAddrEdit.getAddress().toString();
            boolean delivery = mBinding.smsDeliveryCheckbox.isChecked();
            pdu = isIndication
                    ? WapPushPdu.createServiceIndication(recipient, url,
                            mBinding.wapText.getText().toString(), delivery)
                    : WapPushPdu.createServiceLoading(recipient, url, delivery);
        }
        mBinding.wapPayloadError.setVisibility(ready && pdu == null ? VISIBLE : GONE);
        mListener.onPduUpdated(pdu);
    }
}
