package net.mehrzad.protosms.services;

import net.mehrzad.protosms.sms.GsmSubmitPdu;

interface ITelephonyController {
    void sendRawPdu(in GsmSubmitPdu pdu, in PendingIntent sentIntent,
        in PendingIntent deliveryIntent, int subId);
}