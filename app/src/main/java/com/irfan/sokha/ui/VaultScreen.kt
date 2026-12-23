package com.irfan.sokha.ui

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.irfan.sokha.assistant.SokhaEngine
import com.irfan.sokha.vault.OtpReader
import com.irfan.sokha.vault.TotpGenerator
import com.irfan.sokha.vault.VaultLogin
import com.irfan.sokha.vault.VaultProfile
import com.irfan.sokha.vault.VaultStore

@Composable
fun VaultScreen(engine: SokhaEngine, lang: String) {
    val context = LocalContext.current
    val store = remember { VaultStore(context) }
    var unlocked by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf(store.loadProfile()) }
    var logins by remember { mutableStateOf(store.logins()) }
    var site by remember { mutableStateOf("") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var totp by remember { mutableStateOf("") }
    var otpResult by remember { mutableStateOf("") }
    var totpResult by remember { mutableStateOf("") }

    fun unlock() {
        val activity = context as? FragmentActivity
        if (activity == null) { unlocked = true; return }
        val bm = BiometricManager.from(context)
        if (bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL) != BiometricManager.BIOMETRIC_SUCCESS) {
            unlocked = true
            return
        }
        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                unlocked = true
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(if (lang == "en") "Unlock vault" else "ভল্ট আনলক করুন")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(info)
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (lang == "en") "Secure vault" else "সিকিউর ভল্ট", fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        if (!unlocked) {
            Button(onClick = { unlock() }) { Text(if (lang == "en") "Unlock" else "আনলক করুন") }
            return@Column
        }
        Text(if (lang == "en") "Profile" else "প্রোফাইল", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        OutlinedTextField(value = profile.name, onValueChange = { profile = profile.copy(name = it) }, label = { Text(if (lang == "en") "Name" else "নাম") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = profile.phone, onValueChange = { profile = profile.copy(phone = it) }, label = { Text(if (lang == "en") "Phone" else "ফোন") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = profile.email, onValueChange = { profile = profile.copy(email = it) }, label = { Text(if (lang == "en") "Email" else "ইমেইল") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = profile.address, onValueChange = { profile = profile.copy(address = it) }, label = { Text(if (lang == "en") "Address" else "ঠিকানা") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = profile.dob, onValueChange = { profile = profile.copy(dob = it) }, label = { Text(if (lang == "en") "Date of birth" else "জন্মতারিখ") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = { store.saveProfile(profile) }) { Text(if (lang == "en") "Save profile" else "প্রোফাইল সেভ করুন") }

        Spacer(Modifier.height(8.dp))
        Text(if (lang == "en") "Per-site logins" else "সাইট লগইন", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        OutlinedTextField(value = site, onValueChange = { site = it }, label = { Text(if (lang == "en") "Site/app" else "সাইট/অ্যাপ") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text(if (lang == "en") "Username" else "ইউজারনেম") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text(if (lang == "en") "Password" else "পাসওয়ার্ড") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = totp, onValueChange = { totp = it }, label = { Text(if (lang == "en") "TOTP secret (optional)" else "TOTP সিক্রেট (ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth())
        Button(onClick = {
            if (site.isNotBlank()) {
                store.saveLogin(VaultLogin(site, user, pass, totp))
                logins = store.logins()
                site = ""; user = ""; pass = ""; totp = ""
            }
        }) { Text(if (lang == "en") "Save login" else "লগইন সেভ করুন") }

        logins.forEach { l ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(10.dp)) {
                    Text(l.site, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Text(l.username, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { store.deleteLogin(l.site); logins = store.logins() }) {
                            Text(if (lang == "en") "Delete" else "মুছুন")
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(if (lang == "en") "OTP tools" else "OTP টুল", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { otpResult = OtpReader.readLatestCode(context) ?: (if (lang == "en") "No code" else "কোড পাওয়া যায়নি") }) {
                Text(if (lang == "en") "Read SMS code" else "SMS কোড পড়ুন")
            }
            Button(onClick = {
                val secret = logins.firstOrNull()?.totpSecret.orEmpty()
                totpResult = if (secret.isNotBlank()) TotpGenerator.generate(secret) else (if (lang == "en") "No secret" else "সিক্রেট নেই")
            }) {
                Text(if (lang == "en") "Generate TOTP" else "TOTP বানান")
            }
        }
        if (otpResult.isNotBlank()) Text("OTP: $otpResult")
        if (totpResult.isNotBlank()) Text("TOTP: $totpResult")

        Text(
            if (lang == "en")
                "Sokha fills forms from this vault only. It never guesses passwords. Captcha pages are left for you to tap."
            else
                "সখা শুধু এই ভল্ট থেকে ফর্ম পূরণ করে। পাসওয়ার্ড কখনও অনুমান করে না। ক্যাপচা পাতা আপনি ট্যাপ করবেন।",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}