package net.mehrzad.protosms.ui.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.databinding.ItemModuleStatusBinding;
import net.mehrzad.protosms.services.ITelephonyService;
import net.mehrzad.protosms.utils.UiUtils;

public class ModuleStatusAdapter extends RecyclerView.Adapter<ModuleStatusAdapter.ViewHolder> {
    private int mCurrentStatus;

    public ModuleStatusAdapter(int initialStatus) {
        mCurrentStatus = initialStatus;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemModuleStatusBinding binding = ItemModuleStatusBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(mCurrentStatus);
    }

    @Override
    public int getItemCount() {
        return 1;
    }

    public void setStatus(int status) {
        if (mCurrentStatus != status) {
            mCurrentStatus = status;
            notifyItemChanged(0);
        }
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemModuleStatusBinding mBinding;

        public ViewHolder(@NonNull ItemModuleStatusBinding binding) {
            super(binding.getRoot());

            mBinding = binding;
        }

        public void bind(int status) {
            int moduleStatusCardColor;
            int moduleStatusTextResId;
            int moduleStatusIconId;
            int serviceStatusTextResId;

            if (status == ITelephonyService.STATUS_READY) {
                moduleStatusCardColor = UiUtils.getThemeResColor(itemView.getContext(),
                        androidx.appcompat.R.attr.colorPrimary);
                moduleStatusIconId = R.drawable.ic_check_circle;
                moduleStatusTextResId = R.string.module_status_activated;
                serviceStatusTextResId = R.string.service_status_running;
            } else if (status == ITelephonyService.STATUS_WAITING_FOR_DISPATCHER) {
                moduleStatusCardColor = UiUtils.getThemeResColor(itemView.getContext(),
                        androidx.appcompat.R.attr.colorPrimary);
                moduleStatusIconId = R.drawable.ic_later;
                moduleStatusTextResId = R.string.module_status_waiting;
                serviceStatusTextResId = R.string.service_status_waiting_for_dispatcher;
            } else {
                moduleStatusCardColor = UiUtils.getThemeResColor(itemView.getContext(),
                        androidx.appcompat.R.attr.colorError);
                moduleStatusIconId = R.drawable.ic_error_outline;
                if (status == ITelephonyService.STATUS_REFLECTION_FAILED) {
                    moduleStatusTextResId = R.string.module_status_reflection_failed;
                    serviceStatusTextResId = R.string.service_status_reflection_failed;
                } else {
                    moduleStatusTextResId = R.string.module_status_inactive;
                    serviceStatusTextResId = R.string.service_status_not_running;
                }
            }

            mBinding.moduleStatusCard.setCardBackgroundColor(moduleStatusCardColor);
            mBinding.moduleStatusIcon.setImageResource(moduleStatusIconId);
            mBinding.moduleStatusText.setText(moduleStatusTextResId);
            mBinding.serviceStatusText.setText(serviceStatusTextResId);
        }
    }
}
