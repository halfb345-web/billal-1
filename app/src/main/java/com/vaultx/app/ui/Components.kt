package com.vaultx.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaultx.app.R
import com.vaultx.app.vault.CredentialType

@Composable
fun VaultLogo(icon: ImageVector = Icons.Filled.Shield, size: Int = 88) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size.dp)
                .background(Brush.radialGradient(listOf(Violet.copy(alpha = 0.35f), Ink)), CircleShape)
                .border(1.5.dp, Brush.sweepGradient(listOf(Gold, GoldSoft, Gold)), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = Gold, modifier = Modifier.size((size * 0.5f).dp))
        }
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.app_name),
            color = Gold,
            fontSize = 30.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 6.sp,
        )
        Text(stringResource(R.string.tagline), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
    }
}

@Composable
fun CredentialTypePicker(selected: CredentialType, onSelect: (CredentialType) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CredentialType.entries.forEach { type ->
            FilterChip(
                selected = type == selected,
                onClick = { onSelect(type) },
                label = { Text(stringResource(if (type == CredentialType.PIN) R.string.pin else R.string.password)) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Gold,
                    selectedLabelColor = Ink,
                ),
            )
        }
    }
}

/** PIN fields accept digits only (max 8); password fields accept any text. */
@Composable
fun CodeField(
    value: String,
    onValueChange: (String) -> Unit,
    type: CredentialType,
    label: String,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            onValueChange(if (type == CredentialType.PIN) input.filter(Char::isDigit).take(8) else input.take(128))
        },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (type == CredentialType.PIN) KeyboardType.NumberPassword else KeyboardType.Password,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onAny = { onDone() }),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Gold,
            focusedLabelColor = Gold,
            cursorColor = Gold,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun ErrorText(message: String?) {
    if (message != null) {
        Text(
            message,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

/** Returns an error string resource id, or null when valid. */
fun validateNewCode(type: CredentialType, code: String, confirm: String): Int? = when {
    type == CredentialType.PIN && (code.length !in 4..8 || !code.all(Char::isDigit)) -> R.string.err_pin_format
    type == CredentialType.PASSWORD && code.length < 8 -> R.string.err_password_short
    code != confirm -> R.string.err_mismatch
    else -> null
}
