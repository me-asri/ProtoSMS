package net.mehrzad.protosms.ui.adapters;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.mehrzad.protosms.data.entities.SentSms;

import java.util.List;

public class SmsTypeAdapter extends ArrayAdapter<Integer> {
    private static final List<Integer> SMS_TYPES = List.of(SentSms.SMS_TYPE_FLASH,
            SentSms.SMS_TYPE_REPLACE, SentSms.SMS_TYPE_PING, SentSms.SMS_TYPE_MWI,
            SentSms.SMS_TYPE_MMS_NOTIFICATION, SentSms.SMS_TYPE_WAP_PUSH, SentSms.SMS_TYPE_RAW);

    public SmsTypeAdapter(@NonNull Context context) {
        super(context, androidx.appcompat.R.layout.support_simple_spinner_dropdown_item,
                SMS_TYPES);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        Integer item = getItem(position);
        assert item != null;

        TextView v = (TextView) super.getView(position, convertView, parent);
        v.setText(SentSms.getSmsTypeLabel(getContext(), item));
        return v;
    }

    @Override
    public View getDropDownView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        Integer item = getItem(position);
        assert item != null;

        TextView v = (TextView) super.getDropDownView(position, convertView, parent);
        v.setText(SentSms.getSmsTypeLabel(getContext(), item));
        return v;
    }
}
