package net.mehrzad.protosms.ui.views;

import android.content.Context;
import android.widget.CompoundButton;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.sms.GsmSubmitPdu;

public abstract class SmsInputView extends LinearLayout {
    @Nullable
    protected Listener mListener;

    public SmsInputView(Context context) {
        super(context);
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

    @Nullable
    public Boolean getRequestDeliveryStatus() {
        CompoundButton checkbox = findViewById(R.id.sms_delivery_checkbox);
        return checkbox == null ? null : checkbox.isChecked();
    }

    public void applySharedDraft(@Nullable String address, @Nullable String body,
                                 @Nullable Boolean requestDeliveryStatus) {
        if (address != null && getSmsAddress() != null) {
            setSmsAddress(address);
        }
        CompoundButton checkbox = findViewById(R.id.sms_delivery_checkbox);
        if (checkbox != null && requestDeliveryStatus != null) {
            checkbox.setChecked(requestDeliveryStatus);
            checkbox.jumpDrawablesToCurrentState();
        }
    }

    public interface Listener {
        void onPduUpdated(GsmSubmitPdu pdu);

        void onPickContact();
    }
}
