package com.example.nothingaction

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import rikka.shizuku.Shizuku
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.nothingaction.ui.theme.NothingActionTheme
import kotlinx.coroutines.delay

val OledBlack = Color(0xFF000000)
val CardDark = Color(0xFF121212)
val BorderGrey = Color(0xFF2A2A2A)
val TextWhite = Color(0xFFFFFFFF)
val NothingRed = Color(0xFFD71921)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NothingActionTheme {
                MainScreen()
            }
        }
    }
}

fun isAccessibilityServiceEnabled(context: Context): Boolean {
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    )
    return enabledServices?.contains(context.packageName) == true
}

@Composable
fun MainScreen() {
    var currentTab by remember { mutableStateOf(0) } // 0: Dashboard, 1: Settings

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = OledBlack,
        bottomBar = {
            NothingBottomBar(
                currentTab = currentTab,
                onTabSelected = { currentTab = it }
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                0 -> HomeScreen()
                1 -> SettingsScreen()
            }
        }
    }
}

@Composable
fun NothingBottomBar(currentTab: Int, onTabSelected: (Int) -> Unit) {
    Column {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(BorderGrey)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(OledBlack)
                .height(64.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomTabItem(
                text = "DASHBOARD",
                isSelected = currentTab == 0,
                onClick = { onTabSelected(0) },
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(32.dp)
                    .background(BorderGrey)
            )
            BottomTabItem(
                text = "SETTINGS",
                isSelected = currentTab == 1,
                onClick = { onTabSelected(1) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun BottomTabItem(text: String, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val textColor = if (isSelected) TextWhite else BorderGrey

    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(NothingRed)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = textColor,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )
        }
    }
}

fun runEssentialSpaceToggle(context: Context, disable: Boolean, onResult: (Boolean) -> Unit) {
    val cmd = if (disable) {
        "pm disable-user --user 0 com.nothing.ntessentialspace; pm disable-user --user 0 com.nothing.ntessentialrecorder"
    } else {
        "pm enable com.nothing.ntessentialspace; pm enable com.nothing.ntessentialrecorder"
    }

    try {
        if (Shizuku.pingBinder() != true) {
            android.widget.Toast.makeText(context, "Shizuku is not running! Open Shizuku app first.", android.widget.Toast.LENGTH_LONG).show()
            val launchIntent = context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (launchIntent != null) {
                context.startActivity(launchIntent)
            }
            onResult(false)
            return
        }

        if (rikka.shizuku.Shizuku.checkSelfPermission() != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            rikka.shizuku.Shizuku.requestPermission(0)
            android.widget.Toast.makeText(context, "Please grant Shizuku permission and try again.", android.widget.Toast.LENGTH_LONG).show()
            onResult(false)
            return
        }

        val newProcessMethod = Class.forName("rikka.shizuku.Shizuku").getDeclaredMethod(
            "newProcess",
            Array<String>::class.java,
            Array<String>::class.java,
            String::class.java
        ).apply { isAccessible = true }
        val process = newProcessMethod.invoke(null, arrayOf("sh", "-c", cmd), null, null) as java.lang.Process
        val exitCode = process.waitFor()
        if (exitCode == 0) {
            android.widget.Toast.makeText(
                context,
                if (disable) "Essential Space Disabled! Single press unlocked." else "Essential Space Re-enabled.",
                android.widget.Toast.LENGTH_SHORT
            ).show()
            onResult(true)
        } else {
            android.widget.Toast.makeText(context, "Shizuku exit code: $exitCode", android.widget.Toast.LENGTH_SHORT).show()
            onResult(false)
        }
    } catch (e: Exception) {
        e.printStackTrace()
        android.widget.Toast.makeText(context, "Shizuku Error: ${e.message}", android.widget.Toast.LENGTH_LONG).show()
        onResult(false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var isServiceActive by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    var isEssentialSpaceDisabled by remember { mutableStateOf(ActionPrefs.isEssentialSpaceDisabled(context)) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var isGuideDismissed by remember { mutableStateOf(ActionPrefs.isGuideDismissed(context)) }

    // Check if Do Not Disturb (DND) access is granted (required for MUTE mode)
    var isDndGranted by remember {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        mutableStateOf(nm.isNotificationPolicyAccessGranted)
    }

    // Check Microphone for Voice Memo
    var hasMicPermission by remember {
        mutableStateOf(androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED)
    }
    val micPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { isGranted ->
        hasMicPermission = isGranted
    }

    // Check Write Settings for Brightness/Rotation
    var hasWriteSettings by remember {
        mutableStateOf(Settings.System.canWrite(context))
    }

    LaunchedEffect(Unit) {
        while (true) {
            isServiceActive = isAccessibilityServiceEnabled(context)
            isEssentialSpaceDisabled = ActionPrefs.isEssentialSpaceDisabled(context)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            isDndGranted = nm.isNotificationPolicyAccessGranted
            hasWriteSettings = Settings.System.canWrite(context)
            hasMicPermission = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
            delay(1000)
        }
    }

    if (showInfoSheet) {
        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = OledBlack,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .width(48.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(BorderGrey)
                )
            }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, BorderGrey, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                    .background(OledBlack)
            ) {
                val scroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(scroll)
                        .padding(24.dp)
                ) {
                    Text(
                        text = "SETUP & USER MANUAL",
                        color = NothingRed,
                        fontSize = 18.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )

                    // SECTION 1
                    Text(
                        text = "SECTION 1: ONE-TIME SETUP — UNLOCK ESSENTIAL KEY (SHIZUKU)",
                        color = TextWhite,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Do this once so the Essential Key doesn't open Essential Space. You can delete Shizuku completely right after!",
                        color = BorderGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 12.dp, top = 4.dp)
                    )

                    Text(text = "Step 1 — Install & Start Shizuku:", color = TextWhite, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(text = "Download Shizuku from the Google Play Store. Go to Settings → About phone → tap Build number 7 times to enable Developer Options, turn ON Wireless Debugging, and pair/start Shizuku.", color = BorderGrey, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 12.dp, top = 4.dp))

                    Text(text = "Step 2 — Disable Default Essential Space (1-Time):", color = TextWhite, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(text = "Open a Shizuku terminal app (like aShell) and run these two commands to free up the Essential Key:", color = BorderGrey, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 8.dp, top = 4.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
                            .background(CardDark)
                            .padding(12.dp)
                    ) {
                        Column {
                            Text(
                                text = "pm disable-user --user 0 com.nothing.ntessentialspace\npm disable-user --user 0 com.nothing.ntessentialrecorder",
                                color = NothingRed,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            NothingButton(text = "COPY COMMANDS", isPrimary = false, onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                val clip = android.content.ClipData.newPlainText("Shizuku Commands", "pm disable-user --user 0 com.nothing.ntessentialspace\npm disable-user --user 0 com.nothing.ntessentialrecorder")
                                clipboard.setPrimaryClip(clip)
                                android.widget.Toast.makeText(context, "Commands copied", android.widget.Toast.LENGTH_SHORT).show()
                            })
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))

                    Text(text = "Step 3 — Delete Shizuku & Turn Off Developer Options:", color = TextWhite, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(text = "Once the commands succeed, the Essential Key stays unlocked permanently—even after restarting your phone. You can safely uninstall/delete Shizuku and turn OFF Developer Options so Google Pay and banking apps work without any warning.\n\n(To restore default Nothing Essential Space later, run pm enable on those same two package names).", color = BorderGrey, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 24.dp, top = 4.dp))

                    DottedDivider()
                    Spacer(modifier = Modifier.height(24.dp))

                    // SECTION 2
                    Text(
                        text = "SECTION 2: HOW TO RUN THE APP & REQUIRED SETTINGS",
                        color = TextWhite,
                        fontSize = 14.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Turn on these settings to get full Short, Double & Long Press controls.",
                        color = BorderGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 12.dp, top = 4.dp)
                    )

                    Text(text = "Step 1 — Enable Accessibility Service (Required for Button Detection):", color = TextWhite, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(text = "Turn ON this app in Accessibility Settings so it can detect Short Press, Double Press, and Long Press on the Essential Key.", color = BorderGrey, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 8.dp, top = 4.dp))
                    NothingButton(
                        text = "OPEN ACCESSIBILITY SETTINGS",
                        isPrimary = false,
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(text = "Step 2 — Allow Display Over Other Apps (Required for Edge Pill Animation):", color = TextWhite, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(text = "Grant Overlay permission so the Edge Pill animation and visual indicators appear smoothly over any screen.", color = BorderGrey, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 8.dp, top = 4.dp))
                    val hasOverlay = Settings.canDrawOverlays(context)
                    if (!hasOverlay) {
                        NothingButton(
                            text = "OPEN OVERLAY SETTINGS",
                            isPrimary = false,
                            onClick = {
                                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                                    data = android.net.Uri.parse("package:${context.packageName}")
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                context.startActivity(intent)
                            }
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                    }

                    Text(text = "Step 3 — Allow Microphone Permission (Optional for Voice Memo):", color = TextWhite, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(text = "Grant Microphone permission if you map any press to Voice Memo.", color = BorderGrey, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 16.dp, top = 4.dp))

                    Text(text = "Step 4 — Google Pay & UPI Auto-Pause:", color = TextWhite, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text(text = "When you open Google Pay, PhonePe, Paytm, CRED, or Indian banking apps, the app automatically pauses Accessibility so payments go through smoothly. Tap the notification afterward to re-enable it.", color = BorderGrey, fontSize = 12.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(bottom = 24.dp, top = 4.dp))

                    NothingButton(
                        text = "GOT IT",
                        isPrimary = true,
                        onClick = { showInfoSheet = false }
                    )
                }
            }
        }
    }

    val scrollState = androidx.compose.foundation.rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .verticalScroll(scrollState)
            .padding(24.dp),
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column {
                Text(
                    text = "ACTION BUTTON",
                    color = TextWhite,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "UTILITY SUITE v1.0",
                    color = NothingRed,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .border(1.dp, BorderGrey, CircleShape)
                    .clickable { showInfoSheet = true },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "?",
                    color = TextWhite,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        DottedDivider()
        Spacer(modifier = Modifier.height(24.dp))

        if (!isGuideDismissed) {
            NothingCard {
                Column(Modifier.padding(20.dp)) {
                    Text(
                        text = "FIRST-TIME SETUP GUIDE",
                        color = BorderGrey,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    Text(
                        text = "Welcome! Learn how to unlock the Essential Key and set up permissions in 2 easy steps.",
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            NothingButton(
                                text = "VIEW MANUAL",
                                isPrimary = false,
                                onClick = { showInfoSheet = true }
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            NothingButton(
                                text = "GOT IT",
                                isPrimary = true,
                                onClick = {
                                    isGuideDismissed = true
                                    ActionPrefs.setGuideDismissed(context, true)
                                }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            DottedDivider()
            Spacer(modifier = Modifier.height(24.dp))
        }

        // ESSENTIAL SPACE OVERRIDE CARD
        NothingCard {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = "ESSENTIAL SPACE OVERRIDE",
                    color = BorderGrey,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                val modeBadgeText = if (isEssentialSpaceDisabled) {
                    "MODE: FULL SINGLE, DOUBLE & LONG PRESS"
                } else {
                    "MODE: DOUBLE & LONG PRESS ONLY"
                }
                val modeBadgeColor = if (isEssentialSpaceDisabled) NothingRed else BorderGrey

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
                        .background(OledBlack, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(modeBadgeColor)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = modeBadgeText,
                        color = TextWhite,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DISABLE ESSENTIAL SPACE",
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )

                    Switch(
                        checked = isEssentialSpaceDisabled,
                        onCheckedChange = { checked ->
                            runEssentialSpaceToggle(context, checked) { success ->
                                if (success) {
                                    isEssentialSpaceDisabled = checked
                                    ActionPrefs.setEssentialSpaceDisabled(context, checked)
                                }
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = OledBlack,
                            checkedTrackColor = NothingRed,
                            uncheckedThumbColor = TextWhite,
                            uncheckedTrackColor = BorderGrey
                        )
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                NothingButton(
                    text = "HOW TO USE WITHOUT PC",
                    isPrimary = false,
                    onClick = { showInfoSheet = true }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        DottedDivider()
        Spacer(modifier = Modifier.height(24.dp))

        // ACCESSIBILITY & SYSTEM OVERRIDE CARD
        NothingCard {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = "ACCESSIBILITY & SYSTEM OVERRIDE",
                    color = BorderGrey,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                StatusBadge(isActive = isServiceActive)

                Spacer(modifier = Modifier.height(16.dp))

                NothingButton(
                    text = if (isServiceActive) "SERVICE ACTIVE" else "ENABLE SERVICE",
                    isPrimary = !isServiceActive,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    }
                )

                if (!isDndGranted) {
                    Spacer(modifier = Modifier.height(12.dp))
                    NothingButton(
                        text = "GRANT DND (FOR MUTE)",
                        isPrimary = true,
                        onClick = {
                            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                            context.startActivity(intent)
                        }
                    )
                }

                if (!hasMicPermission) {
                    Spacer(modifier = Modifier.height(12.dp))
                    NothingButton(
                        text = "GRANT MIC (FOR VOICE MEMO)",
                        isPrimary = true,
                        onClick = {
                            micPermissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                        }
                    )
                }

                if (!hasWriteSettings) {
                    Spacer(modifier = Modifier.height(12.dp))
                    NothingButton(
                        text = "GRANT WRITE SETTINGS",
                        isPrimary = true,
                        onClick = {
                            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                data = android.net.Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                var yOffset by remember { mutableStateOf(ActionPrefs.getYOffset(context).toFloat()) }

                Text(
                    text = "BUTTON HEIGHT ALIGNMENT",
                    color = BorderGrey,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${yOffset.toInt()} PX",
                        color = TextWhite,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(64.dp)
                    )
                    Slider(
                        value = yOffset,
                        onValueChange = {
                            yOffset = it
                            ActionPrefs.setYOffset(context, it.toInt())
                            val intent = Intent("com.example.nothingaction.PREVIEW_OFFSET")
                            intent.putExtra("y_offset", it.toInt())
                            intent.setPackage(context.packageName)
                            context.sendBroadcast(intent)
                        },
                        valueRange = -300f..500f,
                        colors = SliderDefaults.colors(
                            thumbColor = NothingRed,
                            activeTrackColor = TextWhite,
                            inactiveTrackColor = BorderGrey
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                NothingButton(
                    text = "TEST ANIMATION",
                    isPrimary = false,
                    onClick = {
                        val intent = Intent("com.example.nothingaction.TEST_ANIM")
                        intent.setPackage(context.packageName)
                        context.sendBroadcast(intent)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var shortPress by remember { mutableStateOf(ActionPrefs.getAction(context, ActionPrefs.KEY_SHORT_PRESS, ActionPrefs.ActionType.FLASHLIGHT)) }
    var doublePress by remember { mutableStateOf(ActionPrefs.getAction(context, ActionPrefs.KEY_DOUBLE_PRESS, ActionPrefs.ActionType.CAMERA)) }
    var longPress by remember { mutableStateOf(ActionPrefs.getAction(context, ActionPrefs.KEY_LONG_PRESS, ActionPrefs.ActionType.SOUND_PROFILE)) }
    var animStyle by remember { mutableStateOf(ActionPrefs.getAnimationStyle(context)) }
    var hapticType by remember { mutableStateOf(ActionPrefs.getHapticType(context)) }
    var pillDuration by remember { mutableStateOf(ActionPrefs.getPillDuration(context)) }

    var showActionPickerFor by remember { mutableStateOf<String?>(null) }

    val allActions = ActionPrefs.ActionType.values().groupBy { it.category }

    if (showActionPickerFor != null) {
        val currentKey = showActionPickerFor!!
        ModalBottomSheet(
            onDismissRequest = { showActionPickerFor = null },
            containerColor = OledBlack,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = 12.dp)
                        .width(48.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(BorderGrey)
                )
            }
        ) {
            Box(modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, BorderGrey, RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                .background(OledBlack)
            ) {
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 32.dp, start = 16.dp, end = 16.dp)
                ) {
                    allActions.forEach { (category, actions) ->
                        item {
                            Text(
                                text = category.title,
                                color = NothingRed,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.sp,
                                modifier = Modifier.padding(top = 24.dp, bottom = 12.dp)
                            )
                        }

                        items(actions.size) { index ->
                            val action = actions[index]
                            val isSelected = when (currentKey) {
                                ActionPrefs.KEY_SHORT_PRESS -> shortPress == action
                                ActionPrefs.KEY_DOUBLE_PRESS -> doublePress == action
                                else -> longPress == action
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        when (currentKey) {
                                            ActionPrefs.KEY_SHORT_PRESS -> shortPress = action
                                            ActionPrefs.KEY_DOUBLE_PRESS -> doublePress = action
                                            ActionPrefs.KEY_LONG_PRESS -> longPress = action
                                        }
                                        ActionPrefs.setAction(context, currentKey, action)
                                        showActionPickerFor = null
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = action.label,
                                    color = if (isSelected) NothingRed else TextWhite,
                                    fontSize = 14.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                                if (isSelected) {
                                    Text(
                                        text = "✓",
                                        color = NothingRed,
                                        fontSize = 16.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (index < actions.size - 1) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(BorderGrey.copy(alpha = 0.5f))
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OledBlack)
            .padding(24.dp),
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "PREFERENCES",
            color = TextWhite,
            fontSize = 32.sp,
            fontWeight = FontWeight.Black,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp
        )
        Text(
            text = "HARDWARE MAPPING",
            color = NothingRed,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp,
            modifier = Modifier.padding(top = 8.dp)
        )

        Spacer(modifier = Modifier.height(32.dp))
        DottedDivider()
        Spacer(modifier = Modifier.height(32.dp))

        NothingCard {
            Column(Modifier.padding(20.dp)) {
                Text(
                    text = "ACTION ASSIGNMENTS",
                    color = BorderGrey,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                ActionSelectorRow(
                    title = "SHORT PRESS",
                    currentLabel = shortPress.label,
                    onNextAction = { showActionPickerFor = ActionPrefs.KEY_SHORT_PRESS }
                )

                Spacer(modifier = Modifier.height(24.dp))

                ActionSelectorRow(
                    title = "DOUBLE PRESS",
                    currentLabel = doublePress.label,
                    onNextAction = { showActionPickerFor = ActionPrefs.KEY_DOUBLE_PRESS }
                )

                Spacer(modifier = Modifier.height(24.dp))

                ActionSelectorRow(
                    title = "LONG PRESS",
                    currentLabel = longPress.label,
                    onNextAction = { showActionPickerFor = ActionPrefs.KEY_LONG_PRESS }
                )

                Spacer(modifier = Modifier.height(32.dp))

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = "EDGE PILL CALIBRATION",
                    color = BorderGrey,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                GenericSelectorRow(
                    title = "ANIMATION STYLE",
                    currentLabel = animStyle.label,
                    onNextAction = {
                        animStyle = getNextAnimStyle(animStyle)
                        ActionPrefs.setAnimationStyle(context, animStyle)
                        val intent = Intent("com.example.nothingaction.TEST_ANIM")
                        intent.setPackage(context.packageName)
                        context.sendBroadcast(intent)
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))

                GenericSelectorRow(
                    title = "DISPLAY DURATION",
                    currentLabel = pillDuration.label,
                    onNextAction = {
                        pillDuration = getNextPillDuration(pillDuration)
                        ActionPrefs.setPillDuration(context, pillDuration)
                        val intent = Intent("com.example.nothingaction.TEST_ANIM")
                        intent.setPackage(context.packageName)
                        context.sendBroadcast(intent)
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))

                var selectedColor by remember { mutableStateOf(ActionPrefs.getPillColor(context)) }
                val colors = listOf(
                    "#D71921", // Nothing Red
                    "#FFFFFF", // Pure Glyph White
                    "#FFD600", // Cyber Yellow
                    "#00E5FF", // Neon Cyan
                    "#00E676", // Matrix Green
                    "#D500F9"  // Electric Violet
                )

                Text(
                    text = "PILL ACCENT COLOR",
                    color = TextWhite,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
                ) {
                    colors.forEach { hex ->
                        val color = Color(android.graphics.Color.parseColor(hex))
                        val isSelected = selectedColor == hex
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 2.dp else 0.dp,
                                    color = if (isSelected) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable {
                                    selectedColor = hex
                                    ActionPrefs.setPillColor(context, hex)
                                    val intent = Intent("com.example.nothingaction.TEST_ANIM")
                                    intent.setPackage(context.packageName)
                                    context.sendBroadcast(intent)
                                }
                        )
                    }
                }

                Text(
                    text = "FEEDBACK",
                    color = BorderGrey,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(bottom = 24.dp)
                )

                GenericSelectorRow(
                    title = "HAPTIC FEEDBACK",
                    currentLabel = hapticType.label,
                    onNextAction = {
                        hapticType = getNextHapticType(hapticType)
                        ActionPrefs.setHapticType(context, hapticType)
                    }
                )
            }
        }
    }
}

@Composable
fun ActionSelectorRow(title: String, currentLabel: String, onNextAction: () -> Unit) {
    GenericSelectorRow(title, currentLabel, onNextAction)
}

@Composable
fun GenericSelectorRow(title: String, currentLabel: String, onNextAction: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            color = TextWhite,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )

        Box(
            modifier = Modifier
                .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
                .clickable { onNextAction() }
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                text = currentLabel,
                color = NothingRed,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
    }
}



private fun getNextAnimStyle(current: ActionPrefs.AnimationStyle): ActionPrefs.AnimationStyle {
    val values = ActionPrefs.AnimationStyle.values()
    return values[(current.ordinal + 1) % values.size]
}

private fun getNextHapticType(current: ActionPrefs.HapticType): ActionPrefs.HapticType {
    val values = ActionPrefs.HapticType.values()
    return values[(current.ordinal + 1) % values.size]
}

private fun getNextPillDuration(current: ActionPrefs.PillDuration): ActionPrefs.PillDuration {
    val values = ActionPrefs.PillDuration.values()
    return values[(current.ordinal + 1) % values.size]
}

@Composable
fun StatusBadge(isActive: Boolean) {
    val statusText = if (isActive) "ACTIVE" else "INACTIVE"
    val statusColor = if (isActive) NothingRed else BorderGrey

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .border(1.dp, BorderGrey, RoundedCornerShape(8.dp))
            .background(CardDark, RoundedCornerShape(8.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(statusColor)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "ESSENTIAL KEY // $statusText",
            color = TextWhite,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
fun DottedDivider() {
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
    ) {
        drawLine(
            color = BorderGrey,
            start = Offset(0f, 0f),
            end = Offset(size.width, 0f),
            strokeWidth = 4f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 15f), 0f)
        )
    }
}

@Composable
fun NothingCard(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, BorderGrey, RoundedCornerShape(16.dp))
            .background(CardDark, RoundedCornerShape(16.dp))
    ) {
        content()
    }
}

@Composable
fun NothingButton(text: String, isPrimary: Boolean, onClick: () -> Unit) {
    val bgColor = if (isPrimary) TextWhite else CardDark
    val contentColor = if (isPrimary) OledBlack else TextWhite
    val borderColor = if (isPrimary) TextWhite else BorderGrey

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .background(bgColor, RoundedCornerShape(8.dp))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.uppercase(),
            color = contentColor,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 2.sp,
            fontSize = 14.sp
        )
    }
}
