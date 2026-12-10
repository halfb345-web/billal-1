package com.vaultx.app.ui

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.vaultx.app.BuildConfig
import com.vaultx.app.R
import com.vaultx.app.vault.CredentialType
import com.vaultx.app.vault.VaultManager
import kotlinx.coroutines.launch
import java.util.Date

@Composable
fun HomeScreen(vault: VaultManager, onOpenSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        VaultLogo(icon = Icons.Filled.VerifiedUser)
        Spacer(Modifier.height(24.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.VerifiedUser, null, tint = Gold)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.status_open))
            }
        }
        Spacer(Modifier.height(16.dp))
        ActionCard(Icons.Filled.Security, stringResource(R.string.security_settings), onOpenSettings)
        Spacer(Modifier.height(12.dp))
        ActionCard(Icons.Filled.Lock, stringResource(R.string.lock_now), vault::lock)
        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(R.string.stage_note),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun ActionCard(icon: ImageVector, title: String, onClick: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Gold, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(14.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
fun SettingsScreen(vault: VaultManager, activity: FragmentActivity, onBack: () -> Unit, onChangeCode: () -> Unit) {
    val context = LocalContext.current
    val canBiometric = remember { Biometric.isAvailable(context) }
    var biometricOn by remember { mutableStateOf(vault.isBiometricEnabled) }
    var autoLock by remember { mutableIntStateOf(vault.autoLockSeconds) }
    var log by remember { mutableStateOf(vault.failureLog) }
    var bioError by remember { mutableStateOf<String?>(null) }
    val enrollTitle = stringResource(R.string.fingerprint_enroll_title)
    val cancel = stringResource(R.string.cancel)

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        TopBar(stringResource(R.string.settings), onBack)

        Section(stringResource(R.string.change_code)) {
            TextButton(onClick = onChangeCode) { Text(stringResource(R.string.change_code), color = Gold) }
        }

        Section(stringResource(R.string.fingerprint)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (canBiometric) stringResource(R.string.unlock_with_fingerprint)
                    else stringResource(R.string.fingerprint_unavailable),
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = biometricOn,
                    enabled = canBiometric || biometricOn,
                    colors = SwitchDefaults.colors(checkedTrackColor = Gold, checkedThumbColor = Ink),
                    onCheckedChange = { wanted ->
                        bioError = null
                        if (!wanted) {
                            vault.disableBiometric()
                            biometricOn = false
                        } else {
                            val cipher = runCatching { vault.biometricEnrollCipher() }.getOrElse {
                                bioError = it.message
                                return@Switch
                            }
                            Biometric.authenticate(activity, enrollTitle, cancel, cipher,
                                onSuccess = {
                                    runCatching { vault.completeBiometricEnroll(it) }
                                        .onSuccess { biometricOn = true }
                                        .onFailure { e -> bioError = e.message }
                                },
                                onError = { msg -> bioError = msg },
                            )
                        }
                    },
                )
            }
            ErrorText(bioError?.takeIf { it.isNotBlank() })
        }

        Section(stringResource(R.string.auto_lock)) {
            listOf(
                0 to R.string.auto_lock_now,
                30 to R.string.auto_lock_30s,
                60 to R.string.auto_lock_1m,
                300 to R.string.auto_lock_5m,
            ).forEach { (seconds, label) ->
                Row(
                    Modifier.fillMaxWidth().clickable { autoLock = seconds; vault.autoLockSeconds = seconds },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = autoLock == seconds,
                        onClick = { autoLock = seconds; vault.autoLockSeconds = seconds },
                        colors = RadioButtonDefaults.colors(selectedColor = Gold),
                    )
                    Text(stringResource(label))
                }
            }
        }

        Section(stringResource(R.string.failed_attempts)) {
            if (log.isEmpty()) {
                Text(stringResource(R.string.no_failed_attempts), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                log.take(20).forEach { at ->
                    Text(
                        DateFormat.getMediumDateFormat(context).format(Date(at)) + "  " +
                            DateFormat.getTimeFormat(context).format(Date(at)),
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
                TextButton(onClick = { vault.clearFailureLog(); log = emptyList() }) {
                    Text(stringResource(R.string.clear_log), color = Gold)
                }
            }
        }

        Section(stringResource(R.string.about)) {
            Text(stringResource(R.string.about_text, BuildConfig.VERSION_NAME), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ChangeCodeScreen(vault: VaultManager, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val currentType = vault.credentialType
    var current by remember { mutableStateOf("") }
    var newType by remember { mutableStateOf(currentType) }
    var code by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }

    fun submit() {
        if (busy) return
        error = validateNewCode(newType, code, confirm)
        if (error != null) return
        busy = true
        val old = current.toCharArray()
        val new = code.toCharArray()
        scope.launch {
            val ok = try { vault.changeCredential(old, new, newType) } finally {
                old.fill('\u0000'); new.fill('\u0000'); busy = false
            }
            if (ok) { done = true; current = ""; code = ""; confirm = "" } else error = R.string.err_current_wrong
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        TopBar(stringResource(R.string.change_code), onDone)
        Spacer(Modifier.height(12.dp))
        CodeField(current, { current = it }, currentType, stringResource(R.string.current_code), ImeAction.Next)
        Spacer(Modifier.height(18.dp))
        Text(stringResource(R.string.new_code_type))
        Spacer(Modifier.height(6.dp))
        CredentialTypePicker(newType) { newType = it; code = ""; confirm = "" }
        Spacer(Modifier.height(10.dp))
        CodeField(code, { code = it }, newType, stringResource(R.string.new_code), ImeAction.Next)
        Spacer(Modifier.height(10.dp))
        CodeField(confirm, { confirm = it }, newType, stringResource(R.string.confirm), onDone = ::submit)
        ErrorText(error?.let { stringResource(it) })
        if (done) Text(stringResource(R.string.code_changed), color = Gold, modifier = Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(18.dp))
        GoldButton(stringResource(R.string.save), busy, ::submit, enabled = current.isNotEmpty())
    }
}

@Composable
private fun TopBar(title: String, onBack: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), tint = Gold)
        }
        Text(title, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = Gold, style = MaterialTheme.typography.titleSmall)
            HorizontalDivider(color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(vertical = 6.dp))
            content()
        }
    }
}
