package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Api
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SaveAlt
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.CustomApiAuthType
import com.example.model.CustomApiConfig
import com.example.model.CustomApiMode
import com.example.model.CustomApiTestState
import com.example.model.CustomApiUrlHelper
import com.example.ui.components.PulsingLiveDot
import com.example.ui.theme.LocalFinancialColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

@Composable
fun SettingsScreen(
    customApiConfig: CustomApiConfig,
    customApiTestState: CustomApiTestState,
    refreshSeconds: Int,
    darkThemeEnabled: Boolean,
    backgroundAlertsEnabled: Boolean,
    useSandboxMode: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    isGuestUser: Boolean,
    isLocalOnlyMode: Boolean,
    offlineGoogleBypass: Boolean,
    isSigningIn: Boolean,
    authActionMessage: String?,
    syncErrorMessage: String?,
    backupStatusMessage: String?,
    onTestCustomApi: (CustomApiConfig) -> Unit,
    onSaveCustomApi: (CustomApiConfig) -> Unit,
    onResetCustomApi: () -> Unit,
    onClearCustomApiTestState: () -> Unit,
    onSelectRefreshInterval: (Int) -> Unit,
    onToggleTheme: (Boolean) -> Unit,
    onToggleBackgroundAlerts: (Boolean) -> Unit,
    onSwitchToSandbox: () -> Unit,
    onRetryLive: () -> Unit,
    onDismissSyncError: () -> Unit,
    onToggleOfflineGoogleBypass: (Boolean) -> Unit,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onDismissBackupStatus: () -> Unit,
    onBuildJournalCsv: () -> String,
    onBuildPortfoliosCsv: () -> String,
    onBuildFullBackupJson: () -> String,
    onImportFullBackupJson: (String) -> Unit,
    modifier: Modifier = Modifier,
    simpleUiMode: Boolean = false,
    onToggleSimpleUiMode: (Boolean) -> Unit = {}
) {
    val fin = LocalFinancialColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draftMode by remember(customApiConfig) { mutableStateOf(customApiConfig.mode) }
    var draftUrl by remember(customApiConfig) { mutableStateOf(customApiConfig.url) }
    var draftAuthType by remember(customApiConfig) { mutableStateOf(customApiConfig.authType) }
    var draftHeaderName by remember(customApiConfig) {
        mutableStateOf(
            customApiConfig.headerOrParamName.ifBlank { customApiConfig.authType.defaultHeaderOrParam }
        )
    }
    var draftApiKey by remember(customApiConfig) { mutableStateOf(customApiConfig.apiKey) }
    var draftDisplayName by remember(customApiConfig) { mutableStateOf(customApiConfig.displayName) }
    var showApiKeyPlain by remember { mutableStateOf(false) }

    LaunchedEffect(customApiConfig) {
        draftMode = customApiConfig.mode
        draftUrl = customApiConfig.url
        draftAuthType = customApiConfig.authType
        draftHeaderName = customApiConfig.headerOrParamName.ifBlank { customApiConfig.authType.defaultHeaderOrParam }
        draftApiKey = customApiConfig.apiKey
        draftDisplayName = customApiConfig.displayName
    }

    var permissionDeniedNote by remember { mutableStateOf(false) }
    var localBackupToast by remember { mutableStateOf<String?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            permissionDeniedNote = false
            onToggleBackgroundAlerts(true)
        } else {
            permissionDeniedNote = true
            onToggleBackgroundAlerts(false)
        }
    }

    val journalCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = onBuildJournalCsv()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(StandardCharsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            localBackupToast = if (ok) "خروجی اکسل ژورنال معاملات ذخیره شد." else "خطا در ذخیره فایل CSV."
        }
    }

    val portfoliosCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = onBuildPortfoliosCsv()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(StandardCharsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            localBackupToast = if (ok) "خروجی اکسل سبدهای سرمایه‌گذاری ذخیره شد." else "خطا در ذخیره فایل CSV."
        }
    }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val content = onBuildFullBackupJson()
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(StandardCharsets.UTF_8))
                    }
                    true
                }.getOrDefault(false)
            }
            localBackupToast = if (ok) "فایل پشتیبان کامل (JSON) با موفقیت ذخیره شد." else "خطا در ذخیره فایل پشتیبان."
        }
    }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(StandardCharsets.UTF_8)?.use { it.readText() }
                }.getOrNull()
            }
            if (!raw.isNullOrBlank()) {
                onImportFullBackupJson(raw)
            } else {
                localBackupToast = "امکان خواندن فایل پشتیبان انتخاب‌شده وجود نداشت."
            }
        }
    }

    val draftConfig = CustomApiConfig(
        mode = draftMode,
        url = draftUrl.trim(),
        authType = draftAuthType,
        headerOrParamName = draftHeaderName.trim(),
        apiKey = draftApiKey.trim(),
        displayName = draftDisplayName.trim()
    )
    val isUrlValidForDraft = draftMode == CustomApiMode.OFFICIAL_TSETMC ||
        CustomApiUrlHelper.isValidHttpUrl(draftUrl)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header
        item(contentType = "settings_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(fin.brandHeader, fin.brandHeaderEnd)
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "تنظیمات و اتصال API شخصی",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 2,
                                lineHeight = 22.sp
                            )
                            Text(
                                text = "مدیریت منبع داده، APIهای عمومی/اختصاصی و حساب کاربری",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 2,
                                lineHeight = 18.sp
                            )
                        }
                    }

                    val activeSourceLabel = when {
                        useSandboxMode -> "حالت آفلاین"
                        customApiConfig.isCustomActive -> "API شخصی"
                        else -> "TSETMC رسمی"
                    }
                    val activeSourceColor = when {
                        useSandboxMode -> Color(0xFFFACC15)
                        customApiConfig.isCustomActive -> Color(0xFF38BDF8)
                        else -> Color(0xFF4ADE80)
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, activeSourceColor.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PulsingLiveDot(color = activeSourceColor, active = !useSandboxMode, size = 8.dp)
                        Text(
                            text = activeSourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        if (!syncErrorMessage.isNullOrBlank()) {
            item(contentType = "sync_error") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(fin.bearishContainer)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = syncErrorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = fin.bearish,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissSyncError) {
                            Text("بستن", color = fin.bearish)
                        }
                    }
                    if (!isLocalOnlyMode && !isGuestUser) {
                        TextButton(
                            onClick = { onToggleOfflineGoogleBypass(true) },
                            modifier = Modifier.testTag("switch_offline_google_banner_button")
                        ) {
                            Text("فعال‌سازی حالت بدون گوگل (اینترنت ملی)", color = fin.blueAccent)
                        }
                    }
                }
            }
        }

        // Personal & Public Custom API Card
        item(contentType = "custom_api_card") {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (customApiConfig.isCustomActive) 1.5.dp else 1.dp,
                        color = if (customApiConfig.isCustomActive) fin.blueAccent else fin.border,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                    .testTag("custom_api_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(fin.cyanAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Api,
                                    contentDescription = null,
                                    tint = fin.cyanAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "تنظیمات API شخصی و عمومی",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "دریافت داده بازار از سرور اختصاصی، پروکسی یا سرویس‌های عمومی",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Mode Selection
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CustomApiMode.entries.forEach { modeOption ->
                            val selected = draftMode == modeOption
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) fin.blueSurface
                                        else MaterialTheme.colorScheme.surfaceContainer
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) fin.blueAccent else fin.border,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        draftMode = modeOption
                                        onClearCustomApiTestState()
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                                    .testTag("custom_api_mode_${modeOption.name.lowercase()}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = {
                                        draftMode = modeOption
                                        onClearCustomApiTestState()
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = modeOption.titleFa,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Text(
                                        text = modeOption.subtitleFa,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = draftMode != CustomApiMode.OFFICIAL_TSETMC) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = draftDisplayName,
                                onValueChange = { draftDisplayName = it },
                                label = { Text("نام نمایشی (اختیاری)") },
                                placeholder = { Text("مثلاً: سرویس بورس شخصی من", style = MaterialTheme.typography.bodySmall) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_api_name_input")
                            )

                            OutlinedTextField(
                                value = draftUrl,
                                onValueChange = {
                                    draftUrl = it
                                    onClearCustomApiTestState()
                                },
                                label = {
                                    Text(
                                        if (draftMode == CustomApiMode.TSETMC_PROXY_BASE) {
                                            "آدرس پایه پروکسی / آینه (Base URL)"
                                        } else {
                                            "آدرس کامل API خروجی JSON"
                                        }
                                    )
                                },
                                placeholder = {
                                    Text(
                                        text = if (draftMode == CustomApiMode.TSETMC_PROXY_BASE) {
                                            "https://my-tsetmc-proxy.example.com/"
                                        } else {
                                            "https://api.example.com/v1/market/symbols"
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                },
                                leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                                trailingIcon = {
                                    if (draftUrl.isNotEmpty()) {
                                        IconButton(onClick = {
                                            draftUrl = ""
                                            onClearCustomApiTestState()
                                        }) {
                                            Icon(Icons.Outlined.Close, contentDescription = "پاک کردن آدرس")
                                        }
                                    }
                                },
                                isError = draftUrl.isNotBlank() && !isUrlValidForDraft,
                                supportingText = if (draftUrl.isNotBlank() && !isUrlValidForDraft) {
                                    { Text("آدرس باید با http:// یا https:// شروع شود و دامنه معتبر داشته باشد.") }
                                } else null,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_api_url_input")
                            )

                            Text(
                                text = "احراز هویت و کلید دسترسی (در صورت نیاز)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CustomApiAuthType.entries.forEach { auth ->
                                    FilterChip(
                                        selected = draftAuthType == auth,
                                        onClick = {
                                            draftAuthType = auth
                                            if (draftHeaderName.isBlank() || CustomApiAuthType.entries.any { it.defaultHeaderOrParam == draftHeaderName }) {
                                                draftHeaderName = auth.defaultHeaderOrParam
                                            }
                                            onClearCustomApiTestState()
                                        },
                                        shape = RoundedCornerShape(50),
                                        label = { Text(auth.titleFa, maxLines = 1) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("custom_api_auth_${auth.name.lowercase()}")
                                    )
                                }
                            }

                            if (draftAuthType == CustomApiAuthType.HEADER_KEY || draftAuthType == CustomApiAuthType.QUERY_PARAM) {
                                OutlinedTextField(
                                    value = draftHeaderName,
                                    onValueChange = { draftHeaderName = it },
                                    label = {
                                        Text(
                                            if (draftAuthType == CustomApiAuthType.HEADER_KEY) "نام هدر HTTP" else "نام پارامتر Query"
                                        )
                                    },
                                    placeholder = { Text(draftAuthType.defaultHeaderOrParam) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_api_header_input")
                                )
                            }

                            if (draftAuthType != CustomApiAuthType.NONE) {
                                OutlinedTextField(
                                    value = draftApiKey,
                                    onValueChange = {
                                        draftApiKey = it
                                        onClearCustomApiTestState()
                                    },
                                    label = { Text("کلید API یا توکن دسترسی") },
                                    leadingIcon = { Icon(Icons.Outlined.Key, contentDescription = null) },
                                    trailingIcon = {
                                        IconButton(onClick = { showApiKeyPlain = !showApiKeyPlain }) {
                                            Icon(
                                                imageVector = if (showApiKeyPlain) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                                contentDescription = if (showApiKeyPlain) "مخفی کردن کلید" else "نمایش کلید"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showApiKeyPlain) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_api_key_input")
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .border(1.dp, fin.border, RoundedCornerShape(14.dp))
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = fin.cyanAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (draftMode == CustomApiMode.TSETMC_PROXY_BASE) {
                                        "در حالت پروکسی، همه درخواست‌های api/ClosingPrice و سایر مسیرهای TSETMC به سرور شما هدایت می‌شوند."
                                    } else {
                                        "خروجی JSON می‌تواند آرایه مستقیم [...] یا آبجکتی شامل کلیدهای data / marketwatch / symbols / items با فیلدهای استاندارد (symbol/lVal18AFC، price/pDrCotVal، pClosing، volume) باشد."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Test Result Banner
                    when (customApiTestState) {
                        is CustomApiTestState.Idle -> Unit
                        is CustomApiTestState.Testing -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(fin.cyanAccent.copy(alpha = 0.12f))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = fin.cyanAccent)
                                Text("در حال تست اتصال و بررسی ساختار داده‌ها...", style = MaterialTheme.typography.bodySmall, color = fin.cyanAccent)
                            }
                        }
                        is CustomApiTestState.Success -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(fin.bullishContainer)
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = fin.bullish, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "${customApiTestState.message} (HTTP ${customApiTestState.statusCode})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = fin.bullish
                                    )
                                }
                                if (customApiTestState.sampleSymbols.isNotEmpty()) {
                                    Text(
                                        text = "نمونه نمادهای دریافتی: ${customApiTestState.sampleSymbols.joinToString("، ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        is CustomApiTestState.Failure -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(fin.bearishContainer)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = fin.bearish, modifier = Modifier.size(18.dp))
                                Text(
                                    text = customApiTestState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = fin.bearish
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onTestCustomApi(draftConfig) },
                            enabled = isUrlValidForDraft && customApiTestState !is CustomApiTestState.Testing,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("custom_api_test_button")
                        ) {
                            Icon(Icons.Outlined.Speed, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تست اتصال", maxLines = 2, lineHeight = 18.sp, textAlign = TextAlign.Center)
                        }

                        Button(
                            onClick = { onSaveCustomApi(draftConfig) },
                            enabled = isUrlValidForDraft,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("custom_api_save_button")
                        ) {
                            Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ذخیره و اعمال", maxLines = 2, lineHeight = 18.sp, textAlign = TextAlign.Center)
                        }
                    }

                    if (customApiConfig.isCustomActive || draftMode != CustomApiMode.OFFICIAL_TSETMC) {
                        TextButton(
                            onClick = onResetCustomApi,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("custom_api_reset_button")
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("بازگشت به سرور رسمی TSETMC (پیش‌فرض)")
                        }
                    }
                }
            }
        }

        // Terminal Appearance, Refresh Interval & Data Mode Card
        item(contentType = "terminal_settings_card") {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(20.dp))
                    .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                    .testTag("terminal_settings_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(fin.mintAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = null, tint = fin.mintAccent, modifier = Modifier.size(18.dp))
                        }
                        Text("تنظیمات ترمینال، ظاهر و هشدارها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("حالت تاریک ترمینال", style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(
                            checked = darkThemeEnabled,
                            onCheckedChange = onToggleTheme,
                            modifier = Modifier.testTag("theme_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Tune, contentDescription = null, tint = fin.blueAccent)
                            Column {
                                Text("نمای ساده (کاربری آسان)", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "نمایش خلوت‌تر با تمرکز بر نبض بازار، عرضه اولیه و نمادهای ارزنده کلیدی",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                        Switch(
                            checked = simpleUiMode,
                            onCheckedChange = onToggleSimpleUiMode,
                            modifier = Modifier.testTag("simple_ui_mode_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = fin.warning)
                            Column {
                                Text("هشدارهای هوشمند پس‌زمینه", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = "اعلان فرصت‌های ارزنده، پامپ و شکست صف بدون نیاز به باز بودن برنامه",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 19.sp
                                )
                            }
                        }
                        Switch(
                            checked = backgroundAlertsEnabled,
                            onCheckedChange = { enable ->
                                if (!enable) {
                                    onToggleBackgroundAlerts(false)
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        permissionDeniedNote = false
                                        onToggleBackgroundAlerts(true)
                                    } else {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    onToggleBackgroundAlerts(true)
                                }
                            },
                            modifier = Modifier.testTag("settings_background_alerts_switch")
                        )
                    }

                    if (permissionDeniedNote) {
                        Text(
                            text = "مجوز ارسال نوتیفیکیشن صادر نشد. لطفاً مجوز اعلان را از تنظیمات سیستم فعال کنید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = fin.warning
                        )
                    }

                    HorizontalDivider(color = fin.border.copy(alpha = 0.5f))

                    Text("بازه بروزرسانی خودکار", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15 to "۱۵ ثانیه", 30 to "۳۰ ثانیه", 60 to "۶۰ ثانیه", 0 to "دستی").forEach { (sec, label) ->
                            FilterChip(
                                selected = refreshSeconds == sec,
                                onClick = { onSelectRefreshInterval(sec) },
                                shape = RoundedCornerShape(50),
                                label = { Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("refresh_interval_$sec")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRetryLive,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            colors = if (!useSandboxMode) ButtonDefaults.outlinedButtonColors(
                                contentColor = fin.bullish
                            ) else ButtonDefaults.outlinedButtonColors(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_live_mode")
                        ) {
                            Icon(Icons.Outlined.Wifi, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (!useSandboxMode) "زنده (فعال)" else "اتصال زنده", maxLines = 2, lineHeight = 18.sp, textAlign = TextAlign.Center)
                        }
                        OutlinedButton(
                            onClick = onSwitchToSandbox,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            colors = if (useSandboxMode) ButtonDefaults.outlinedButtonColors(
                                contentColor = fin.warning
                            ) else ButtonDefaults.outlinedButtonColors(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("settings_sandbox_mode")
                        ) {
                            Icon(Icons.Outlined.Science, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (useSandboxMode) "آفلاین (فعال)" else "حالت آفلاین", maxLines = 2, lineHeight = 18.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }

        // Account & Cloud Sync Card
        item(contentType = "account_card") {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(20.dp))
                    .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                    .testTag("account_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (isLocalOnlyMode) fin.cyanAccent else fin.bullish).copy(alpha = 0.16f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isLocalOnlyMode) Icons.Outlined.PhonelinkLock else Icons.Outlined.CloudDone,
                                contentDescription = null,
                                tint = if (isLocalOnlyMode) fin.cyanAccent else fin.bullish,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when {
                                    isGuestUser -> "حالت محلی بدون حساب کاربری"
                                    offlineGoogleBypass -> "${userDisplayName?.takeIf { it.isNotBlank() } ?: "کاربر گوگل"} (حالت محلی)"
                                    else -> userDisplayName?.takeIf { it.isNotBlank() } ?: "حساب گوگل متصل"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isLocalOnlyMode) {
                                    "سازگار با اینترنت ملی — ذخیره ایمن روی حافظه دستگاه"
                                } else {
                                    "همگام‌سازی ابری Firestore فعال است"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!userEmail.isNullOrBlank()) {
                        Text(
                            text = "ایمیل حساب: $userEmail",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!authActionMessage.isNullOrBlank()) {
                        Text(
                            text = authActionMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = fin.warning
                        )
                    }

                    if (!isGuestUser) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("حالت بدون گوگل (اینترنت ملی)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "قطع ارتباط موقت با گوگل و استفاده از ذخیره محلی دستگاه",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = offlineGoogleBypass,
                                onCheckedChange = onToggleOfflineGoogleBypass,
                                modifier = Modifier.testTag("offline_google_bypass_switch")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isGuestUser || offlineGoogleBypass) {
                            Button(
                                onClick = onSignInWithGoogle,
                                enabled = !isSigningIn,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_google_signin_button")
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isGuestUser) stringResource(R.string.sign_in_or_register_google) else stringResource(R.string.sign_in_with_google),
                                    maxLines = 2,
                                    lineHeight = 18.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        if (!isGuestUser) {
                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_signout_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.sign_out), maxLines = 2, lineHeight = 18.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }

        // Offline CSV & JSON Backup / Restore Card
        item(contentType = "backup_export_card") {
            ElevatedCard(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, fin.border, RoundedCornerShape(20.dp))
                    .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                    .testTag("backup_export_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(fin.warning.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.SaveAlt, contentDescription = null, tint = fin.warning, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text("پشتیبان‌گیری آفلاین و خروجی اکسل (CSV / JSON)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "خروجی اکسل ژورنال و سبدها + انتقال کامل بدون نیاز به اینترنت",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val combinedStatus = backupStatusMessage ?: localBackupToast
                    if (!combinedStatus.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(fin.blueSurface)
                                .border(1.dp, fin.blueBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = combinedStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = fin.blueAccent,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                onDismissBackupStatus()
                                localBackupToast = null
                            }) {
                                Text("تأیید")
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { journalCsvLauncher.launch("tse_journal.csv") },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_journal_csv_button")
                        ) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV ژورنال", maxLines = 2, lineHeight = 18.sp, textAlign = TextAlign.Center)
                        }
                        OutlinedButton(
                            onClick = { portfoliosCsvLauncher.launch("tse_portfolios.csv") },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_portfolios_csv_button")
                        ) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("CSV سبدها", maxLines = 2, lineHeight = 18.sp, textAlign = TextAlign.Center)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { jsonExportLauncher.launch("tse_backup.json") },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_full_json_button")
                        ) {
                            Icon(Icons.Outlined.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("ذخیره بکاپ JSON", maxLines = 2, lineHeight = 18.sp, textAlign = TextAlign.Center)
                        }
                        Button(
                            onClick = { jsonImportLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("import_full_json_button")
                        ) {
                            Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("بازیابی JSON", maxLines = 2, lineHeight = 18.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}
