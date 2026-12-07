package net.mehrzad.protosms.xposed;

import android.app.Application;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.os.UserHandle;
import android.telephony.SubscriptionManager;

import androidx.annotation.Keep;

import net.mehrzad.protosms.BuildConfig;
import net.mehrzad.protosms.core.GsmSubmitPdu;
import net.mehrzad.protosms.services.ITelephonyController;
import net.mehrzad.protosms.services.ITelephonyService;
import net.mehrzad.protosms.services.TelephonyService;

import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

@Keep
public class TelephonyHook implements IXposedHookLoadPackage {
    private static final String PHONE_PACKAGE_NAME = "com.android.phone";

    private ClassLoader mClassLoader;

    private Application mApplication;
    private XC_MethodHook.Unhook mOnCreateHook;
    private volatile boolean mReflectionFailed;
    private volatile Handler mStatusHandler;
    private ITelephonyService mTelephonyService;
    private final Deque<XC_MethodHook.Unhook> mTelephonyHooks = new ArrayDeque<>();
    private final ConcurrentHashMap<Integer, Object> mGsmDispatcherMap = new ConcurrentHashMap<>();

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (!PHONE_PACKAGE_NAME.equals(lpparam.packageName)) {
            return;
        }

        mClassLoader = lpparam.classLoader;

        try {
            hookApplicationOnCreate();
        } catch (XposedHelpers.ClassNotFoundError | NoSuchMethodError | IllegalAccessError e) {
            recordReflectionFailure("install Application.onCreate reporting hook", e);
            return;
        }

