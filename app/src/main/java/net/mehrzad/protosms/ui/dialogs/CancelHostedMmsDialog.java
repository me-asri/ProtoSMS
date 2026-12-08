package net.mehrzad.protosms.ui.dialogs;

import android.app.Dialog;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.ui.viewmodels.SmsInputViewModel;

public class CancelHostedMmsDialog extends DialogFragment {
    public static final String TAG = CancelHostedMmsDialog.class.getSimpleName();

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        SmsInputViewModel viewModel = new ViewModelProvider(requireActivity())
                .get(SmsInputViewModel.class);

        return new AlertDialog.Builder(requireContext())
                .setTitle(R.string.sms_mms_cancel_send_title)
                .setMessage(R.string.sms_mms_cancel_send_message)
                .setPositiveButton(R.string.sms_mms_cancel_send,
                        (dialog, which) -> viewModel.cancelHostedMmsUpload())
                .setNegativeButton(R.string.sms_mms_keep_sending, null)
                .create();
    }

    public static void show(FragmentActivity activity) {
        FragmentManager manager = activity.getSupportFragmentManager();
        if (!manager.isStateSaved() && manager.findFragmentByTag(TAG) == null) {
            new CancelHostedMmsDialog().showNow(manager, TAG);
        }
    }

    public static void dismissIfShown(FragmentActivity activity) {
        DialogFragment dialog = (DialogFragment) activity.getSupportFragmentManager()
                .findFragmentByTag(TAG);
        if (dialog != null) {
            dialog.dismissAllowingStateLoss();
        }
    }
}
