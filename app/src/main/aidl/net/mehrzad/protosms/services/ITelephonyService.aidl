// ITelephonyService.aidl
package net.mehrzad.protosms.services;

import net.mehrzad.protosms.services.ITelephonyController;
import net.mehrzad.protosms.services.ITelephonyServiceCallback;

interface ITelephonyService {
    const int STATUS_UNAVAILABLE = 0;
    const int STATUS_READY = 1;
    const int STATUS_REFLECTION_FAILED = 2;
    const int STATUS_WAITING_FOR_DISPATCHER = 3;

    void setModuleStatus(int status, ITelephonyController controller);
    void registerCallback(ITelephonyServiceCallback callback);
    void unregisterCallback(ITelephonyServiceCallback callback);
}