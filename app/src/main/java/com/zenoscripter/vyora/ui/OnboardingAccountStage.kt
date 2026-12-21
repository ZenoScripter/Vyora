package com.zenoscripter.vyora.ui

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.zenoscripter.vyora.social.AccountService
import kotlinx.coroutines.launch

/** Step 6 of onboarding: sign up, sign in, or Google. Optional, see "Lanjut tanpa akun". */
@Composable
internal fun SetupAccountStage(onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val activity = LocalContext.current as Activity
    var register by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun attempt(block: suspend () -> Unit) = scope.launch {
        busy = true; error = null
        runCatching { block() }.onSuccess { onDone() }.onFailure { error = it.message ?: "Gagal masuk" }
        busy = false
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Text(if (register) "Buat akun" else "Masuk", style = androidx.compose.material3.MaterialTheme.typography.headlineSmall)
        Text("Simpan profil, teman, dan obrolanmu. Bisa juga dilewati.", modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, modifier = Modifier.padding(top = 8.dp)) }
        Spacer(Modifier.height(14.dp))
        Button(onClick = { attempt { if (register) AccountService.signUp(email, password) else AccountService.signIn(email, password) } },
            enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            if (busy) CircularProgressIndicator(Modifier.height(20.dp)) else Text(if (register) "Daftar" else "Masuk")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { attempt { AccountService.signInWithGoogle(activity) } }, enabled = !busy,
            modifier = Modifier.fillMaxWidth()) { Text("Lanjut dengan Google") }
        TextButton(onClick = { register = !register }) {
            Text(if (register) "Sudah punya akun? Masuk" else "Belum punya akun? Daftar")
        }
    }
}
