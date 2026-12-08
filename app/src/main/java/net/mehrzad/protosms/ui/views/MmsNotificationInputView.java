package net.mehrzad.protosms.ui.views;

import android.annotation.SuppressLint;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Parcelable;
import android.text.Editable;
import android.text.format.DateFormat;
import android.text.TextWatcher;
import android.util.SparseArray;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;

import androidx.annotation.Nullable;
import androidx.core.os.BundleCompat;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.databinding.ViewMmsNotificationInputBinding;
import net.mehrzad.protosms.mms.hosting.HostedMmsNotification;
import net.mehrzad.protosms.mms.hosting.TempMdHostingProvider;
import net.mehrzad.protosms.sms.GsmSubmitPdu;
import net.mehrzad.protosms.sms.MmsNotificationPdu;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.concurrent.Callable;

public class MmsNotificationInputView extends SmsInputView {
    private static final int EXPIRY_AFTER = 0;
    private static final int EXPIRY_AT = 1;
    private static final String STATE_SUPER = "super";
    private static final String STATE_EXPIRY_MODE = "expiry_mode";
    private static final String STATE_EXPIRY_SECONDS = "absolute_expiry_seconds";

    private final ViewMmsNotificationInputBinding mBinding;
    @Nullable private Instant mExpiresAt;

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
        mBinding.mmsBody.addTextChangedListener(watcher);
        mBinding.mmsContentMode.setOnCheckedChangeListener((group, id) -> {
            boolean hosted = usesHostedContent();
            mBinding.mmsManualFields.setVisibility(hosted ? View.GONE : View.VISIBLE);
            mBinding.mmsHostedFields.setVisibility(hosted ? View.VISIBLE : View.GONE);
            updatePdu();
        });
        mBinding.mmsExpiryMode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateExpiryMode(position);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
        mBinding.mmsExpirySeconds.addTextChangedListener(watcher);
        mBinding.mmsExpiryTimestamp.setKeyListener(null);
        mBinding.mmsExpiryTimestamp.setShowSoftInputOnFocus(false);
        mBinding.mmsExpiryTimestamp.setLongClickable(false);
        mBinding.mmsExpiryTimestamp.setFocusable(true);
        mBinding.mmsExpiryTimestamp.setOnClickListener(view -> pickExpiry());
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
    public void setNotificationFields(MmsNotificationPdu.Fields fields) {
        mBinding.mmsFrom.setText(fields.from);
        mBinding.mmsSubject.setText(fields.subject);
        mBinding.mmsContentLocation.setText(fields.location);
        mBinding.mmsMessageSize.setText(Integer.toString(fields.size));
        if (fields.expiresAt == null) {
            setExpiryMode(EXPIRY_AFTER);
            mBinding.mmsExpirySeconds.setText(Integer.toString(fields.expirySeconds));
        } else {
            setExpiryMode(EXPIRY_AT);
            setAbsoluteExpiry(fields.expiresAt);
        }
    }

    private void setExpiryMode(int mode) {
        mBinding.mmsExpiryMode.setSelection(mode);
        updateExpiryMode(mode);
    }

    private void updateExpiryMode(int mode) {
        boolean absolute = mode == EXPIRY_AT;
        mBinding.mmsExpirySeconds.setVisibility(absolute ? View.GONE : View.VISIBLE);
        mBinding.mmsExpiryTimestamp.setVisibility(absolute ? View.VISIBLE : View.GONE);
        updatePdu();
    }

    @Override
    protected Parcelable onSaveInstanceState() {
        Bundle state = new Bundle();
        state.putParcelable(STATE_SUPER, super.onSaveInstanceState());
        state.putInt(STATE_EXPIRY_MODE, mBinding.mmsExpiryMode.getSelectedItemPosition());
        if (mExpiresAt != null) {
            state.putLong(STATE_EXPIRY_SECONDS, mExpiresAt.getEpochSecond());
        }
        return state;
    }

    @Override
    protected void onRestoreInstanceState(Parcelable state) {
        if (state instanceof Bundle) {
            Bundle saved = (Bundle) state;
            super.onRestoreInstanceState(BundleCompat.getParcelable(
                    saved, STATE_SUPER, Parcelable.class));
            setExpiryMode(saved.getInt(STATE_EXPIRY_MODE, EXPIRY_AFTER));
            if (saved.containsKey(STATE_EXPIRY_SECONDS)) {
                setAbsoluteExpiry(Instant.ofEpochSecond(saved.getLong(STATE_EXPIRY_SECONDS)));
            }
        } else {
            super.onRestoreInstanceState(state);
        }
    }

    @Override
    protected void dispatchRestoreInstanceState(SparseArray<Parcelable> container) {
        super.dispatchRestoreInstanceState(container);
        mBinding.mmsModeManual.jumpDrawablesToCurrentState();
        mBinding.mmsModeHosted.jumpDrawablesToCurrentState();
    }

