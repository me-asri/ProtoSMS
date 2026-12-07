package net.mehrzad.protosms.ui.activities;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;

import net.mehrzad.protosms.BuildConfig;
import net.mehrzad.protosms.R;
import net.mehrzad.protosms.databinding.ActivityAboutBinding;
import net.mehrzad.protosms.utils.UiUtils;

import java.util.Objects;

public class AboutActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        ActivityAboutBinding binding = ActivityAboutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.appbar.toolbar);
        Objects.requireNonNull(getSupportActionBar()).setDisplayHomeAsUpEnabled(true);

        UiUtils.applyToolbarInsets(binding.appbar.toolbar);
        UiUtils.applyContentInsets(binding.content);
        binding.appVersion.setText(getString(R.string.about_version, BuildConfig.VERSION_NAME));
        binding.deviceCodename.setText(getString(R.string.about_device, Build.DEVICE));
        binding.androidVersion.setText(getString(R.string.about_android_version, Build.VERSION.RELEASE));
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    public static void start(Context context) {
        context.startActivity(new Intent(context, AboutActivity.class));
    }
}
