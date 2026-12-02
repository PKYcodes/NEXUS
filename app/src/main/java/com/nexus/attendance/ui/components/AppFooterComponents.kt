package com.nexus.attendance.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nexus.attendance.BuildConfig
import androidx.compose.ui.unit.sp
import com.nexus.attendance.ui.theme.NexusFooterFontFamily
import com.nexus.attendance.ui.theme.NexusTheme

object NexusBrandInfo {
    const val DEVELOPER_NAME = "Pankaj"
    const val POWERED_BY = "RV Group LTD"
    const val BUILT_IN_LOCATION = "Darbhanga, Bihar"
    const val GITHUB_HANDLE = "@PKYCODES"
    const val GITHUB_URL = "https://github.com/PKYCODES"
    const val PUBLIC_EMAIL = "pkycodes@gmail.com"
    const val PRIVATE_EMAIL = "PKYPVT@GMAIL.COM"
    const val WHATSAPP_HANDLE = "@PKYPVT"
    const val WHATSAPP_URL = "https://wa.me/qr/CYQFECDYHV7GO1"
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

private fun openEmailClient(context: Context, email: String, subject: String) {
    runCatching {
        val uri = Uri.parse("mailto:$email?subject=${Uri.encode(subject)}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

/**
 * Contact Us & Social Links Aurora Glass Card with real clickable intents.
 */
@Composable
fun ContactUsGlassCard(modifier: Modifier = Modifier) {
    val glass = NexusTheme.glass
    val context = LocalContext.current

    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Contact Us & Links",
            style = MaterialTheme.typography.titleMedium,
            color = glass.textPrimary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Reach out for support, feedback, or private inquiries.",
            style = MaterialTheme.typography.bodySmall,
            color = glass.textSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))

        ContactLinkRow(
            icon = Icons.Rounded.Code,
            accent = glass.accentCyan,
            title = "GitHub",
            subtitle = NexusBrandInfo.GITHUB_HANDLE,
            onClick = { openExternalUrl(context, NexusBrandInfo.GITHUB_URL) }
        )
        HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 8.dp))

        ContactLinkRow(
            icon = Icons.Rounded.Email,
            accent = glass.accentViolet,
            title = "Email",
            subtitle = NexusBrandInfo.PUBLIC_EMAIL,
            onClick = { openEmailClient(context, NexusBrandInfo.PUBLIC_EMAIL, "NEXUS Attendance App Support") }
        )
        HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 8.dp))

        ContactLinkRow(
            icon = Icons.Rounded.Lock,
            accent = glass.statusAmber,
            title = "For Private",
            subtitle = NexusBrandInfo.PRIVATE_EMAIL,
            onClick = { openEmailClient(context, NexusBrandInfo.PRIVATE_EMAIL, "NEXUS Private Inquiry") }
        )
        HorizontalDivider(color = glass.divider, modifier = Modifier.padding(vertical = 8.dp))

        ContactLinkRow(
            icon = Icons.Rounded.Chat,
            accent = glass.statusSuccess,
            title = "WhatsApp",
            subtitle = NexusBrandInfo.WHATSAPP_HANDLE,
            onClick = { openExternalUrl(context, NexusBrandInfo.WHATSAPP_URL) }
        )
    }
}

@Composable
private fun ContactLinkRow(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val glass = NexusTheme.glass
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = glass.textPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = glass.accentCyan)
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = "Open $title",
            tint = glass.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

/**
 * Expandable Developer Options card showing app build diagnostics & developer metadata.
 */
@Composable
fun DeveloperOptionsGlassCard(
    demoModeEnabled: Boolean,
    onToggleDemoMode: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val glass = NexusTheme.glass
    var expanded by remember { mutableStateOf(false) }

    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(glass.accentViolet.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeveloperMode,
                        contentDescription = "Developer Options",
                        tint = glass.accentViolet,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Developer Options",
                        style = MaterialTheme.typography.titleMedium,
                        color = glass.textPrimary
                    )
                    Text(
                        text = "Build diagnostics, DB info & test controls",
                        style = MaterialTheme.typography.bodySmall,
                        color = glass.textMuted
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = glass.textSecondary
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 14.dp)) {
                HorizontalDivider(color = glass.divider)
                Spacer(modifier = Modifier.height(10.dp))
                DevInfoRow("Developer", NexusBrandInfo.DEVELOPER_NAME)
                DevInfoRow("Organization", NexusBrandInfo.POWERED_BY)
                DevInfoRow("Built In", NexusBrandInfo.BUILT_IN_LOCATION)
                DevInfoRow("Application ID", BuildConfig.APPLICATION_ID)
                DevInfoRow("Version", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                DevInfoRow("Build Type", BuildConfig.BUILD_TYPE.uppercase())
                DevInfoRow("Room Schema", "v2 (Lossless Migration)")
                DevInfoRow("Android API", "API ${Build.VERSION.SDK_INT} (${Build.MODEL})")
                Spacer(modifier = Modifier.height(10.dp))
                GlassSecondaryButton(
                    text = if (demoModeEnabled) "Clear Sample Demo Data" else "Load Sample Demo Data",
                    onClick = { onToggleDemoMode(!demoModeEnabled) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun DevInfoRow(label: String, value: String) {
    val glass = NexusTheme.glass
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = glass.textMuted)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = glass.textPrimary
        )
    }
}

/**
 * Branded NEXUS App Footer displaying Developer, RV Group LTD, and Darbhanga, Bihar location.
 */
@Composable
fun NexusAppFooter(
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val glass = NexusTheme.glass
    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = if (compact) 12.dp else 16.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "DEVELOPED BY ${NexusBrandInfo.DEVELOPER_NAME.uppercase()}",
                fontFamily = NexusFooterFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                letterSpacing = 1.8.sp,
                color = glass.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "Powered by ${NexusBrandInfo.POWERED_BY}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = glass.accentCyan,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = null,
                    tint = glass.accentViolet,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Built in ${NexusBrandInfo.BUILT_IN_LOCATION}",
                    style = MaterialTheme.typography.bodySmall,
                    color = glass.textSecondary
                )
            }
            if (!compact) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "NEXUS v${BuildConfig.VERSION_NAME} • ${NexusBrandInfo.GITHUB_HANDLE}",
                    style = MaterialTheme.typography.labelSmall,
                    color = glass.textMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}


/**
 * Ultra-compact bold display signature sitting cleanly in the gap below the floating bottom bar.
 */
@Composable
fun BottomBarMicroFooter(modifier: Modifier = Modifier) {
    val glass = NexusTheme.glass
    Text(
        text = "DEVELOPED BY ${NexusBrandInfo.DEVELOPER_NAME.uppercase()}",
        fontFamily = NexusFooterFontFamily,
        fontWeight = FontWeight.Black,
        fontSize = 10.sp,
        letterSpacing = 2.2.sp,
        color = glass.textSecondary.copy(alpha = 0.85f),
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth()
    )
}
