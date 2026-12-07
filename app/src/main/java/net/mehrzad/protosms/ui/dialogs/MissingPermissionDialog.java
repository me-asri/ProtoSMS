package net.mehrzad.protosms.ui.dialogs;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.FragmentActivity;

import net.mehrzad.protosms.BuildConfig;
import net.mehrzad.protosms.R;

public class MissingPermissionDialog extends DialogFragment {
    public static final String TAG = MissingPermissionDialog.class.getSimpleName();
    public static final String ARG_PERMISSION = "permission";
    public static final String ARG_REQUEST = "request";
    public static final String ARG_REQUEST_CODE = "request_code";

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Bundle args = requireArguments();
        String perm = args.getString(ARG_PERMISSION);
        if (perm == null) {
            throw new IllegalStateException("No permission specified");
        }
        boolean request = args.getBoolean(ARG_REQUEST, false);
        int requestCode = args.getInt(ARG_REQUEST_CODE, -1);

        setCancelable(false);

        return new AlertDialog.Builder(requireContext())
                .setTitle(R.string.title_missing_perm)
                .setMessage(getString(R.string.msg_grant_perm, getPermissionName(perm)))
                .setPositiveButton("OK", (dialog, which) -> {
                    FragmentActivity activity = requireActivity();
                    if (request && requestCode >= 0) {
                        activity.requestPermissions(new String[]{perm}, requestCode);
                    } else {
                        openAppSettings();
                        activity.finish();
                    }
                })
                .create();
    }

    private CharSequence getPermissionName(String permission) {
        PackageManager pm = requireContext().getPackageManager();
        try {
            PermissionInfo permInfo = pm.getPermissionInfo(permission, 0);
            return permInfo.loadLabel(pm);
        } catch (PackageManager.NameNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private void openAppSettings() {
        Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        intent.setData(Uri.fromParts("package", BuildConfig.APPLICATION_ID, null));
        startActivity(intent);
    }

    public static MissingPermissionDialog newInstance(String permission, boolean request,
                                                      int requestCode) {
        Bundle args = new Bundle();
        args.putString(ARG_PERMISSION, permission);
        args.putBoolean(ARG_REQUEST, request);
        args.putInt(ARG_REQUEST_CODE, requestCode);

        MissingPermissionDialog fragment = new MissingPermissionDialog();
        fragment.setArguments(args);
        return fragment;
    }
}
