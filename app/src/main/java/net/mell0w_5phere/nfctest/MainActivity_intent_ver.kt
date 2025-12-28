package net.mell0w_5phere.nfctest

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.tech.*
import android.os.Bundle
import android.os.IBinder
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import net.mell0w_5phere.nfctest.ui.theme.NFCTestTheme

class MainActivity_intent_ver : ComponentActivity() {
    val nfcAdapter: NfcAdapter? by lazy {
        NfcAdapter.getDefaultAdapter(this)
    }

    // variables for forground dispatch
    val pendingIntent: PendingIntent by lazy {
        PendingIntent.getActivity(
            this,
            0,
            Intent(this, javaClass)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
    }

    val intentFilter: Array<IntentFilter> = arrayOf(
        // list of intents to handle
        IntentFilter(NfcAdapter.ACTION_NDEF_DISCOVERED)
    )

    val techLists: Array<Array<String>> = arrayOf(
        // list of set of technology to handle
        arrayOf(NfcA::class.java.name),
        arrayOf(NfcB::class.java.name),
        arrayOf(NfcF::class.java.name),
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // layout
        setContent {
            NFCTestTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Text("intent foreground dispatch test activity")
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        nfcAdapter?.enableForegroundDispatch(this, pendingIntent , intentFilter, techLists)
    }

    override fun onPause() {
        nfcAdapter?.disableForegroundDispatch(this)
        super.onPause()
    }

    override fun onNewIntent(intent:Intent) {
        super.onNewIntent(intent)
        // do something
        Toast.makeText(applicationContext, "NFC tag detected", Toast.LENGTH_LONG).show()
    }
}

