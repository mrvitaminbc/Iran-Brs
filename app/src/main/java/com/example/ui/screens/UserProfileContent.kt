package com.example.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhonelinkLock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.PulsingLiveDot
import com.example.ui.components.TseFormatter
import com.example.ui.theme.LocalFinancialColors

@Composable
fun UserProfileContent(
    userDisplayName: String?,
    userEmail: String?,
    isGuestUser: Boolean,
    isLocalOnlyMode: Boolean,
    offlineGoogleBypass: Boolean,
    isSigningIn: Boolean,
    authActionMessage: String?,
    syncErrorMessage: String?,
    watchlistCount: Int,
    portfoliosCount: Int,
    alertRulesCount: Int,
    journalCount: Int,
    onSignInWithGoogle: () -> Unit,
    onSignOut: () -> Unit,
    onToggleOfflineGoogleBypass: (Boolean) -> Unit,
    onDismissSyncError: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenEducation: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val fin = LocalFinancialColors.current
    val scrollState = rememberScrollState()
    val effectiveName = when {
        isGuestUser -> "کاربر مهمان"
        !userDisplayName.isNullOrBlank() -> userDisplayName
        else -> "کاربر گوگل"
    }
    val initialChar = effectiveName.trim().firstOrNull()?.uppercase() ?: "ک"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Profile Identity Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(listOf(fin.brandHeader, fin.brandHeaderEnd))
                )
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    color = fin.mintAccent.copy(alpha = 0.14f),
                    radius = size.height * 0.65f,
                    center = Offset(size.width * 0.08f, size.height * 0.1f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = size.height * 0.5f,
                    center = Offset(size.width * 0.92f, size.height * 0.9f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                if (isGuestUser) Color.White.copy(alpha = 0.15f)
                                else fin.mintAccent.copy(alpha = 0.24f)
                            )
                            .border(
                                width = 1.5.dp,
                                color = if (isGuestUser) Color.White.copy(alpha = 0.35f) else Color(0xFF4ADE80),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isGuestUser) {
                            Icon(
                                imageVector = Icons.Outlined.PersonOutline,
                                contentDescription = "پروفایل کاربر مهمان",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        } else {
                            Text(
                                text = initialChar,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = effectiveName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isGuestUser -> "استفاده محلی بدون نیاز به ثبت‌نام"
                                !userEmail.isNullOrBlank() -> userEmail
                                else -> "متصل با حساب گوگل"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFC8DCF4),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val statusColor = when {
                        isGuestUser -> Color(0xFF38BDF8)
                        offlineGoogleBypass -> Color(0xFFFACC15)
                        else -> Color(0xFF4ADE80)
                    }
                    val statusLabel = when {
                        isGuestUser -> "محلی"
                        offlineGoogleBypass -> "آفلاین"
                        else -> "متصل"
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.13f))
                            .border(0.8.dp, statusColor.copy(alpha = 0.65f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        PulsingLiveDot(color = statusColor, active = !isGuestUser && !offlineGoogleBypass, size = 7.dp)
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }

                // Quick Stats Strip inside Hero Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(0.7.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                        .padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileStatItem(
                        icon = Icons.Outlined.StarBorder,
                        value = TseFormatter.toPersianDigits(watchlistCount.toString()),
                        label = "دیده‌بان"
                    )
                    ProfileStatItem(
                        icon = Icons.Outlined.AccountBalanceWallet,
                        value = TseFormatter.toPersianDigits(portfoliosCount.toString()),
                        label = "سبد"
                    )
                    ProfileStatItem(
                        icon = Icons.Outlined.NotificationsActive,
                        value = TseFormatter.toPersianDigits(alertRulesCount.toString()),
                        label = "هشدار"
                    )
                    ProfileStatItem(
                        icon = Icons.Outlined.MenuBook,
                        value = TseFormatter.toPersianDigits(journalCount.toString()),
                        label = "ژورنال"
                    )
                }
            }
        }

        if (!syncErrorMessage.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(fin.bearishContainer)
                    .border(0.8.dp, fin.bearish.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
        }

        // Google Account Sign-In / Registration or Account Management Card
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
                .testTag("profile_account_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isGuestUser) {
                    Text(
                        text = "ثبت‌نام و ورود با حساب گوگل (اختیاری)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "تمام امکانات تحلیلی همین الان بدون ورود فعال است. در صورت تمایل با حساب گوگل وارد شوید تا داده‌های شما در فضای ابری ذخیره و همگام شوند:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 20.sp
                    )

                    ProfileBenefitRow(
                        icon = Icons.Outlined.CloudSync,
                        title = "ذخیره و همگام‌سازی ابری (Firestore)",
                        subtitle = "دیده‌بان، پرتفوی، ژورنال و هشدارها روی حساب شما نگهداری می‌شوند"
                    )
                    ProfileBenefitRow(
                        icon = Icons.Outlined.AutoAwesome,
                        title = "دستیار هوشمند Gemini",
                        subtitle = "تحلیل متنی نمادها و مقایسه هوشمند هم‌گروه‌ها"
                    )
                    ProfileBenefitRow(
                        icon = Icons.Outlined.PhonelinkLock,
                        title = "کاملاً اختیاری و سازگار با اینترنت ملی",
                        subtitle = "هر زمان مایل باشید می‌توانید بدون حساب کاربری ادامه دهید"
                    )

                    if (!authActionMessage.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(fin.warningContainer)
                                .border(0.8.dp, fin.warning.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = authActionMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = fin.warning,
                                lineHeight = 19.sp
                            )
                        }
                    }

                    Button(
                        onClick = onSignInWithGoogle,
                        enabled = !isSigningIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 50.dp)
                            .testTag("profile_google_signin_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.5.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("در حال اتصال به حساب گوگل...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Login,
                                contentDescription = stringResource(R.string.sign_in_or_register_google),
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.sign_in_or_register_google),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "با لمس این دکمه می‌توانید با حساب گوگل موجود وارد شوید یا حساب جدید خود را متصل کنید.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (isLocalOnlyMode) fin.warning else fin.bullish).copy(alpha = 0.16f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isLocalOnlyMode) Icons.Outlined.PhonelinkLock else Icons.Outlined.CloudDone,
                                contentDescription = null,
                                tint = if (isLocalOnlyMode) fin.warning else fin.bullish,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isLocalOnlyMode) "همگام‌سازی ابری متوقف است" else "حساب گوگل فعال و همگام است",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isLocalOnlyMode) {
                                    "تغییرات فقط روی حافظه این دستگاه ذخیره می‌شوند."
                                } else {
                                    "دیده‌بان و سبدهای شما روی فضای ابری ذخیره می‌شوند."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider(color = fin.border.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "حالت بدون گوگل (اینترنت ملی)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "قطع موقت ارتباط ابری و ادامه کار روی حافظه دستگاه",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = offlineGoogleBypass,
                            onCheckedChange = onToggleOfflineGoogleBypass,
                            modifier = Modifier.testTag("profile_offline_google_bypass_switch")
                        )
                    }

                    if (!authActionMessage.isNullOrBlank()) {
                        Text(
                            text = authActionMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = fin.warning
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (offlineGoogleBypass) {
                            Button(
                                onClick = onSignInWithGoogle,
                                enabled = !isSigningIn,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("profile_reconnect_google_button")
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("اتصال مجدد", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = fin.bearish),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("profile_signout_button")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.sign_out), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Shortcut to Education Center
        FilledTonalButton(
            onClick = onOpenEducation,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("profile_open_education_button")
        ) {
            Icon(Icons.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("آموزش بورس، تابلوخوانی و اصطلاحات", fontWeight = FontWeight.SemiBold)
        }

        // Shortcut to Settings & API / Backup
        FilledTonalButton(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("profile_open_settings_button")
        ) {
            Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("تنظیمات API، ظاهر و پشتیبان‌گیری", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ProfileStatItem(
    icon: ImageVector,
    value: String,
    label: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = Color(0xFF93C5FD),
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFC8DCF4),
            maxLines = 1
        )
    }
}

@Composable
private fun ProfileBenefitRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                .border(0.7.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 19.sp
            )
        }
    }
}