        installTelephonyHooks();
    }

    private synchronized void installTelephonyHooks() {
        try {
            hookGsmSmsDispatcher();
            hookSmsUsageMonitor();
        } catch (XposedHelpers.ClassNotFoundError | LinkageError | RuntimeException e) {
            recordReflectionFailure("install telephony hooks", e);
        }
    }

    private void hookGsmSmsDispatcher() {
        Class<?> phoneCls = XposedHelpers.findClass("com.android.internal.telephony.Phone",
                mClassLoader);
        Class<?> gsmDispatcherCls = XposedHelpers.findClass("com.android.internal.telephony.gsm.GsmSMSDispatcher",
                mClassLoader);

        XC_MethodHook dispatcherHook = new XC_MethodHook() {
            @Override
            protected void afterHookedMethod(MethodHookParam param) {
                if (mReflectionFailed || param.hasThrowable() ||
                        param.args.length == 0 ||
                        !phoneCls.isInstance(param.args[0])) {
                    return;
                }

                int phoneId;
                try {
                    phoneId = (int) XposedHelpers.callMethod(param.args[0], "getPhoneId");
                } catch (NoSuchMethodError | IllegalAccessError | ClassCastException e) {
                    recordReflectionFailure("read the dispatcher phone ID", e);
                    return;
                } catch (XposedHelpers.InvocationTargetError e) {
                    XposedBridge.log(e);
                    return;
                }
                XposedBridge.log("Found GsmSMSDispatcher " + param.thisObject +
                        " for phone #" + phoneId);
                synchronized (TelephonyHook.this) {
                    if (!mReflectionFailed) {
                        boolean firstDispatcher = mGsmDispatcherMap.isEmpty();
                        mGsmDispatcherMap.put(phoneId, param.thisObject);
                        if (firstDispatcher) {
                            scheduleModuleStatusUpdate();
                        }
                    }
                }
            }
        };

        for (Constructor<?> constructor : gsmDispatcherCls.getDeclaredConstructors()) {
            mTelephonyHooks.push(XposedBridge.hookMethod(constructor, dispatcherHook));
        }
    }

    private void hookApplicationOnCreate() {
        mOnCreateHook = XposedHelpers.findAndHookMethod(Application.class, "onCreate",
                new XC_MethodHook() {
                    @Override
                    protected void afterHookedMethod(MethodHookParam param) {
                        mApplication = (Application) param.thisObject;
                        mStatusHandler = new Handler(Looper.getMainLooper());
                        mOnCreateHook.unhook();
                        mOnCreateHook = null;

                        XposedBridge.log("Binding to ProtoSMS TelephonyService...");
                        if (!TelephonyService.bind(mApplication, mTelephonyServiceConnection)) {
                            XposedBridge.log("Failed to bind to ProtoSMS TelephonyService");
                            mApplication.unbindService(mTelephonyServiceConnection);
                        }
                    }
                });
    }

    private void hookSmsUsageMonitor() {
        Class<?> smsUsageMonitorCls = XposedHelpers.findClass(
                "com.android.internal.telephony.SmsUsageMonitor", mClassLoader);
        mTelephonyHooks.push(XposedHelpers.findAndHookMethod(smsUsageMonitorCls, "check", String.class, int.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!mReflectionFailed && BuildConfig.APPLICATION_ID.equals(param.args[0])) {
                            param.setResult(true);
                        }
                    }
                }));

        int premAlwaysAllow = XposedHelpers.getStaticIntField(
                smsUsageMonitorCls, "PREMIUM_SMS_PERMISSION_ALWAYS_ALLOW");
        mTelephonyHooks.push(XposedHelpers.findAndHookMethod(smsUsageMonitorCls, "getPremiumSmsPermission", String.class,
                new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        if (!mReflectionFailed && BuildConfig.APPLICATION_ID.equals(param.args[0])) {
                            param.setResult(premAlwaysAllow);
                        }
                    }
                }));
    }

    @SuppressWarnings("SameParameterValue")
    private Object getSmsTrackerForPdu(GsmSubmitPdu pdu,
                                       PendingIntent sentIntent, PendingIntent deliveryIntent,
                                       Object smsDispatcher, String callingPkg, int callingUser,
                                       int uid) {
        String format = (String) XposedHelpers.callMethod(
                smsDispatcher, "getFormat");
        Map<String, Object> trackerData = getTrackerMapData(pdu);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            int messageRef = pdu.getMessageRef();
            if (messageRef == 0) {
                messageRef = (Integer) XposedHelpers.callMethod(
                        smsDispatcher, "nextMessageRef");
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                long uniqueId = (Long) XposedHelpers.callStaticMethod(
                        XposedHelpers.findClass(
                                "com.android.internal.telephony.SmsDispatchersController$PendingRequest",
                                mClassLoader), "getNextUniqueMessageId");

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                    return XposedHelpers.callMethod(smsDispatcher, "getSmsTracker",
                            /* callingPackage */ callingPkg, /* callingUser */ callingUser,
                            /* data */ trackerData, /* sentIntent */ sentIntent,
                            /* deliveryIntent */ deliveryIntent, /* format */ format,/* messageUri */ null,
                            /* expectMore */ false, /* fullMessageText */ null, /* isText */ pdu.isText(),
                            /* persistMessage */ false, /* isForVvm */ false, /* messageId */ 0L,
                            /* messageRef */ messageRef, /* uniqueMessageId */ uniqueId,
                            /* uid */ uid);
                } else {
                    return XposedHelpers.callMethod(smsDispatcher, "getSmsTracker",
                            /* callingPackage */ callingPkg, /* callingUser */ callingUser,
                            /* data */ trackerData, /* sentIntent */ sentIntent,
                            /* deliveryIntent */ deliveryIntent, /* format */ format,/* messageUri */ null,
                            /* expectMore */ false, /* fullMessageText */ null, /* isText */ pdu.isText(),
                            /* persistMessage */ false, /* isForVvm */ false, /* messageId */ 0L,
                            /* messageRef */ messageRef, /* uniqueMessageId */ uniqueId);
                }
            } else {
                return XposedHelpers.callMethod(smsDispatcher, "getSmsTracker",
                        /* callingPackage */ callingPkg,
                        /* data */ trackerData, /* sentIntent */ sentIntent,
                        /* deliveryIntent */ deliveryIntent, /* format */ format,/* messageUri */ null,
                        /* expectMore */ false, /* fullMessageText */ null, /* isText */ pdu.isText(),
                        /* persistMessage */ false, /* isForVvm */ false, /* messageId */ 0L,
                        /* messageRef */ messageRef);
            }
        } else {
            return XposedHelpers.callMethod(smsDispatcher, "getSmsTracker",
                    /* callingPackage */ callingPkg,
                    /* data */ trackerData, /* sentIntent */ sentIntent,
                    /* deliveryIntent */ deliveryIntent, /* format */ format,/* messageUri */ null,
                    /* expectMore */ false, /* fullMessageText */ null, /* isText */ pdu.isText(),
                    /* persistMessage */ false, /* isForVvm */ false, /* messageId */ 0L);
        }
    }

    private Map<String, Object> getTrackerMapData(GsmSubmitPdu pdu) {
        HashMap<String, Object> trackerData = new HashMap<>();

        trackerData.put("scAddr", null);
        // destination address must exist on both the SubmitPdu and tracker map data
        trackerData.put("destAddr", pdu.getDestinationAddress());
        trackerData.put("text", null);
        trackerData.put("pdu", pdu.encodedMessage);
        trackerData.put("smsc", pdu.encodedScAddress);

        return trackerData;
    }

    private synchronized void recordReflectionFailure(String operation, Throwable error) {
        XposedBridge.log("ProtoSMS could not " + operation);
        XposedBridge.log(error);

        if (mReflectionFailed) {
            return;
        }
        mReflectionFailed = true;
        while (!mTelephonyHooks.isEmpty()) {
            try {
                mTelephonyHooks.pop().unhook();
            } catch (LinkageError | RuntimeException e) {
                XposedBridge.log("ProtoSMS could not roll back a telephony hook");
                XposedBridge.log(e);
            }
        }
        mGsmDispatcherMap.clear();
        scheduleModuleStatusUpdate();
    }

    private void scheduleModuleStatusUpdate() {
        Handler handler = mStatusHandler;
        if (handler != null) {
            handler.post(this::publishModuleStatus);
        }
    }

    private synchronized int getModuleStatus() {
        if (mReflectionFailed) {
            return ITelephonyService.STATUS_REFLECTION_FAILED;
        }
        return mGsmDispatcherMap.isEmpty()
                ? ITelephonyService.STATUS_WAITING_FOR_DISPATCHER
                : ITelephonyService.STATUS_READY;
    }

    private void publishModuleStatus() {
        if (mTelephonyService == null) {
            return;
        }
        try {
            mTelephonyService.setModuleStatus(getModuleStatus(), mTelephonyController);
        } catch (RemoteException e) {
            XposedBridge.log("Failed to publish ProtoSMS module status: " + e);
        }
    }

    private final ITelephonyController mTelephonyController = new ITelephonyController.Stub() {
        @Override
        public void sendRawPdu(GsmSubmitPdu pdu, PendingIntent sentIntent,
                               PendingIntent deliveryIntent, int subId) {
            if (mReflectionFailed) {
                throw new IllegalStateException("ProtoSMS telephony interfaces are unavailable");
            }
            try {
                sendPdu(pdu, sentIntent, deliveryIntent, subId);
            } catch (XposedHelpers.ClassNotFoundError | NoSuchMethodError | NoSuchFieldError
                     | IllegalAccessError | ClassCastException e) {
                recordReflectionFailure("send an SMS through the telephony interfaces", e);
                throw new IllegalStateException("ProtoSMS telephony interfaces are unavailable");
            } catch (XposedHelpers.InvocationTargetError e) {
                XposedBridge.log(e);
                throw new IllegalStateException("The telephony method failed during SMS send");
            }
        }

        private void sendPdu(GsmSubmitPdu pdu, PendingIntent sentIntent,
                             PendingIntent deliveryIntent, int subId) {
            int callingUid = Binder.getCallingUid();
            try {
                int protoUid = mApplication.getPackageManager()
                        .getPackageUid(BuildConfig.APPLICATION_ID, 0);
                if (protoUid != callingUid) {
                    throw new SecurityException("Only ProtoSMS may call this method");
                }
            } catch (PackageManager.NameNotFoundException e) {
                throw new IllegalStateException("ProtoSMS package not found");
            }

            int phoneId = (Integer) XposedHelpers.callStaticMethod(SubscriptionManager.class,
                    "getPhoneId", subId);
            if (phoneId < 0) {
                throw new IllegalArgumentException(
                        "Failed to find phone instance for subscription #" + subId);
            }
            Object smsDispatcher = mGsmDispatcherMap.get(phoneId);
            if (smsDispatcher == null) {
                throw new IllegalArgumentException(
                        "No GsmSmsDispatcher available for subscription #" + subId);
            }

            int callingUser = (int) XposedHelpers.callStaticMethod(
                    UserHandle.class, "getUserId", callingUid);
            Object tracker = getSmsTrackerForPdu(pdu, sentIntent, deliveryIntent,
                    smsDispatcher, BuildConfig.APPLICATION_ID, callingUser, callingUid);

            Object trackers = Array.newInstance(tracker.getClass(), 1);
            Array.set(trackers, 0, tracker);
            XposedHelpers.callMethod(smsDispatcher, "sendRawPdu", trackers);
        }
    };

    private final ServiceConnection mTelephonyServiceConnection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder service) {
            XposedBridge.log("Connected to ProtoSMS TelephonyService");
            mTelephonyService = ITelephonyService.Stub.asInterface(service);
            publishModuleStatus();
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            mTelephonyService = null;
            XposedBridge.log("Disconnected from ProtoSMS");
        }

        @Override
        public void onBindingDied(ComponentName name) {
            XposedBridge.log("ProtoSMS binding died, rebinding...");
            mTelephonyService = null;
            mApplication.unbindService(this);

            if (!TelephonyService.bind(mApplication, mTelephonyServiceConnection)) {
                XposedBridge.log("Failed to bind to ProtoSMS TelephonyService");
                mApplication.unbindService(mTelephonyServiceConnection);
            }
        }

        @Override
        public void onNullBinding(ComponentName name) {
            mTelephonyService = null;
            mApplication.unbindService(this);
            XposedBridge.log("Received null binding from ProtoSMS");
        }
    };
}
