package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.mehrzad.protosms.core.GsmSubmitPdu;
import net.mehrzad.protosms.databinding.ViewSmsBodyEditBinding;

import java.util.Locale;

public class SmsBodyEditView extends LinearLayout {
    @Nullable
    private Listener mListener;

    private ViewSmsBodyEditBinding mBinding;

    public SmsBodyEditView(Context context) {
        super(context);
        init(context);
    }

    public SmsBodyEditView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SmsBodyEditView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setOrientation(VERTICAL);
        mBinding = ViewSmsBodyEditBinding.inflate(LayoutInflater.from(context),
                this);

        mBinding.bodyEdit.addTextChangedListener(mBodyTextWatcher);
    }

    public void setListener(@Nullable Listener listener) {
        mListener = listener;
    }

    public void setBody(CharSequence body) {
        mBinding.bodyEdit.setText(body);
    }

    public CharSequence getBody() {
        return mBinding.bodyEdit.getText();
    }

    private final TextWatcher mBodyTextWatcher = new TextWatcher() {
        private String mLastValidText = "";
        int mLastChangeStart = 0;

        @Override
        public void afterTextChanged(Editable s) {
            int remaining = GsmSubmitPdu.getRemainingTextUnits(s);
            if (remaining >= 0) {
                mLastValidText = s.toString();
                if (mListener != null) {
                    mListener.onBodyChanged(s);
                }

                mBinding.bodyRemaining.setText(
                        String.format(Locale.getDefault(), "%d", remaining));
            } else {
                mBinding.bodyEdit.removeTextChangedListener(this);
                mBinding.bodyEdit.setText(mLastValidText);
                if (mLastChangeStart <= mLastValidText.length()) {
                    mBinding.bodyEdit.setSelection(mLastChangeStart);
                }
                mBinding.bodyEdit.addTextChangedListener(this);
            }
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
            mLastChangeStart = start;
        }
    };

    public interface Listener {
        void onBodyChanged(@NonNull CharSequence s);
    }
}
