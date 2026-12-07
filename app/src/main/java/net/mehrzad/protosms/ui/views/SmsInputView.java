package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.util.AttributeSet;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.core.GsmSubmitPdu;

public abstract class SmsInputView extends LinearLayout {
    @Nullable
    protected Listener mListener;

    public SmsInputView(Context context) {
        super(context);
    }

    public SmsInputView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public SmsInputView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public void setListener(@Nullable Listener listener) {
        mListener = listener;
    }

    public abstract void setSmsAddress(CharSequence address);

    @Nullable
    public CharSequence getSmsAddress() {
        return null;
    }

    @Nullable
    public CharSequence getSmsBody() {
        return null;
    }

    public void applySharedDraft(@Nullable String address, @Nullable String body) {
        if (address != null && getSmsAddress() != null) {
            setSmsAddress(address);
        }
    }

    public interface Listener {
        void onPduUpdated(GsmSubmitPdu pdu);

        void onPickContact();
    }
}
