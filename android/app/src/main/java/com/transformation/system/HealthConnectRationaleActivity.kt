package com.transformation.system
import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
class HealthConnectRationaleActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AlertDialog.Builder(this).setTitle("Why step access is needed")
            .setMessage("The Transformation System reads your daily step total from Health Connect so it can display your progress. It does not write or change your health records. You control this permission in Health Connect settings.")
            .setPositiveButton("OK") { _, _ -> finish() }.setOnCancelListener { finish() }.show()
    }
}
