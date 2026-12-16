package com.sosmesh.app.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.result.contract.ActivityResultContract

// An "ActivityResultContract" describes ONE conversation with another screen:
//   input  -> what we send (Unit = nothing, we just say "please pick")
//   output -> what we get back (the Uri of the chosen phone number, or null if they cancelled)
//
// Why not the ready-made ActivityResultContracts.PickContact()? It returns a PERSON, who may own
// several numbers, and we would have to guess which one to text. Pointing the picker at Phone.CONTENT_URI
// makes Android list every number separately, so the user chooses the exact number and we get exactly one.
class PickPhoneNumberContract : ActivityResultContract<Unit, Uri?>() {

    // ACTION_PICK = "let the user choose one item from this list".
    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)

    // Called when the picker closes. Backing out gives RESULT_CANCELED, which we turn into null.
    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == Activity.RESULT_OK) intent?.data else null
}
