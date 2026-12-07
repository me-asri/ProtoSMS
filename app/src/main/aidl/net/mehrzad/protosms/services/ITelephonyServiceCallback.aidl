// ITelephonyServiceCallback.aidl
package net.mehrzad.protosms.services;

import net.mehrzad.protosms.services.ITelephonyController;

interface ITelephonyServiceCallback {
    void onModuleStatusChanged(int status, ITelephonyController controller);
}