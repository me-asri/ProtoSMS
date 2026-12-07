package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.telephony.PhoneNumberUtils;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.databinding.ViewSmsAddressEditBinding;

import org.jetbrains.annotations.NotNull;

public class SmsAddressEditView extends LinearLayout {
    private ViewSmsAddressEditBinding mBinding;

    @Nullable
    private Listener mListener;

    public SmsAddressEditView(Context context) {
        super(context);
        init(context);
    }

    public SmsAddressEditView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SmsAddressEditView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    public void init(Context context) {
        setOrientation(VERTICAL);

        mBinding = ViewSmsAddressEditBinding.inflate(LayoutInflater.from(context),
                this);
        mBinding.addrEdit.addTextChangedListener(mAddrTextWatcher);
        mBinding.contactsBtn.setOnClickListener(mOnContactsBtnClick);
    }

    public void setListener(@Nullable Listener listener) {
        mListener = listener;
    }

    public void setAddress(CharSequence address) {
        mBinding.addrEdit.setText(address);
    }

    @NotNull
    public CharSequence getAddress() {
        return mBinding.addrEdit.getText();
    }

    public boolean isAddressValid() {
        return validateAddress(mBinding.addrEdit.getText());
    }

    private boolean validateAddress(Editable text) {
        if (TextUtils.isEmpty(text)) {
            mBinding.addrEdit.setError(null);
            return false;
        } else {
            if (!PhoneNumberUtils.isWellFormedSmsAddress(text.toString())) {
                mBinding.addrEdit.setError(
                        getContext().getString(R.string.error_invalid_address));
                return false;
            }

            mBinding.addrEdit.setError(null);
            return true;
        }
    }

    private final TextWatcher mAddrTextWatcher = new TextWatcher() {
        @Override
        public void afterTextChanged(Editable s) {
            boolean validity = validateAddress(s);
            if (mListener != null) {
                mListener.onAddressUpdated(s, validity);
            }
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {}
    };

    private final View.OnClickListener mOnContactsBtnClick = v -> {
        if (mListener != null) {
            mListener.onPickContact();
        }
    };

    public interface Listener {
        void onPickContact();

        void onAddressUpdated(@NotNull Editable address, boolean isValid);
    }
}
