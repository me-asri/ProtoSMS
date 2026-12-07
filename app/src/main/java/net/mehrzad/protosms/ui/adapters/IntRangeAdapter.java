package net.mehrzad.protosms.ui.adapters;

import android.content.Context;
import android.widget.ArrayAdapter;

import androidx.annotation.NonNull;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class IntRangeAdapter extends ArrayAdapter<Integer> {
    public IntRangeAdapter(@NonNull Context context, int start, int end) {
        super(context, androidx.appcompat.R.layout.support_simple_spinner_dropdown_item,
                IntStream.range(start, end).boxed().collect(Collectors.toList()));
    }
}
