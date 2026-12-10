package com.vaultx.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.vaultx.app.R
import com.vaultx.app.vault.CredentialType
import com.vaultx.app.vault.UnlockResult
import com.vaultx.app.vault.VaultManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SetupScreen(vault: VaultManager) {
    val scope = rememberCoroutineScope()
    var type by rememberSaveable { mutableStateOf(CredentialType.PIN) }
    var code by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun submit() {
        if (busy) return
        error = validateNewCode(type, code, confirm)
        if (error != null) return
        busy = true
        val secret = code.toCharArray()
        scope.launch {
            try {
                vault.setUp(secret, type)
            } finally {
                secret.fill('\u0000')
                busy = false
            }
        }
    }

    ScreenColumn {
        VaultLogo()
        Spacer(Modifier.height(28.dp))
        Text(stringResource(R.string.setup_title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(R.string.setup_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        CredentialTypePicker(type) { type = it; code = ""; confirm = ""; error = null }
        Spacer(Modifier.height(12.dp))
        CodeField(
            code, { code = it }, type,
            stringResource(if (type == CredentialType.PIN) R.string.enter_pin else R.string.enter_password),
            imeAction = ImeAction.Next,
        )
        Spacer(Modifier.height(10.dp))
        CodeField(confirm, { confirm = it }, type, stringResource(R.string.confirm), onDone = ::submit)
        ErrorText(error?.let { stringResource(it) })
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.setup_warning),
            color = Gold,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(18.dp))
        GoldButton(stringResource(R.string.create_vault), busy, ::submit)
    }
}

@Composable
fun LockScreen(vault: VaultManager, activity: FragmentActivity) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val type = vault.credentialType
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var lockedUntil by remember { mutableLongStateOf(0L) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val biometricOn = vault.isBiometricEnabled && Biometric.isAvailable(context)

    val wrongFmt = stringResource(R.string.err_wrong)
    val keyLost = stringResource(R.string.err_key_lost)
    val fpTitle = stringResource(R.string.fingerprint_title)
    val useCode = stringResource(R.string.use_code)
    val fpReset = stringResource(R.string.fingerprint_reset)

    LaunchedEffect(lockedUntil) {
        while (System.currentTimeMillis() < lockedUntil) {
            now = System.currentTimeMillis()
            delay(500)
        }
        now = System.currentTimeMillis()
    }

    fun tryBiometric() {
        val cipher = vault.biometricUnlockCipher()
        if (cipher == null) {
            error = fpReset
            return
        }
        Biometric.authenticate(activity, fpTitle, useCode, cipher,
            onSuccess = { if (!vault.completeBiometricUnlock(it)) error = fpReset },
            onError = { msg -> if (msg.isNotBlank()) error = msg },
        )
    }

    fun submit() {
        if (busy || code.isEmpty()) return
        busy = true
        error = null
        val secret = code.toCharArray()
        scope.launch {
            val result = try { vault.unlock(secret) } finally { secret.fill('\u0000') }
            busy = false
            code = ""
            when (result) {
                UnlockResult.Success -> Unit
                is UnlockResult.Wrong -> error = wrongFmt.format(result.attemptsLeft)
                is UnlockResult.LockedOut -> lockedUntil = result.untilMillis
                UnlockResult.KeyLost -> error = keyLost
            }
        }
    }

    LaunchedEffect(Unit) { if (biometricOn) tryBiometric() }

    val secondsLeft = ((lockedUntil - now + 999) / 1000).coerceAtLeast(0)
    val lockedOut = secondsLeft > 0

    ScreenColumn {
        VaultLogo(icon = Icons.Filled.Lock)
        Spacer(Modifier.height(36.dp))
        CodeField(
            code, { code = it }, type,
            stringResource(if (type == CredentialType.PIN) R.string.pin else R.string.password),
            onDone = ::submit,
        )
        ErrorText(if (lockedOut) stringResource(R.string.err_locked_out, secondsLeft.toInt()) else error)
        Spacer(Modifier.height(18.dp))
        GoldButton(stringResource(R.string.unlock), busy, ::submit, enabled = !lockedOut && code.isNotEmpty())
        if (biometricOn) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = ::tryBiometric,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(Icons.Filled.Fingerprint, null, tint = Gold)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.unlock_with_fingerprint), color = Gold)
            }
        }
    }
}

@Composable
fun ScreenColumn(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) { content() }
}

@Composable
fun GoldButton(text: String, busy: Boolean, onClick: () -> Unit, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink),
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        if (busy) CircularProgressIndicator(color = Ink, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        else Text(text, style = MaterialTheme.typography.titleMedium)
    }
}
