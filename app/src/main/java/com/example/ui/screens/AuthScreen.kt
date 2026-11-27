package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppRole
import com.example.data.PinAccount
import com.example.ui.ReShoesUiState
import com.example.ui.components.ReShoesCard
import com.example.ui.theme.AppColors
import com.example.ui.theme.AppComponentSize
import com.example.ui.theme.AppRadius
import com.example.ui.theme.AppSpacing
import com.example.ui.theme.tabular

@Composable
fun AuthScreen(
    uiState: ReShoesUiState,
    onSubmitPin: (accountId: String, rawPin: String) -> Unit,
    onClearError: () -> Unit
) {
    val activeAccounts = remember(uiState.pinAccounts) {
        uiState.pinAccounts.filter { it.active }
    }
    val managementAccounts = remember(activeAccounts) {
        activeAccounts.filter { it.appRole == AppRole.OWNER || it.appRole == AppRole.ADMIN }
    }
    val technicianAccounts = remember(activeAccounts) {
        activeAccounts.filter { it.appRole == AppRole.TECHNICIAN }
    }

    var selectedAccountId by remember { mutableStateOf<String?>(null) }
    var enteredPin by remember { mutableStateOf("") }

    LaunchedEffect(activeAccounts) {
        if (selectedAccountId == null && activeAccounts.isNotEmpty()) {
            selectedAccountId = activeAccounts.first().id
        }
    }

    LaunchedEffect(uiState.authErrorMessage) {
        if (!uiState.authErrorMessage.isNullOrBlank()) {
            enteredPin = ""
        }
    }

    val selectedAccount = activeAccounts.firstOrNull { it.id == selectedAccountId }
    val isLocked = uiState.lockoutSecondsRemaining > 0

    fun appendDigit(digit: String) {
        if (isLocked || uiState.isBusy || selectedAccount == null) return
        if (enteredPin.length >= 6) return
        onClearError()
        val next = enteredPin + digit
        enteredPin = next
        if (next.length == 6) {
            onSubmitPin(selectedAccount.id, next)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.Md, vertical = AppSpacing.Sm),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 480.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Compact Minimal Dark Brand Header
                ReShoesCard(
                    containerColor = AppColors.SurfacePrimary,
                    borderColor = AppColors.BorderDefault,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_reshoes_logo_fg_1795689523340),
                            contentDescription = "Logo ReShoes",
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(AppRadius.Lg))
                                .border(1.dp, AppColors.BorderStrong, RoundedCornerShape(AppRadius.Lg))
                        )
                        Spacer(Modifier.width(AppSpacing.Sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ReShoes Technician",
                                style = MaterialTheme.typography.titleLarge,
                                color = AppColors.TextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Akses Workshop Lokal • Autentikasi PIN 6 Digit",
                                style = MaterialTheme.typography.bodySmall,
                                color = AppColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(Modifier.height(AppSpacing.Sm))

                if (uiState.isInitializing && activeAccounts.isEmpty()) {
                    Box(
                        modifier = Modifier.padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(
                                color = AppColors.Primary,
                                trackColor = AppColors.SurfaceElevated,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.height(AppSpacing.Sm))
                            Text(
                                text = "Menyiapkan akun workshop ReShoes...",
                                color = AppColors.TextSecondary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    // 1. Account Selection Surface
                    ReShoesCard(
                        containerColor = AppColors.SurfacePrimary,
                        borderColor = AppColors.BorderDefault,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "1. Pilih Akun",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AppColors.TextPrimary
                                )
                                Text(
                                    text = "${activeAccounts.size} akun aktif",
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = AppColors.TextMuted
                                )
                            }

                            // Owner & Admin Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)
                            ) {
                                managementAccounts.forEach { acc ->
                                    AccountSelectorTile(
                                        account = acc,
                                        selected = acc.id == selectedAccountId,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("select_account_${acc.id}"),
                                        onClick = {
                                            selectedAccountId = acc.id
                                            enteredPin = ""
                                            onClearError()
                                        }
                                    )
                                }
                            }

                            Text(
                                text = "Tim Teknisi (${technicianAccounts.size})",
                                style = MaterialTheme.typography.labelMedium.tabular(),
                                color = AppColors.TextSecondary
                            )

                            // 6 Technician Accounts in compact 3x2 grid
                            technicianAccounts.chunked(3).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)
                                ) {
                                    rowItems.forEach { acc ->
                                        AccountSelectorTile(
                                            account = acc,
                                            selected = acc.id == selectedAccountId,
                                            compact = true,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("select_account_${acc.id}"),
                                            onClick = {
                                                selectedAccountId = acc.id
                                                enteredPin = ""
                                                onClearError()
                                            }
                                        )
                                    }
                                    repeat(3 - rowItems.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(AppSpacing.Sm))

                    // 2. PIN Entry & Tactile Numeric Keypad
                    ReShoesCard(
                        containerColor = AppColors.SurfacePrimary,
                        borderColor = AppColors.BorderDefault,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = "Keamanan PIN",
                                    tint = AppColors.PrimaryHover,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (selectedAccount != null)
                                        "2. PIN 6 Digit — ${selectedAccount.displayName}"
                                    else "2. Masukkan PIN 6 Digit",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AppColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(Modifier.height(14.dp))

                            // 6 PIN Indicator Dots
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.testTag("pin_dots_indicator")
                            ) {
                                repeat(6) { idx ->
                                    val filled = idx < enteredPin.length
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(if (filled) AppColors.Primary else AppColors.SurfaceSecondary)
                                            .border(
                                                width = 1.5.dp,
                                                color = if (filled) AppColors.FocusRing else AppColors.BorderStrong,
                                                shape = CircleShape
                                            )
                                    )
                                }
                            }

                            if (!uiState.authErrorMessage.isNullOrBlank()) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    color = AppColors.ErrorContainer,
                                    shape = RoundedCornerShape(AppRadius.Md),
                                    border = BorderStroke(1.dp, AppColors.Error.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = uiState.authErrorMessage,
                                        color = AppColors.Error,
                                        style = MaterialTheme.typography.bodySmall,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(14.dp))

                            val keypadRows = listOf(
                                listOf("1", "2", "3"),
                                listOf("4", "5", "6"),
                                listOf("7", "8", "9")
                            )
                            Column(
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.Xs),
                                modifier = Modifier.widthIn(max = 312.dp)
                            ) {
                                keypadRows.forEach { rowDigits ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)
                                    ) {
                                        rowDigits.forEach { digit ->
                                            PinKeypadDigitButton(
                                                digit = digit,
                                                enabled = !isLocked && !uiState.isBusy,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("pin_key_$digit"),
                                                onClick = { appendDigit(digit) }
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.Xs)
                                ) {
                                    PinKeypadActionButton(
                                        icon = Icons.Outlined.Close,
                                        contentDescription = "Bersihkan PIN",
                                        enabled = enteredPin.isNotEmpty() && !isLocked && !uiState.isBusy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pin_key_clear"),
                                        onClick = {
                                            enteredPin = ""
                                            onClearError()
                                        }
                                    )
                                    PinKeypadDigitButton(
                                        digit = "0",
                                        enabled = !isLocked && !uiState.isBusy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pin_key_0"),
                                        onClick = { appendDigit("0") }
                                    )
                                    PinKeypadActionButton(
                                        icon = Icons.AutoMirrored.Outlined.Backspace,
                                        contentDescription = "Hapus satu digit",
                                        enabled = enteredPin.isNotEmpty() && !isLocked && !uiState.isBusy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pin_key_backspace"),
                                        onClick = {
                                            if (enteredPin.isNotEmpty()) {
                                                enteredPin = enteredPin.dropLast(1)
                                            }
                                        }
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "PIN terenkripsi PBKDF2 lokal. Owner dapat memperbarui PIN akun dari Pengaturan.",
                                style = MaterialTheme.typography.labelSmall,
                                color = AppColors.TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountSelectorTile(
    account: PinAccount,
    selected: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    onClick: () -> Unit
) {
    val icon: ImageVector = when (account.appRole) {
        AppRole.OWNER -> Icons.Outlined.AdminPanelSettings
        AppRole.ADMIN -> Icons.Outlined.ManageAccounts
        else -> Icons.Outlined.Build
    }
    val containerColor = if (selected) AppColors.PrimaryTint else AppColors.SurfaceSecondary
    val borderColor = if (selected) AppColors.Primary else AppColors.BorderDefault
    val titleColor = AppColors.TextPrimary
    val subColor = if (selected) AppColors.PrimaryHover else AppColors.TextMuted

    Surface(
        shape = RoundedCornerShape(AppRadius.Lg),
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = AppComponentSize.MinTouchTarget)
            .clip(RoundedCornerShape(AppRadius.Lg))
            .clickable(onClick = onClick)
    ) {
        if (compact) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = account.accountCode,
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = subColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = account.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = titleColor,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(AppRadius.Sm))
                        .background(if (selected) AppColors.Primary else AppColors.SurfaceElevated),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = account.displayName,
                        tint = if (selected) AppColors.TextInverted else AppColors.TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = titleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = account.appRole.labelId,
                        style = MaterialTheme.typography.labelSmall,
                        color = subColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun PinKeypadDigitButton(
    digit: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(AppRadius.Lg),
        color = if (enabled) AppColors.SurfaceSecondary else AppColors.SurfacePrimary,
        border = BorderStroke(1.dp, if (enabled) AppColors.BorderDefault else AppColors.DividerSubtle),
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(AppRadius.Lg))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = digit,
                style = MaterialTheme.typography.headlineSmall.tabular(),
                color = if (enabled) AppColors.TextPrimary else AppColors.TextDisabled,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PinKeypadActionButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(AppRadius.Lg),
        color = if (enabled) AppColors.SurfaceElevated else AppColors.SurfacePrimary,
        border = BorderStroke(1.dp, if (enabled) AppColors.BorderStrong else AppColors.DividerSubtle),
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(AppRadius.Lg))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) AppColors.TextPrimary else AppColors.TextDisabled,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
