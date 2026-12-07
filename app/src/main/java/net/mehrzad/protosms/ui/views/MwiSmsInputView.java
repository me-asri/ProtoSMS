package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.text.Editable;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.core.GsmSubmitPdu;
import net.mehrzad.protosms.databinding.ViewMwiSmsInputBinding;

public class MwiSmsInputView extends SmsInputView {
    private final ViewMwiSmsInputBinding mBinding;

    public MwiSmsInputView(Context context) {
        this(context, null);
    }

    public MwiSmsInputView(Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public MwiSmsInputView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        setOrientation(VERTICAL);
        mBinding = ViewMwiSmsInputBinding.inflate(LayoutInflater.from(context), this);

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
        mBinding.smsMwiKindSpinner.setAdapter(ArrayAdapter.createFromResource(
                mBinding.smsMwiKindSpinner.getContext(), R.array.sms_mwi_kinds,
                androidx.appcompat.R.layout.support_simple_spinner_dropdown_item));
        mBinding.smsMwiKindSpinner.setOnItemSelectedListener(
                new AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(AdapterView<?> parent, View view,
                                               int position, long id) {
                        updatePdu();
                    }

                    @Override
                    public void onNothingSelected(AdapterView<?> parent) {
                        updatePdu();
                    }
                });
        mBinding.smsMwiActiveSwitch.setOnCheckedChangeListener((button, checked) -> {
            updateIndicatorDescription(checked);
            updatePdu();
        });
        updateIndicatorDescription(mBinding.smsMwiActiveSwitch.isChecked());
        mBinding.smsDeliveryCheckbox.setOnCheckedChangeListener((button, checked) -> updatePdu());
    }

    private void updateIndicatorDescription(boolean active) {
        mBinding.smsMwiActiveDescription.setText(active
                ? R.string.sms_mwi_active_description : R.string.sms_mwi_inactive_description);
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

    private void updatePdu() {
        if (mListener == null) {
            return;
        }
        GsmSubmitPdu pdu = null;
        if (mBinding.smsAddrEdit.isAddressValid()) {
            pdu = GsmSubmitPdu.getMwiSubmitPdu(
                    mBinding.smsAddrEdit.getAddress().toString(),
                    mBinding.smsMwiKindSpinner.getSelectedItemPosition(),
                    mBinding.smsMwiActiveSwitch.isChecked(),
                    mBinding.smsDeliveryCheckbox.isChecked());
        }
        mListener.onPduUpdated(pdu);
    }
}
