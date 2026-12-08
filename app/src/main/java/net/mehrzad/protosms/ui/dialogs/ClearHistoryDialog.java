package net.mehrzad.protosms.ui.dialogs;

import android.app.Dialog;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModelProvider;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.ui.viewmodels.SentSmsViewModel;

public class ClearHistoryDialog extends DialogFragment {
    public static final String TAG = ClearHistoryDialog.class.getSimpleName();

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        FragmentActivity activity = requireActivity();

        SentSmsViewModel sentSmsViewModel = new ViewModelProvider(activity)
                .get(SentSmsViewModel.class);


        return new AlertDialog.Builder(requireContext())
                .setTitle(R.string.title_clear_history)
                .setMessage(R.string.msg_ask_clear_history)
                .setPositiveButton(R.string.dialog_yes, (dialog, which) ->
                        sentSmsViewModel.deleteAllSentSms().observe(activity, ev ->
                                ev.consume(((unused, exc) -> {
                                    if (exc != null) {
                                        Log.w(TAG, "Failed to clear history", exc);
                                        Toast.makeText(activity,
                                                R.string.msg_history_clear_fail,
                                                Toast.LENGTH_SHORT).show();
                                    } else {
                                        Toast.makeText(activity,
                                                R.string.msg_history_clear,
                                                Toast.LENGTH_SHORT).show();
                                    }
                                })))
                )
                .setNegativeButton(R.string.dialog_no, null)
                .create();
    }

    public static void show(FragmentActivity activity) {
        ClearHistoryDialog dialog = new ClearHistoryDialog();
        dialog.show(activity.getSupportFragmentManager(), ClearHistoryDialog.TAG);
    }
}
