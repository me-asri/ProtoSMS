package net.mehrzad.protosms.services;

import android.app.Service;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.Binder;
import android.os.IBinder;
import android.os.Process;
import android.os.RemoteCallbackList;
import android.os.RemoteException;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import net.mehrzad.protosms.BuildConfig;

public class TelephonyService extends Service {
    private static final String TAG = TelephonyService.class.getSimpleName();

    private int mModuleStatus = ITelephonyService.STATUS_UNAVAILABLE;
    private ITelephonyController mTelephonyController;
    private IBinder.DeathRecipient mControllerDeathRecipient;
    private final RemoteCallbackList<ITelephonyServiceCallback> mCallbacks
            = new RemoteCallbackList<>();

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return binder;
    }

    private void broadcastModuleStatus() {
        synchronized (mCallbacks) {
            int i = mCallbacks.beginBroadcast();
            try {
                while (i > 0) {
                    i--;
                    ITelephonyServiceCallback cb = mCallbacks.getBroadcastItem(i);
                    try {
                        cb.onModuleStatusChanged(mModuleStatus, getAvailableController());
                    } catch (RemoteException e) {
                        Log.w(TAG, "broadcastModuleStatus: failed to call callback " + cb, e);
                    } catch (Exception e) {
                        Log.w(TAG, "broadcastModuleStatus: uncaught exception on callback: "
                                + cb, e);
                    }
                }
            } finally {
                mCallbacks.finishBroadcast();
            }
        }
    }

    private ITelephonyController getAvailableController() {
        return mModuleStatus == ITelephonyService.STATUS_READY ? mTelephonyController : null;
    }

    private final Binder binder = new ITelephonyService.Stub() {
        @Override
        public void setModuleStatus(int status, ITelephonyController controller) {
            int uid = Binder.getCallingUid();
            if (uid != Process.PHONE_UID) {
                throw new SecurityException("Only the telephony service may update module status");
            }
            if (status != ITelephonyService.STATUS_READY
                    && status != ITelephonyService.STATUS_REFLECTION_FAILED
                    && status != ITelephonyService.STATUS_WAITING_FOR_DISPATCHER) {
                throw new IllegalArgumentException("Invalid module status: " + status);
            }
            if (controller == null) {
                throw new IllegalArgumentException("Controller may not be null");
            }

            IBinder controllerBinder = controller.asBinder();
            IBinder.DeathRecipient deathRecipient = new IBinder.DeathRecipient() {
                @Override
                public void binderDied() {
                    synchronized (mCallbacks) {
                        if (mControllerDeathRecipient != this) {
                            return;
                        }
                        Log.w(TAG, "ITelephonyController binder died");
                        mControllerDeathRecipient = null;
                        mTelephonyController = null;
                        mModuleStatus = ITelephonyService.STATUS_UNAVAILABLE;
                        broadcastModuleStatus();
                    }
                }
            };

            synchronized (mCallbacks) {
                if (mTelephonyController != null
                        && mTelephonyController.asBinder() == controllerBinder) {
                    if (mModuleStatus != status) {
                        mModuleStatus = status;
                        broadcastModuleStatus();
                    }
                    return;
                }
                try {
                    controllerBinder.linkToDeath(deathRecipient, 0);
                } catch (RemoteException e) {
                    Log.w(TAG, "setModuleStatus: controller already died", e);
                    return;
                }
                if (mControllerDeathRecipient != null) {
                    mTelephonyController.asBinder().unlinkToDeath(mControllerDeathRecipient, 0);
                }
                mTelephonyController = controller;
                mControllerDeathRecipient = deathRecipient;
                mModuleStatus = status;
                broadcastModuleStatus();
            }
        }

        @Override
        public void registerCallback(ITelephonyServiceCallback callback) {
            int uid = Binder.getCallingUid();
            if (uid != Process.myUid()) {
                throw new SecurityException("UID" + uid + " is not allowed to call this method");
            }

            synchronized (mCallbacks) {
                if (!mCallbacks.register(callback)) {
                    return;
                }
                try {
                    callback.onModuleStatusChanged(mModuleStatus, getAvailableController());
                } catch (RemoteException e) {
                    Log.w(TAG, "registerCallback: failed to call callback " + callback, e);
                } catch (Exception e) {
                    Log.w(TAG, "registerCallback: uncaught exception on callback " + callback, e);
                }
            }
        }

        @Override
        public void unregisterCallback(ITelephonyServiceCallback callback) {
            int uid = Binder.getCallingUid();
            if (uid != Process.myUid()) {
                throw new SecurityException("UID" + uid + " is not allowed to call this method");
            }

            mCallbacks.unregister(callback);
        }
    };

    public static boolean bind(@NonNull Context context,
                               @NonNull ServiceConnection serviceConnection) {
        Intent intent = new Intent();
        intent.setComponent(new ComponentName(BuildConfig.APPLICATION_ID,
                TelephonyService.class.getName()));

        return context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE);
    }
}