    private void pickExpiry() {
        Context context = getContext();
        ZoneId zone = ZoneId.systemDefault();
        ZonedDateTime initial = (mExpiresAt == null ? Instant.now() : mExpiresAt).atZone(zone);
        DatePickerDialog datePicker = new DatePickerDialog(context, (picker, year, month, day) ->
                new TimePickerDialog(context, (timePicker, hour, minute) -> {
                    Instant selected = LocalDateTime.of(year, month + 1, day, hour, minute)
                            .atZone(zone).toInstant();
                    setAbsoluteExpiry(selected.isBefore(Instant.EPOCH) ? Instant.EPOCH : selected);
                }, initial.getHour(), initial.getMinute(), DateFormat.is24HourFormat(context))
                        .show(), initial.getYear(), initial.getMonthValue() - 1,
                initial.getDayOfMonth());
        datePicker.getDatePicker().setMinDate(0);
        datePicker.show();
    }

    private void setAbsoluteExpiry(Instant expiresAt) {
        mExpiresAt = expiresAt;
        mBinding.mmsExpiryTimestamp.setText(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
                .withZone(ZoneId.systemDefault()).format(expiresAt));
        updatePdu();
    }

    public boolean usesHostedContent() {
        return mBinding.mmsContentMode.getCheckedRadioButtonId() == R.id.mms_mode_hosted;
    }

    public boolean canSendHostedContent() {
        return mBinding.smsAddrEdit.isAddressValid()
                && MmsNotificationPdu.isValidFromAddress(mBinding.mmsFrom.getText().toString().trim())
                && !mBinding.mmsBody.getText().toString().trim().isEmpty();
    }

    public Callable<HostedMmsNotification> prepareHostedNotification(CancellationSignal upload) {
        String recipient = mBinding.smsAddrEdit.getAddress().toString();
        String from = mBinding.mmsFrom.getText().toString().trim();
        String subject = mBinding.mmsSubject.getText().toString().trim();
        String body = mBinding.mmsBody.getText().toString();
        boolean requestDelivery = mBinding.smsDeliveryCheckbox.isChecked();
        return () -> HostedMmsNotification.prepare(new TempMdHostingProvider(upload), recipient, from,
                subject, body, requestDelivery);
    }

    private void updatePdu() {
        if (mListener == null) {
            return;
        }
        String from = mBinding.mmsFrom.getText().toString().trim();
        boolean validFrom = MmsNotificationPdu.isValidFromAddress(from);
        mBinding.mmsFrom.setError(validFrom ? null
                : getContext().getText(R.string.sms_mms_invalid_from));
        if (usesHostedContent()) {
            mBinding.mmsNotificationError.setVisibility(View.GONE);
            mListener.onPduUpdated(null);
            return;
        }
        String url = mBinding.mmsContentLocation.getText().toString().trim();
        String sizeText = mBinding.mmsMessageSize.getText().toString();
        boolean validUrl = MmsNotificationPdu.isValidContentLocation(url);
        int size = parseInteger(sizeText);

        mBinding.mmsMessageSize.setError(!sizeText.isEmpty() && size <= 0
                ? getContext().getText(R.string.sms_mms_invalid_message_size) : null);
        mBinding.mmsContentLocation.setError(!url.isEmpty() && !validUrl
                ? getContext().getText(R.string.sms_mms_invalid_content_location) : null);

        boolean absolute = mBinding.mmsExpiryMode.getSelectedItemPosition() == EXPIRY_AT;
        String expiryText = mBinding.mmsExpirySeconds.getText().toString().trim();
        int expirySeconds = parseInteger(expiryText);
        Instant expiresAt = absolute ? mExpiresAt : null;
        boolean validExpiry = absolute ? expiresAt != null : expirySeconds >= 0;
        mBinding.mmsExpirySeconds.setError(expiryText.isEmpty() || expirySeconds >= 0 ? null
                : getContext().getText(R.string.sms_mms_content_expiry_invalid));

        boolean ready = validFrom && validUrl && size > 0 && validExpiry
                && mBinding.smsAddrEdit.isAddressValid();
        GsmSubmitPdu pdu = null;
        if (ready) {
            String recipient = mBinding.smsAddrEdit.getAddress().toString();
            String subject = mBinding.mmsSubject.getText().toString().trim();
            boolean requestDelivery = mBinding.smsDeliveryCheckbox.isChecked();
            pdu = expiresAt == null
                    ? MmsNotificationPdu.create(recipient, from, url, size, expirySeconds,
                            subject, requestDelivery)
                    : MmsNotificationPdu.createWithAbsoluteExpiry(recipient, from, url, size,
                            expiresAt, subject, requestDelivery);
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
