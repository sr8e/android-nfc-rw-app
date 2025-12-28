package net.mell0w_5phere.nfctest

import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.*
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.lifecycleScope
import kotlin.collections.chunked
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.mell0w_5phere.nfctest.ui.theme.NFCTestTheme


class MainActivity : ComponentActivity(), NfcAdapter.ReaderCallback {
    val nfcAdapter: NfcAdapter? by lazy {
        NfcAdapter.getDefaultAdapter(this)
    }

    val viewModel: NfcReaderViewModel by viewModels()

    // flags for reader-mode
    val tagFlags: Int = (
            NfcAdapter.FLAG_READER_NFC_A
                    or NfcAdapter.FLAG_READER_NFC_B
                    or NfcAdapter.FLAG_READER_NFC_F
            )

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // layout
        setContent {
            NFCTestTheme {
                val uistate by viewModel.uistate.collectAsState()

                Scaffold(
                    topBar = { TopAppBar ({ Text("NFC Read/Write Test app") }) }

                ) { padding ->

                    Column(modifier = Modifier.padding(padding)) {
                        TabRow(
                            selectedTabIndex = uistate.tabIndex,
                        ) {
                            Tab(
                                selected = uistate.tabIndex == 0,
                                onClick = { viewModel.setTabIndex(0) },
                                text = { Text("read tag info") }
                            )

                            Tab(
                                selected = uistate.tabIndex == 1,
                                onClick = { viewModel.setTabIndex(1) },
                                text = { Text("write to tag") }
                            )
                        }
                        if (uistate.tabIndex == 0) {
                            TagInfoViewer(
                                viewModel,
                            )
                        } else if (uistate.tabIndex == 1) {
                            TagWriter(
                                viewModel,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        nfcAdapter?.enableReaderMode(this, this, tagFlags, null)

    }

    override fun onPause() {
        nfcAdapter?.disableReaderMode(this)
        super.onPause()
    }

    // readermode callback
    override fun onTagDiscovered(tag: Tag?) {
        lifecycleScope.launch(Dispatchers.Main) {
            Toast.makeText(applicationContext, "find a tag", Toast.LENGTH_SHORT).show()
        }

        if (tag == null) {
            return
        }

        if (viewModel.uistate.value.isReadyToWrite) {
            // do write
            viewModel.setWriteReady(false)
            writeToTag(tag)
        } else {
            viewModel.setTag(tag)
        }
    }

    fun writeToTag(tag: Tag) {
        val ndef: Ndef? = Ndef.get(tag)
        if (ndef == null) { // not ndef tag
            lifecycleScope.launch(Dispatchers.Main){
                Toast.makeText(
                    applicationContext, "scanned tag is not NDEF tag", Toast.LENGTH_SHORT
                ).show()
            }
            return
        }

        if (!ndef.isWritable) { // not writable
            lifecycleScope.launch(Dispatchers.Main) {
                Toast.makeText(
                    applicationContext, "scanned tag is not writable tag", Toast.LENGTH_SHORT
                ).show()
            }
            return
        }

        val record: NdefRecord
        try { // create URI record from user input
            record = NdefRecord.createUri(viewModel.uistate.value.writeContent)
        } catch (e: IllegalArgumentException) { // given uri string is invalid
            lifecycleScope.launch(Dispatchers.Main){
                Toast.makeText(applicationContext, "given URL string is invalid", Toast.LENGTH_SHORT).show()
            }
            return
        }

        try {
            ndef.connect()
            ndef.writeNdefMessage(NdefMessage(record))
        } catch(e: TagLostException) { // tag leaves field
            lifecycleScope.launch(Dispatchers.Main){
                Toast.makeText(applicationContext, "lost the tag; could not write", Toast.LENGTH_SHORT).show()
            }
            return
        } catch (e: Throwable){ // unknown error
            Log.d("NFCTEST", "unknown error: ${e.message}")
        } finally {
            ndef.close()
        }

        // success
        lifecycleScope.launch(Dispatchers.Main){
            Toast.makeText(applicationContext, "wrote to tag successfully", Toast.LENGTH_SHORT).show()
        }
    }
}



data class NfcReaderUIState (
    var tabIndex: Int=0,
    var tag: Tag? = null,
    var isReadyToWrite: Boolean = false,
    var writeContent: String = ""
)

class NfcReaderViewModel: ViewModel() {
    private val _uistate = MutableStateFlow(NfcReaderUIState())
    val uistate = _uistate.asStateFlow()

    fun setTag(tag: Tag) {
        _uistate.update{ cur -> cur.copy(tag = tag)}
    }

    fun setWriteReady(value: Boolean) {
        _uistate.update {cur -> cur.copy(isReadyToWrite = value)}
    }

    fun setTabIndex(value: Int) {
        _uistate.update { cur -> cur.copy(tabIndex= value)}
    }

    fun setContent(value: String) {
        _uistate.update { cur -> cur.copy(writeContent = value)}
    }
}

// UI component
@Composable
fun TagInfoViewer(vm: NfcReaderViewModel) {
    val uistate by vm.uistate.collectAsState()
    val tag = uistate.tag

    if (tag == null) {
        Column(modifier = Modifier.padding(25.dp)) {
            Text("no tag is detected yet")
        }
        return
    }

    Column(modifier = Modifier.padding(25.dp)) {
        Text("Tag ID: ${toHex(tag.id)}")
        Text("Available Tech: ${tag.techList.joinToString(", ")}")

        if (tag.techList.contains(Ndef::class.java.name)) {
            val ndef = Ndef.get(tag)

            Text("NDEF Tag Type: ${ndef.type}")
            Text("is Writable?: ${ndef.isWritable}")

            val msg: NdefMessage? = ndef.cachedNdefMessage
            if (msg == null) {
                Text("empty tag")
                return
            }
            Text("raw NDEF message: \n ${toHex(msg.toByteArray())}")

            for (record in msg.records) {
                Text("NDEF TNF: ${record.tnf}")
                if (record.tnf in arrayOf<Short>(1, 2)) {
                    Text("NDEF type: ${record.type.toString(Charsets.US_ASCII)}")
                } else {
                    Text("NDEF type: ${toHex(record.type)}")
                }
                Text("Payload: \n ${toHex(record.payload)}")
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun TagWriter(vm: NfcReaderViewModel) {
    val uistate by vm.uistate.collectAsState()

    Column(modifier = Modifier.padding(25.dp)) {
        Row() {
            Text("URL to write")
            TextField(
                uistate.writeContent,
                { vm.setContent(it) },
                placeholder = { Text("https://example.com") }
                )
        }
        Button(
            onClick = { vm.setWriteReady(true) }
        ) {
            Text("write to tag")
        }
    }

    if (uistate.isReadyToWrite) {
        ModalBottomSheet(
            onDismissRequest = { vm.setWriteReady(false) },
        ) {
            Text("scan tag to write", modifier = Modifier.padding(25.dp))
        }
    }
}



fun toHex(bytes: ByteArray?, chunkLen: Int = 16): String {
    if (bytes == null) {
        return ""
    }
    return bytes.toList().chunked(chunkLen) {
        it.joinToString(" "){"%02x".format(it)}
    }.joinToString("\n")
}

