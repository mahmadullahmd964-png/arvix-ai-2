package com.arvix.app

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore

object Fb {
    fun ok(c: Context) = FirebaseApp.getApps(c).isNotEmpty()
    fun user(c: Context): FirebaseUser? = if (ok(c)) FirebaseAuth.getInstance().currentUser else null
}

@Composable fun AuthScreen(ctx: Context, onDone: () -> Unit) {
    var email by remember { mutableStateOf("") }; var pass by remember { mutableStateOf("") }; var name by remember { mutableStateOf("") }
    var register by remember { mutableStateOf(false) }; var msg by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Navy).padding(24.dp), Arrangement.Center) {
        Text("ARVIX", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Text("Your Personal AI Assistant", color = Cyan); Spacer(Modifier.height(20.dp))
        if (!Fb.ok(ctx)) { Text("Firebase is not connected. Add google-services.json to android-app/app (see README).", color = Color(0xFFFF8A80)); return }
        if (register) OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true)
        OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true)
        OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = { Text("Password (6+ chars)") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
        Text(msg, color = Color(0xFFFFCC80), modifier = Modifier.padding(vertical = 6.dp))
        Button({
            val au = FirebaseAuth.getInstance(); busy = true; msg = ""
            if (register) au.createUserWithEmailAndPassword(email.trim(), pass).addOnCompleteListener { t ->
                if (t.isSuccessful) {
                    val u = t.result.user!!
                    FirebaseFirestore.getInstance().collection("users").document(u.uid).set(mapOf("email" to email.trim(), "displayName" to name, "role" to "user", "status" to "active", "createdAt" to System.currentTimeMillis()))
                        .addOnCompleteListener { busy = false; onDone() }
                } else { busy = false; msg = t.exception?.message ?: "Failed" }
            } else au.signInWithEmailAndPassword(email.trim(), pass).addOnCompleteListener { t ->
                if (!t.isSuccessful) { busy = false; msg = t.exception?.message ?: "Failed"; return@addOnCompleteListener }
                FirebaseFirestore.getInstance().collection("users").document(t.result.user!!.uid).get().addOnCompleteListener { d ->
                    busy = false
                    if (d.result?.getString("status") == "suspended") { au.signOut(); msg = "This account is suspended. Contact the admin." } else onDone()
                }
            }
        }, Modifier.fillMaxWidth(), enabled = !busy && email.isNotBlank() && pass.length >= 6) { Text(if (register) "Create account" else "Log in") }
        TextButton({ register = !register; msg = "" }) { Text(if (register) "Have an account? Log in" else "New here? Register") }
        TextButton({ if (email.isBlank()) msg = "Enter your email first" else FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim()).addOnCompleteListener { msg = if (it.isSuccessful) "Reset email sent" else it.exception?.message ?: "Failed" } }) { Text("Forgot password?") }
    }
}

@Composable fun Orb() {
    val t = rememberInfiniteTransition(label = "orb")
    val s by t.animateFloat(0.9f, 1.1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "s")
    Box(Modifier.size(150.dp).scale(s).background(Brush.radialGradient(listOf(Cyan, Blue, Color(0xFF8B5CF6), Color.Transparent)), CircleShape))
}

@Composable fun DashboardTab(user: FirebaseUser, go: (Int) -> Unit) = Column(Modifier.fillMaxSize().padding(16.dp).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("Hello, ${user.displayName?.ifBlank { null } ?: user.email}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    Text("How can ARVIX help?", color = Cyan); Spacer(Modifier.height(20.dp)); Orb(); Spacer(Modifier.height(20.dp))
    Button({ go(2) }, Modifier.fillMaxWidth().height(64.dp)) { Text("🎤  Talk to ARVIX", fontSize = 18.sp) }
    Spacer(Modifier.height(16.dp))
    listOf("💬 AI Chat" to 1, "🕘 History" to 3, "⚙ Settings" to 4).forEach { (l, i) ->
        Card(Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { go(i) }, shape = RoundedCornerShape(16.dp)) { Text(l, Modifier.padding(18.dp), color = Color.White) }
    }
}

@Composable fun ChatTab() = Column(Modifier.fillMaxSize().padding(24.dp).statusBarsPadding(), Arrangement.Center) {
    Text("AI Chat", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Text("AI is not configured yet. Deploy the backend (backend/README) and set the server URL, then this tab will answer questions. No fake answers are shown.", color = Color.LightGray)
}

@Composable fun HistoryTab(items: List<String>) = LazyColumn(Modifier.fillMaxSize().padding(16.dp).statusBarsPadding()) {
    item { Text("History (this session)", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
    if (items.isEmpty()) item { Text("Nothing yet.", color = Color.Gray) }
    items(items.reversed()) { Text(it, color = Color.White, modifier = Modifier.padding(vertical = 4.dp)) }
}

@Composable fun SettingsTab(ctx: Context, user: FirebaseUser, loggedOut: () -> Unit, wakeOn: Boolean, setWake: (Boolean) -> Unit) = Column(Modifier.fillMaxSize().padding(16.dp).statusBarsPadding()) {
    var msg by remember { mutableStateOf("") }; var confirmDel by remember { mutableStateOf(false) }
    Text("Settings", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Text(user.email ?: "", color = Cyan, modifier = Modifier.padding(bottom = 12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text("Wake word \"ARVIX\"", color = Color.White); Text("Uses the mic continuously with a visible notification. Drains battery. Opens via a tap-to-talk notification.", color = Color.Gray, fontSize = 11.sp) }
        Switch(wakeOn, setWake)
    }
    Text(msg, color = Color(0xFFFFCC80))
    Button({ FirebaseAuth.getInstance().signOut(); loggedOut() }, Modifier.fillMaxWidth().padding(top = 12.dp)) { Text("Log out") }
    OutlinedButton({ confirmDel = true }, Modifier.fillMaxWidth()) { Text("Delete my account", color = Color(0xFFFF8A80)) }
    if (confirmDel) AlertDialog({ confirmDel = false }, title = { Text("Delete account?") }, text = { Text("This permanently deletes your login and profile.") },
        confirmButton = { TextButton({
            confirmDel = false; val u = user
            FirebaseFirestore.getInstance().collection("users").document(u.uid).delete().addOnCompleteListener {
                u.delete().addOnCompleteListener { t -> if (t.isSuccessful) loggedOut() else msg = "Log in again, then retry (Firebase needs a recent login). ${t.exception?.message ?: ""}" }
            } }) { Text("Delete") } },
        dismissButton = { TextButton({ confirmDel = false }) { Text("Cancel") } })
}
