package net.mehrzad.protosms.ui.activities;

import android.Manifest;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.IBinder;
import android.os.Parcelable;
import android.os.RemoteException;
import android.provider.ContactsContract;
import android.telephony.SmsMessage;
import android.telephony.SubscriptionInfo;
import android.telephony.SubscriptionManager;
import android.util.Log;
import android.util.SparseArray;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresPermission;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.IntentCompat;
import androidx.core.os.BundleCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import net.mehrzad.protosms.R;
import net.mehrzad.protosms.data.entities.SentSms;
import net.mehrzad.protosms.databinding.ActivityComposeBinding;
import net.mehrzad.protosms.services.ITelephonyController;
import net.mehrzad.protosms.services.ITelephonyService;
import net.mehrzad.protosms.services.ITelephonyServiceCallback;
import net.mehrzad.protosms.services.TelephonyService;
import net.mehrzad.protosms.sms.GsmSubmitPdu;
import net.mehrzad.protosms.sms.MmsNotificationPdu;
import net.mehrzad.protosms.sms.WapPushPdu;
import net.mehrzad.protosms.ui.adapters.SimSlotAdapter;
import net.mehrzad.protosms.ui.adapters.SmsTypeAdapter;
import net.mehrzad.protosms.ui.dialogs.CancelHostedMmsDialog;
import net.mehrzad.protosms.ui.dialogs.MissingPermissionDialog;
import net.mehrzad.protosms.ui.viewmodels.SmsInputViewModel;
import net.mehrzad.protosms.ui.viewmodels.SmsInputViewModel.HostedMmsState;
import net.mehrzad.protosms.ui.views.FlashSmsInputView;
import net.mehrzad.protosms.ui.views.MmsNotificationInputView;
import net.mehrzad.protosms.ui.views.MwiSmsInputView;
import net.mehrzad.protosms.ui.views.PingSmsInputView;
import net.mehrzad.protosms.ui.views.RawSmsInputView;
import net.mehrzad.protosms.ui.views.ReplaceSmsInputView;
import net.mehrzad.protosms.ui.views.SmsInputView;
import net.mehrzad.protosms.ui.views.WapPushInputView;
import net.mehrzad.protosms.utils.UiUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class ComposeActivity extends AppCompatActivity
        implements SmsInputView.Listener {
    private static final String TAG = ComposeActivity.class.getSimpleName();

    private static final int REQUEST_CODE_PHONE_PERM = 0;
    private static final String PREF_LAST_SMS_TYPE = "last_sms_type";
    private static final String PREF_LAST_SIM_SLOT = "last_sim_slot";
    private static final String EXTRA_RESEND_TYPE = "resend_type";
    private static final String EXTRA_RESEND_PDU = "resend_pdu";
    private static final String STATE_SMS_TYPE = "sms_type";
    private static final String STATE_FORM_DRAFTS = "form_drafts";
    private static final String STATE_SIM_SLOT = "sim_slot";
    private static final int NO_SIM_SLOT = -1;

    private ActivityComposeBinding mBinding;
    private SmsInputViewModel mSmsInputViewModel;

    private SubscriptionManager mSubscriptionManager;
    private SimSlotAdapter mSimSlotAdapter;
    private int mSelectedSimSlot = NO_SIM_SLOT;

    private SmsInputView mCurrentSmsInputView;
    private final Bundle mFormDrafts = new Bundle();
    private final List<View> mDisabledViews = new ArrayList<>();

    private ITelephonyService mTelephonyService;
    private ITelephonyController mTelephonyController;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);

        mBinding = ActivityComposeBinding.inflate(getLayoutInflater());
        setContentView(mBinding.getRoot());
        setSupportActionBar(mBinding.appbar.toolbar);
        Objects.requireNonNull(getSupportActionBar())
                .setDisplayHomeAsUpEnabled(true);

        UiUtils.applyToolbarInsets(mBinding.appbar.toolbar);
        UiUtils.applyContentInsets(mBinding.content);
        ViewCompat.setOnApplyWindowInsetsListener(mBinding.getRoot(), (root, insets) -> {
            int keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            int bottomBar = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout()).bottom;
            root.setPadding(0, 0, 0, Math.max(0, keyboard - bottomBar));
            return insets;
        });

        ViewModelProvider viewModelProvider = new ViewModelProvider(this);
        mSmsInputViewModel = viewModelProvider.get(SmsInputViewModel.class);
        mSmsInputViewModel.setSelectedSubscription(null);
        mSmsInputViewModel.getSendResult().observe(this, event -> event.consume((error, unused) -> {
            invalidateOptionsMenu();
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
            }
            if (error == null || error == R.string.error_service_connection_failure) {
                finish();
            }
        }));

        mSmsInputViewModel.getSelectedSubscription().observe(this, sub -> invalidateOptionsMenu());
        mSmsInputViewModel.getCurrentPdu().observe(this, pdu -> invalidateOptionsMenu());

        mSubscriptionManager = (SubscriptionManager) getSystemService(
                Context.TELEPHONY_SUBSCRIPTION_SERVICE);

        SmsTypeAdapter smsTypeAdapter = new SmsTypeAdapter(mBinding.smsTypeSpinner.getContext());
        mBinding.smsTypeSpinner.setAdapter(smsTypeAdapter);
        // Restore by SMS type instead of letting the spinner restore an adapter position.
        mBinding.smsTypeSpinner.setSaveEnabled(false);

        SharedPreferences preferences = getPreferences(MODE_PRIVATE);
        int lastType = preferences.getInt(PREF_LAST_SMS_TYPE, SentSms.SMS_TYPE_FLASH);

        GsmSubmitPdu resendPdu = savedInstanceState == null
                ? IntentCompat.getParcelableExtra(getIntent(), EXTRA_RESEND_PDU, GsmSubmitPdu.class)
                : null;
        int initialType = savedInstanceState == null
                ? (resendPdu == null ? lastType
                : getIntent().getIntExtra(EXTRA_RESEND_TYPE, SentSms.SMS_TYPE_RAW))
                : savedInstanceState.getInt(STATE_SMS_TYPE, lastType);

        int position = Math.max(0, smsTypeAdapter.getPosition(initialType));
        mBinding.smsTypeSpinner.setSelection(position);
        if (savedInstanceState != null) {
            Bundle drafts = savedInstanceState.getBundle(STATE_FORM_DRAFTS);
            if (drafts != null) {
                mFormDrafts.putAll(drafts);
            }
        }
        // The form must exist before Android restores its child views.
        setSmsInput(Objects.requireNonNull(smsTypeAdapter.getItem(position)));
        if (resendPdu != null && !prefillFromPdu(initialType, resendPdu)) {
            mBinding.smsTypeSpinner.setSelection(smsTypeAdapter.getPosition(SentSms.SMS_TYPE_RAW));
            setSmsInput(SentSms.SMS_TYPE_RAW);
            ((RawSmsInputView) mCurrentSmsInputView).setPdu(resendPdu);
        }
        mBinding.smsTypeSpinner.setOnItemSelectedListener(mOnSmsTypeSelected);

        int lastSimSlot = preferences.getInt(PREF_LAST_SIM_SLOT, NO_SIM_SLOT);
        mSelectedSimSlot = savedInstanceState == null
                ? lastSimSlot : savedInstanceState.getInt(STATE_SIM_SLOT, lastSimSlot);
        mBinding.simSlotSpinner.setSaveEnabled(false);
        mSimSlotAdapter = new SimSlotAdapter(mBinding.simSlotSpinner.getContext());
        mBinding.simSlotSpinner.setAdapter(mSimSlotAdapter);
        mBinding.simSlotSpinner.setOnItemSelectedListener(mOnSimSlotSelected);

        OnBackPressedCallback cancelUploadOnBack = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                CancelHostedMmsDialog.show(ComposeActivity.this);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, cancelUploadOnBack);
        mSmsInputViewModel.getHostedMmsState().observe(this, state -> {
            boolean uploading = state == HostedMmsState.UPLOADING;
            cancelUploadOnBack.setEnabled(uploading);
            if (!uploading) {
                CancelHostedMmsDialog.dismissIfShown(this);
            }
            updateControls(state != HostedMmsState.IDLE);
        });
    }

    private void updateControls(boolean busy) {
        if (busy) {
            View focused = getCurrentFocus();
            if (focused != null) {
                focused.clearFocus();
            }
            WindowCompat.getInsetsController(getWindow(), mBinding.getRoot())
                    .hide(WindowInsetsCompat.Type.ime());
            disableViews(mBinding.smsTypeSpinner);
            disableViews(mBinding.simSlotSpinner);
            disableViews(mBinding.container);
        } else {
            for (View view : mDisabledViews) {
                view.setEnabled(true);
            }
            mDisabledViews.clear();
        }
        invalidateOptionsMenu();
    }

    private void disableViews(View view) {
        if (view.isEnabled()) {
            view.setEnabled(false);
            mDisabledViews.add(view);
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                disableViews(group.getChildAt(i));
            }
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        saveSharedDraft();
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SMS_TYPE, mSmsInputViewModel.getSelectedSmsType());
        outState.putBundle(STATE_FORM_DRAFTS, new Bundle(mFormDrafts));
        outState.putInt(STATE_SIM_SLOT, mSelectedSimSlot);
    }

    @Override
    protected void onStart() {
        super.onStart();

        addOnSubscriptionChangedListener();

        TelephonyService.bind(this, mTelephonyServiceConnection);
    }

    @Override
    protected void onStop() {
        super.onStop();

        mSubscriptionManager.removeOnSubscriptionsChangedListener(mOnSubscriptionsChanged);

        if (mTelephonyService != null) {
            try {
                mTelephonyService.unregisterCallback(mTelephonyServiceCallback);
            } catch (RemoteException e) {
                Log.w(TAG, "onStop: failed to remove telephony service callback", e);
            }
            mTelephonyController = null;
        }

        unbindService(mTelephonyServiceConnection);
        mTelephonyService = null;
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_compose, menu);

        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        MenuItem sendItem = menu.findItem(R.id.action_send);
        boolean busy = mSmsInputViewModel.getHostedMmsState().getValue() != HostedMmsState.IDLE;
        sendItem.setVisible(!busy);
        sendItem.setEnabled(canSendSms());
        menu.findItem(R.id.action_busy).setVisible(busy);

        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int itemId = item.getItemId();
        if (itemId == android.R.id.home) {
            if (mSmsInputViewModel.getHostedMmsState().getValue() == HostedMmsState.UPLOADING) {
                CancelHostedMmsDialog.show(this);
            } else {
                finish();
            }
            return true;
        } else if (itemId == R.id.action_send) {
            sendSms();
            return true;
        } else {
            return super.onOptionsItemSelected(item);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == REQUEST_CODE_PHONE_PERM && grantResults.length > 0) {
            if (grantResults[0] != PackageManager.PERMISSION_GRANTED) {
                showPermissionDialog(permissions[0],
                        shouldShowRequestPermissionRationale(permissions[0]), REQUEST_CODE_PHONE_PERM);
            } else {
                mSubscriptionManager.addOnSubscriptionsChangedListener(
                        ContextCompat.getMainExecutor(this), mOnSubscriptionsChanged);
            }
        }
    }

    @Override
    public void onPduUpdated(GsmSubmitPdu pdu) {
        mSmsInputViewModel.setCurrentPdu(pdu);
    }

    @Override
    public void onPickContact() {
        Intent intent = new Intent(Intent.ACTION_PICK);
        intent.setType(ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE);
        mContactPickerLauncher.launch(intent);
    }

    private boolean canSendSms() {
        MmsNotificationInputView hosted = getHostedMmsView();
        return mTelephonyController != null && (hosted == null
                ? mSmsInputViewModel.canSendSms()
                : hosted.canSendHostedContent() && mSmsInputViewModel.canStartSend());
    }

    @Nullable
    private MmsNotificationInputView getHostedMmsView() {
        if (mCurrentSmsInputView instanceof MmsNotificationInputView) {
            MmsNotificationInputView view = (MmsNotificationInputView) mCurrentSmsInputView;
            if (view.usesHostedContent()) {
                return view;
            }
        }
        return null;
    }

    private void sendSms() {
        if (!canSendSms()) {
            return;
        }
        MmsNotificationInputView hosted = getHostedMmsView();
        if (hosted == null) {
            mSmsInputViewModel.sendSms(mTelephonyController);
        } else {
            CancellationSignal upload = new CancellationSignal();
            mSmsInputViewModel.sendHostedMms(mTelephonyController, upload,
                    hosted.prepareHostedNotification(upload));
        }
        invalidateOptionsMenu();
    }

    private boolean prefillFromPdu(int type, @NonNull GsmSubmitPdu pdu) {
        String body = null;
        switch (type) {
            case SentSms.SMS_TYPE_RAW:
                ((RawSmsInputView) mCurrentSmsInputView).setPdu(pdu);
                return true;
            case SentSms.SMS_TYPE_FLASH:
            case SentSms.SMS_TYPE_REPLACE:
                SmsMessage message = pdu.getSmsMessage();
                if (message == null || message.getMessageBody() == null) {
                    return false;
                }
                body = message.getMessageBody();
                if (type == SentSms.SMS_TYPE_REPLACE) {
                    int index = pdu.getMessageProtocol()
                            - GsmSubmitPdu.MESSAGE_PROTOCOL_REPLACE_SM_TYPE_1 + 1;
                    if (index < 1 || index > 7) {
                        return false;
                    }
                    ((ReplaceSmsInputView) mCurrentSmsInputView).setReplaceIndex(index);
                }
                break;
            case SentSms.SMS_TYPE_PING:
                break;
            case SentSms.SMS_TYPE_MWI:
                int dcs = pdu.getDataCodingScheme();
                if ((dcs & 0xF4) != 0xC0) {
                    return false;
                }
                ((MwiSmsInputView) mCurrentSmsInputView).setIndication(
                        dcs & 0x03, (dcs & 0x08) != 0);
                break;
            case SentSms.SMS_TYPE_WAP_PUSH:
                WapPushPdu.Fields push = WapPushPdu.decode(pdu);
                if (push == null) {
                    return false;
                }
                ((WapPushInputView) mCurrentSmsInputView).setPushFields(
                        push.serviceIndication, push.url, push.text);
                break;
            case SentSms.SMS_TYPE_MMS_NOTIFICATION:
                MmsNotificationPdu.Fields notification = MmsNotificationPdu.decode(pdu);
                if (notification == null) {
                    return false;
                }
                ((MmsNotificationInputView) mCurrentSmsInputView).setNotificationFields(notification);
                break;
            default:
                return false;
        }
        mCurrentSmsInputView.applySharedDraft(
                pdu.getDestinationAddress(), body, pdu.isStatusReportRequested());
        return true;
    }

    private void saveSharedDraft() {
        mSmsInputViewModel.saveSharedDraft(mCurrentSmsInputView.getSmsAddress(),
                mCurrentSmsInputView.getSmsBody(), mCurrentSmsInputView.getRequestDeliveryStatus());
    }

    private void setSmsInput(int smsType) {
        if (mCurrentSmsInputView != null) {
            saveSharedDraft();
            SparseArray<Parcelable> draft = new SparseArray<>();
            mCurrentSmsInputView.saveHierarchyState(draft);
            // Shared fields are restored from the ViewModel.
            draft.remove(R.id.addr_edit);
            draft.remove(R.id.body_edit);
            draft.remove(R.id.sms_delivery_checkbox);
            mFormDrafts.putSparseParcelableArray(
                    Integer.toString(mSmsInputViewModel.getSelectedSmsType()), draft);
            mCurrentSmsInputView.setListener(null);
        }
        mSmsInputViewModel.setSelectedSmsType(smsType);
        mBinding.container.removeAllViews();

        switch (smsType) {
            case SentSms.SMS_TYPE_FLASH:
                mCurrentSmsInputView = new FlashSmsInputView(this);
                mCurrentSmsInputView.setId(R.id.input_flash_sms);
                break;
            case SentSms.SMS_TYPE_WAP_PUSH:
                mCurrentSmsInputView = new WapPushInputView(this);
                mCurrentSmsInputView.setId(R.id.input_wap_push);
                break;
            case SentSms.SMS_TYPE_MMS_NOTIFICATION:
                mCurrentSmsInputView = new MmsNotificationInputView(this);
                mCurrentSmsInputView.setId(R.id.input_mms_notification);
                break;
            case SentSms.SMS_TYPE_MWI:
                mCurrentSmsInputView = new MwiSmsInputView(this);
                mCurrentSmsInputView.setId(R.id.input_mwi_sms);
                break;
            case SentSms.SMS_TYPE_PING:
                mCurrentSmsInputView = new PingSmsInputView(this);
                mCurrentSmsInputView.setId(R.id.input_ping_sms);
                break;
            case SentSms.SMS_TYPE_RAW:
                mCurrentSmsInputView = new RawSmsInputView(this);
                mCurrentSmsInputView.setId(R.id.input_raw_sms);
                break;
            case SentSms.SMS_TYPE_REPLACE:
                mCurrentSmsInputView = new ReplaceSmsInputView(this);
                mCurrentSmsInputView.setId(R.id.input_replace_sms);
                break;
            default:
                throw new IllegalArgumentException("Unsupported type " + smsType);
        }
        mCurrentSmsInputView.setListener(this);

        int padding = (int) getResources().getDimension(R.dimen.input_card_padding);
        mCurrentSmsInputView.setPadding(padding, padding, padding, padding);
        mBinding.container.addView(mCurrentSmsInputView, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        String draftKey = Integer.toString(smsType);
        SparseArray<Parcelable> draft = BundleCompat.getSparseParcelableArray(
                mFormDrafts, draftKey, Parcelable.class);
        if (draft != null) {
            mCurrentSmsInputView.restoreHierarchyState(draft);
            mFormDrafts.remove(draftKey);
        }
        mCurrentSmsInputView.applySharedDraft(mSmsInputViewModel.getDraftAddress(),
                mSmsInputViewModel.getDraftBody(), mSmsInputViewModel.getDraftRequestDeliveryStatus());
    }

    private void addOnSubscriptionChangedListener() {
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE)
                != PackageManager.PERMISSION_GRANTED) {
            if (shouldShowRequestPermissionRationale(Manifest.permission.READ_PHONE_STATE)) {
                showPermissionDialog(Manifest.permission.READ_PHONE_STATE,
                        true, REQUEST_CODE_PHONE_PERM);
            } else {
                requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE},
                        REQUEST_CODE_PHONE_PERM);
            }
        } else {
            mSubscriptionManager.addOnSubscriptionsChangedListener(
                    ContextCompat.getMainExecutor(this), mOnSubscriptionsChanged);
        }
    }

    @SuppressWarnings("SameParameterValue")
    private void showPermissionDialog(String permission, boolean request, int requestCode) {
        FragmentManager fm = getSupportFragmentManager();
        if (fm.findFragmentByTag(MissingPermissionDialog.TAG) == null) {
            MissingPermissionDialog.newInstance(permission, request, requestCode)
                    .show(fm, MissingPermissionDialog.TAG);
        }
    }

    private final ActivityResultLauncher<Intent> mContactPickerLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    Intent intent = result.getData();
                    Uri uri;
                    if (intent == null || (uri = intent.getData()) == null) {
                        return;
                    }
                    String[] projection = new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER};
                    try (Cursor cursor = getContentResolver().query(uri, projection,
                            null, null, null)) {
                        if (cursor != null && cursor.moveToFirst()) {
                            String number = cursor.getString(cursor.getColumnIndexOrThrow(
                                    ContactsContract.CommonDataKinds.Phone.NUMBER));
                            if (mCurrentSmsInputView != null
                                    && mCurrentSmsInputView.getSmsAddress() != null) {
                                mCurrentSmsInputView.setSmsAddress(number);
                            }
                        }
                    }
                }
            });

    private final AdapterView.OnItemSelectedListener mOnSmsTypeSelected =
            new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    int type = (int) parent.getItemAtPosition(position);
                    if (type != mSmsInputViewModel.getSelectedSmsType()) {
                        getPreferences(MODE_PRIVATE).edit().putInt(PREF_LAST_SMS_TYPE, type).apply();
                        setSmsInput(type);
                    }
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                }
            };

    private final AdapterView.OnItemSelectedListener mOnSimSlotSelected =
            new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    SubscriptionInfo subscription = mSimSlotAdapter.getItem(position);
                    if (subscription != null) {
                        selectSubscription(subscription);
                    }
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                }
            };

    private void selectSubscription(@Nullable SubscriptionInfo subscription) {
        if (subscription != null && subscription.getSimSlotIndex() != mSelectedSimSlot) {
            mSelectedSimSlot = subscription.getSimSlotIndex();
            getPreferences(MODE_PRIVATE).edit()
                    .putInt(PREF_LAST_SIM_SLOT, mSelectedSimSlot)
                    .apply();
        }
        mSmsInputViewModel.setSelectedSubscription(subscription);
    }

    private final SubscriptionManager.OnSubscriptionsChangedListener mOnSubscriptionsChanged =
            new SubscriptionManager.OnSubscriptionsChangedListener() {
                @RequiresPermission(Manifest.permission.READ_PHONE_STATE)
                @Override
                public void onSubscriptionsChanged() {
                    mSimSlotAdapter.setItems(mSubscriptionManager.getActiveSubscriptionInfoList());
                    int position = mSimSlotAdapter.getSelectionForSlot(mSelectedSimSlot);
                    // Reset the spinner's positional selection before applying the resolved slot.
                    mBinding.simSlotSpinner.setAdapter(mSimSlotAdapter);
                    mBinding.simSlotSpinner.setSelection(position);
                    selectSubscription(mSimSlotAdapter.getItem(position));
                }
            };

    private final ITelephonyServiceCallback mTelephonyServiceCallback
            = new ITelephonyServiceCallback.Stub() {
        @Override
        public void onModuleStatusChanged(int status, ITelephonyController controller) {
            Log.i(TAG, "onModuleStatusChanged: obtained controller " + controller);

            runOnUiThread(() -> {
                if (mTelephonyService != null) {
                    mTelephonyController = controller;
                    invalidateOptionsMenu();
                }
            });
        }
    };

    private final ServiceConnection mTelephonyServiceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            mTelephonyService = ITelephonyService.Stub.asInterface(service);
            try {
                mTelephonyService.registerCallback(mTelephonyServiceCallback);
            } catch (RemoteException e) {
                Log.e(TAG, "onServiceConnected: service connection failure:", e);
                Toast.makeText(ComposeActivity.this,
                        R.string.error_service_connection_failure, Toast.LENGTH_SHORT).show();
                finish();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            Log.w(TAG, "onServiceDisconnected: disconnected from telephony service");

            mTelephonyController = null;
            mTelephonyService = null;

            invalidateOptionsMenu();
        }
    };

    public static void start(Context context, @NonNull SentSms sms) {
        Intent intent = new Intent(context, ComposeActivity.class)
                .putExtra(EXTRA_RESEND_TYPE, sms.type)
                .putExtra(EXTRA_RESEND_PDU, sms.pdu);
        context.startActivity(intent);
    }

    public static void start(Context context) {
        Intent intent = new Intent(context, ComposeActivity.class);
        context.startActivity(intent);
    }
}
