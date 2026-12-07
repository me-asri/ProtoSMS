package net.mehrzad.protosms.ui.adapters;

import android.content.Context;
import android.telephony.SubscriptionInfo;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.BaseAdapter;
import android.widget.TextView;

import androidx.annotation.Nullable;

import net.mehrzad.protosms.R;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

public class SimSlotAdapter extends BaseAdapter {
    private final Context mContext;
    private final LayoutInflater mInflater;
    private List<SubscriptionInfo> mItems = Collections.emptyList();

    public SimSlotAdapter(Context context) {
        mContext = context;
        mInflater = LayoutInflater.from(context);
    }

    public synchronized void setItems(@Nullable Collection<? extends SubscriptionInfo> items) {
        if (items == null || items.isEmpty()) {
            mItems = Collections.emptyList();
        } else {
            mItems = List.copyOf(items);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return mItems.size() + 1;
    }

    public int getSelectionForSlot(int slotIndex) {
        if (mItems.size() == 1) {
            return 1;
        }
        for (int i = 0; i < mItems.size(); i++) {
            if (slotIndex >= 0 && mItems.get(i).getSimSlotIndex() == slotIndex) {
                return i + 1;
            }
        }
        return 0;
    }

    @Nullable
    @Override
    public SubscriptionInfo getItem(int position) {
        int index = position - 1;
        return index >= 0 && index < mItems.size() ? mItems.get(index) : null;
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        TextView view;
        if (convertView != null) {
            view = (TextView) convertView;
        } else {
            view = (TextView) mInflater.inflate(
                    androidx.appcompat.R.layout.support_simple_spinner_dropdown_item,
                    parent, false);
        }

        SubscriptionInfo subInfo = getItem(position);
        if (subInfo == null) {
            // Placeholder
            view.setText(mItems.isEmpty() ? R.string.sim_slot_none : R.string.sim_slot_choose);
            view.setEnabled(false);
        } else {
            view.setText(mContext.getString(R.string.sim_slot_title,
                    subInfo.getSimSlotIndex() + 1, subInfo.getDisplayName()));
            view.setEnabled(true);
        }
        return view;
    }

    @Override
    public View getDropDownView(int position, View convertView, ViewGroup parent) {
        if (position == 0 && !mItems.isEmpty()) {
            // The placeholder is only for the closed spinner when no slot is selected.
            View placeholder = new View(parent.getContext());
            placeholder.setLayoutParams(new AbsListView.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0));
            placeholder.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            return placeholder;
        }
        return getView(position, convertView instanceof TextView ? convertView : null, parent);
    }

    @Override
    public boolean areAllItemsEnabled() {
        return false;
    }

    @Override
    public boolean isEnabled(int position) {
        return getItem(position) != null;
    }
}
