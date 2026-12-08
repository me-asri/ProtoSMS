package net.mehrzad.protosms.ui.activities;

import android.content.ComponentName;
import android.content.ServiceConnection;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.data.entities.SentSms;
import net.mehrzad.protosms.databinding.ActivityMainBinding;
import net.mehrzad.protosms.services.ITelephonyController;
import net.mehrzad.protosms.services.ITelephonyService;
import net.mehrzad.protosms.services.ITelephonyServiceCallback;
import net.mehrzad.protosms.services.TelephonyService;
import net.mehrzad.protosms.ui.adapters.ModuleStatusAdapter;
import net.mehrzad.protosms.ui.adapters.SentSmsAdapter;
import net.mehrzad.protosms.ui.dialogs.ClearHistoryDialog;
import net.mehrzad.protosms.ui.viewmodels.SentSmsViewModel;
import net.mehrzad.protosms.utils.UiUtils;

public class MainActivity extends AppCompatActivity {
    private static final String TAG = MainActivity.class.getSimpleName();

    private ITelephonyService mTelephonyService;
    private ModuleStatusAdapter mModuleStatusAdapter;

    private SentSmsViewModel mSentSmsViewModel;
    private boolean mHistoryAvailable = false;
    private ActivityMainBinding mBinding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        mBinding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(mBinding.getRoot());
        setSupportActionBar(mBinding.appbar.toolbar);

        UiUtils.applyToolbarInsets(mBinding.appbar.toolbar);
        UiUtils.applyContentInsets(mBinding.messageListContainer);

        mBinding.composeSmsFab.setOnClickListener(view -> ComposeActivity.start(this));

        mModuleStatusAdapter = new ModuleStatusAdapter(ITelephonyService.STATUS_UNAVAILABLE);
        updateModuleStatus(ITelephonyService.STATUS_UNAVAILABLE);
        SentSmsAdapter sentSmsAdapter = new SentSmsAdapter(sms -> ComposeActivity.start(this, sms));

        mBinding.content.setLayoutManager(new LinearLayoutManager(this));
        mBinding.content.setAdapter(new ConcatAdapter(mModuleStatusAdapter, sentSmsAdapter));

        mSentSmsViewModel = new ViewModelProvider(this).get(SentSmsViewModel.class);
        mSentSmsViewModel.getAllSentSms().observe(this, sms -> {
            mHistoryAvailable = !sms.isEmpty();
            sentSmsAdapter.submitList(sms);
            invalidateOptionsMenu();
        });

        attachHistorySwipeHandler(sentSmsAdapter);
        TelephonyService.bind(this, mServiceConnection);
    }

    private void attachHistorySwipeHandler(SentSmsAdapter adapter) {
        new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, 0) {
            @Override
            public int getSwipeDirs(@NonNull RecyclerView recyclerView,
                                    @NonNull RecyclerView.ViewHolder holder) {
                return holder.getBindingAdapter() == adapter
                        ? ItemTouchHelper.START | ItemTouchHelper.END : 0;
            }

            @Override
            public boolean onMove(@NonNull RecyclerView recyclerView,
                                  @NonNull RecyclerView.ViewHolder holder,
                                  @NonNull RecyclerView.ViewHolder target) {
                return false;
            }

            @Override
            public void onSwiped(@NonNull RecyclerView.ViewHolder holder, int direction) {
                int position = holder.getBindingAdapterPosition();
                if (position == RecyclerView.NO_POSITION || holder.getBindingAdapter() != adapter) {
                    return;
                }

                SentSms sms = adapter.getCurrentList().get(position);
                mSentSmsViewModel.deleteSentSms(sms).observe(MainActivity.this, event ->
                        event.consume((unused, throwable) -> {
                            if (throwable != null) {
                                int currentPosition = holder.getBindingAdapterPosition();
                                if (holder.getBindingAdapter() == adapter
                                        && currentPosition != RecyclerView.NO_POSITION
                                        && adapter.getCurrentList().get(currentPosition).id == sms.id) {
                                    clearView(mBinding.content, holder);
                                    adapter.notifyItemChanged(currentPosition);
                                }
                                Toast.makeText(MainActivity.this, R.string.error_delete_history_entry,
                                        Toast.LENGTH_SHORT).show();
                                Log.w(TAG, "Failed to delete SMS history entry", throwable);
                            }
                        }));
            }
        }).attachToRecyclerView(mBinding.content);
    }

    @Override
    protected void onDestroy() {
        if (mTelephonyService != null) {
            try {
                mTelephonyService.unregisterCallback(mTelephonyServiceCallback);
            } catch (RemoteException e) {
                Log.w(TAG, "onDestroy: failed to unregister telephony callback:", e);
            }
        }
        unbindService(mServiceConnection);

        super.onDestroy();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);

        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem clearHistoryItem = menu.findItem(R.id.action_clear_history);
        clearHistoryItem.setEnabled(mHistoryAvailable);

        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == R.id.action_clear_history) {
            ClearHistoryDialog.show(this);
            return true;
        } else if (itemId == R.id.action_about) {
            AboutActivity.start(this);
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void updateModuleStatus(int status) {
        boolean available = status == ITelephonyService.STATUS_READY;
        mBinding.composeSmsFab.setVisibility(available ? View.VISIBLE : View.GONE);
        mModuleStatusAdapter.setStatus(status);
    }

    private final ITelephonyServiceCallback.Stub mTelephonyServiceCallback
            = new ITelephonyServiceCallback.Stub() {
        @Override
        public void onModuleStatusChanged(int status, ITelephonyController controller) {
            runOnUiThread(() -> {
                if (isDestroyed()) {
                    return;
                }
                updateModuleStatus(status);
            });
        }
    };

    private final ServiceConnection mServiceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            Log.i(TAG, "onServiceConnected: connected to TelephonyService");
            mTelephonyService = ITelephonyService.Stub.asInterface(service);
            try {
                mTelephonyService.registerCallback(mTelephonyServiceCallback);
            } catch (RemoteException e) {
                Log.w(TAG, "onServiceConnected: failed to register telephony callback", e);
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.w(TAG, "onServiceDisconnected: disconnected from TelephonyService");
            mTelephonyService = null;

            updateModuleStatus(ITelephonyService.STATUS_UNAVAILABLE);
        }
    };
}