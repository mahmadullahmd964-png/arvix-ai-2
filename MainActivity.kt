package com.arvix.app

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import com.google.firebase.firestore.FirebaseFirestore
import androidx.compose.ui.platform.LocalContext

val Navy = Color(0xFF050816); val Cyan = Color(0xFF22D3EE); val Blue = Color(0xFF3B82F6)

class MainActivity : ComponentActivity() {
    private lateinit var voice: VoiceEngine
    private var ready by mutableStateOf(0)
    private val hist = mutableStateListOf<String>()
    private var wake by mutableStateOf(false)
    override fun onStart() { super.onStart(); WakeService.paused = true }
    override fun onStop() { WakeService.paused = false; super.onStop() }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); if (intent.getBooleanExtra("wake", false)) wake = true }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        voice = VoiceEngine(this) { ready++ }
        wake = intent.getBooleanExtra("wake", false)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Cyan, background = Navy, surface = Navy)) { Root() } }
    }
    override fun onDestroy() { voice.release(); super.onDestroy() }

    @Composable fun Root() {
        var splash by remember { mutableStateOf(true) }
        LaunchedEffect(Unit) { delay(2500); splash = false }
        var user by remember { mutableStateOf(Fb.user(this)) }
        if (splash) Splash()
        else if (user == null) AuthScreen(this) { user = Fb.user(this) }
        else MainTabs(user!!) { user = null }
    }

    @Composable fun MainTabs(user: com.google.firebase.auth.FirebaseUser, out: () -> Unit) {
        var tab by remember { mutableStateOf(0) }
        var wakeOn by remember { mutableStateOf(false) }
        val notif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        // Server-side suspension check on every app start
        LaunchedEffect(user.uid) {
            FirebaseFirestore.getInstance().collection("users").document(user.uid).get().addOnSuccessListener { d ->
                if (d.getString("status") == "suspended") { com.google.firebase.auth.FirebaseAuth.getInstance().signOut(); out() }
            }
        }
        LaunchedEffect(wake) { if (wake) tab = 2 }
        Scaffold(containerColor = Navy, bottomBar = {
            NavigationBar(containerColor = Color(0xFF0B1230)) {
                listOf("🏠" to "Home", "💬" to "AI Chat", "🎤" to "Voice", "🕘" to "History", "⚙" to "Settings").forEachIndexed { i, (e, l) ->
                    NavigationBarItem(tab == i, { tab = i }, { Text(e) }, label = { Text(l, fontSize = 10.sp) })
                }
            }
        }) { pad ->
            Box(Modifier.padding(pad).fillMaxSize().background(Navy)) {
                when (tab) {
                    0 -> DashboardTab(user) { tab = it }
                    1 -> ChatTab()
                    2 -> Home()
                    3 -> HistoryTab(hist)
                    else -> SettingsTab(this@MainActivity, user, out, wakeOn) { on ->
                        wakeOn = on
                        if (on) { notif.launch(Manifest.permission.POST_NOTIFICATIONS); androidx.core.content.ContextCompat.startForegroundService(this@MainActivity, Intent(this@MainActivity, WakeService::class.java)) }
                        else stopService(Intent(this@MainActivity, WakeService::class.java))
                    }
                }
            }
        }
    }

    @Composable fun Splash() = Column(Modifier.fillMaxSize().background(Navy), Arrangement.Center, Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.arvix_logo), "ARVIX logo", Modifier.size(200.dp))
        Spacer(Modifier.height(20.dp))
        Text("ARVIX", fontSize = 36.sp, fontWeight = FontWeight.Bold, color = Color.White, letterSpacing = 6.sp)
        Spacer(Modifier.height(8.dp))
        Text("Created by MAHMADULLAH", fontSize = 14.sp, color = Cyan)
    }

    @Composable fun Home() {
        val ctx = this
        var mode by remember { mutableStateOf<Lang?>(null) } // null = Auto
        var last by remember { mutableStateOf(Lang.EN) }
        var input by remember { mutableStateOf("") }
        var status by remember { mutableStateOf("Idle") }
        val log = hist
        var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
        var pendingText by remember { mutableStateOf("") }
        var micPending by remember { mutableStateOf<Lang?>(null) }
        val speed = 1f
        ready // recompose when TTS is ready

        fun say(t: String) { log.add("ARVIX: $t"); if (!voice.speak(t, speed)) { val l = detectLang(t); log.add("(No ${l.label} voice installed — text only. ${l.installHint})") } }

        fun handle(text: String) {
            if (text.isBlank()) return
            val l = mode ?: detectLang(text); last = l
            log.add("You [${l.label}]: $text"); status = "Thinking"
            when (val c = CommandParser.parse(text)) {
                is Cmd.OpenApp -> say(Actions.openApp(ctx, c.pkg))
                is Cmd.Flashlight -> say(Actions.flashlight(ctx))
                is Cmd.Battery -> say("Battery ${Actions.battery(ctx)}")
                is Cmd.Search -> { Actions.search(ctx, c.q); say("Searching.") }
                is Cmd.Call -> {
                    val hit = Actions.findContact(ctx, c.name)
                    if (hit == null) say("No contact found for ${c.name}, or contacts permission is off.")
                    else { pendingText = "Call ${hit.name} (${hit.number})?"; pending = { Actions.dial(ctx, hit.number) } }
                }
                is Cmd.WhatsApp -> {
                    val hit = Actions.findContact(ctx, c.name)
                    if (hit == null) say("No contact found for ${c.name}.")
                    else { pendingText = "Open WhatsApp chat with ${hit.name}? You will press send yourself."; pending = { Actions.whatsapp(ctx, hit.number, c.message) } }
                }
                is Cmd.Ask -> say("AI chat is not configured yet. Connect your backend AI API to answer general questions.")
            }
            status = "Idle"
        }

        fun startMic(l: Lang) {
            status = "Listening (${l.label})"
            voice.listen(l, { r -> runOnUiThread { handle(r) } }, { e -> runOnUiThread { log.add(e); status = "Idle" } }, { p -> runOnUiThread { input = p } })
        }
        val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            if (ok) micPending?.let { startMic(it) } else log.add("Microphone permission denied. Type commands instead.")
        }
        val contactPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
        fun mic(l: Lang) { micPending = l; micPerm.launch(Manifest.permission.RECORD_AUDIO) }

        LaunchedEffect(wake) { if (wake) { wake = false; mic(mode ?: last) } }
        pending?.let {
            AlertDialog(onDismissRequest = { pending = null }, title = { Text("Confirm") }, text = { Text(pendingText) },
                confirmButton = { TextButton({ it(); pending = null }) { Text("Yes") } },
                dismissButton = { TextButton({ pending = null }) { Text("Cancel") } })
        }

        Column(Modifier.fillMaxSize().background(Navy).padding(16.dp).statusBarsPadding()) {
            Text("ARVIX", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text("Status: $status", color = Cyan, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(mode == null, { mode = null }, { Text("Auto") })
                Lang.values().forEach { l -> FilterChip(mode == l, { mode = l }, { Text(l.label) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Type or speak a command") }, singleLine = true)
                Button({ handle(input); input = "" }) { Text("Go") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ mic(mode ?: last) }) { Text("🎤 Speak") }
                OutlinedButton({ voice.stopSpeaking() }) { Text("Stop") }
                OutlinedButton({ contactPerm.launch(Manifest.permission.READ_CONTACTS) }) { Text("Contacts") }
            }
            if (mode == null) Text("Auto: Android can't detect language before you speak, so the mic uses the last detected language (${last.label}). Replies follow the script of what is recognised.", fontSize = 11.sp, color = Color.Gray)
            Text("Voice test (each language separately)", color = Color.White, modifier = Modifier.padding(top = 8.dp))
            val samples = mapOf(Lang.EN to "ARVIX, open WhatsApp.", Lang.BN to "আরভিক্স, হোয়াটসঅ্যাপ খোলো।", Lang.HI to "आरविक्स, व्हाट्सऐप खोलो।")
            Lang.values().forEach { l ->
                val v = voice.hasVoice(l)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${l.label}: voice ${if (v) "✅" else "❌"}", Modifier.width(120.dp), color = Color.White, fontSize = 13.sp)
                    OutlinedButton({
                        if (!voice.speak(samples[l]!!, speed, l)) { log.add("No ${l.label} voice. ${l.installHint}"); startActivity(Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)) }
                    }) { Text("Test voice", fontSize = 12.sp) }
                    OutlinedButton({ mic(l) }) { Text("Test mic", fontSize = 12.sp) }
                }
            }
            LazyColumn(Modifier.weight(1f).padding(top = 8.dp)) { items(log.reversed()) { Text(it, color = Color.White, modifier = Modifier.padding(vertical = 3.dp)) } }
        }
    }
}
