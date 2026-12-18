package com.sosmesh.app.sms

// An INTERFACE, like LocationProvider: the app uses AndroidSmsSender (real, costs money),
// tests use a fake that only writes down what would have been sent.
interface SmsSender {

    // true = the phone reported that the message was sent to the mobile network.
    // It does NOT mean it was delivered (the other phone may be off). false = refused, failed or no answer.
    suspend fun send(phone: String, message: String): Boolean
}
