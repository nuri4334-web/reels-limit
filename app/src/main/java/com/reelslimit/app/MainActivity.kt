package com.reelslimit.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme(),
            ) {
                HomeScreen()
            }
        }
    }
}

private fun formatSeconds(total: Long): String {
    val t = total.coerceAtLeast(0)
    val m = t / 60
    val s = t % 60
    return if (m == 0L) "$s sn" else "$m dk $s sn"
}

private fun openSafely(ctx: Context, vararg intents: Intent) {
    for (i in intents) {
        try {
            ctx.startActivity(i)
            return
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
    Toast.makeText(ctx, "Ayar ekranı açılamadı", Toast.LENGTH_SHORT).show()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var limit by remember { mutableIntStateOf(Store.limitMinutes(ctx)) }
    var chosen by remember { mutableStateOf(Store.isLimitChosen(ctx)) }
    var used by remember { mutableLongStateOf(Store.usedSeconds(ctx)) }
    var serviceOn by remember { mutableStateOf(Store.isServiceEnabled(ctx)) }
    var debug by remember { mutableStateOf(Store.isDebug(ctx)) }
    var titleTaps by remember { mutableIntStateOf(0) }
    var selectionMsg by remember { mutableStateOf<String?>(null) }
    var pendingLimit by remember { mutableStateOf<Int?>(null) }
    var confirmMsg by remember { mutableStateOf("") }
    var customText by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val entries by DebugLog.entries.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                used = Store.usedSeconds(ctx)
                serviceOn = Store.isServiceEnabled(ctx)
                delay(1000)
            }
        }
    }

    fun applyLimit(v: Int) {
        val wasChosen = chosen
        val old = limit
        Store.setLimitMinutes(ctx, v)
        limit = v
        chosen = true
        selectionMsg = Messages.selectionFor(v)
        if (wasChosen && v < old) {
            scope.launch { snackbar.showSnackbar(Messages.DECREASE_SNACKBAR) }
        }
    }

    fun onChipClick(v: Int) {
        if (chosen && v == limit) return
        if (chosen && v > limit) {
            confirmMsg = Messages.randomIncreaseConfirm()
            pendingLimit = v
        } else {
            applyLimit(v)
        }
    }

    val pending = pendingLimit
    if (pending != null) {
        AlertDialog(
            onDismissRequest = { pendingLimit = null },
            title = { Text("Limit artırılıyor") },
            text = { Text(confirmMsg) },
            confirmButton = {
                TextButton(onClick = {
                    pendingLimit = null
                    applyLimit(pending)
                }) { Text("Evet, boşa harcayacağım") }
            },
            dismissButton = {
                TextButton(onClick = { pendingLimit = null }) { Text("Vazgeçtim") }
            },
        )
    }

    val limitSec = limit * 60L
    val remaining = (limitSec - used).coerceAtLeast(0)
    val progress = if (limitSec > 0) (used.toFloat() / limitSec).coerceIn(0f, 1f) else 0f

    Scaffold(snackbarHost = { SnackbarHost(snackbar) }) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Reels Limit",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    titleTaps++
                    if (titleTaps >= 7) {
                        titleTaps = 0
                        debug = !debug
                        Store.setDebug(ctx, debug)
                        Toast.makeText(
                            ctx,
                            if (debug) "Debug modu açıldı" else "Debug modu kapandı",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
            )

            // Servis durumu
            Card(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(14.dp)
                            .background(if (serviceOn) Color(0xFF2E9E4F) else Color(0xFFD64545), CircleShape),
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        if (serviceOn) "Servis durumu: Açık" else "Servis durumu: Kapalı",
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            // Kullanım
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bugün", fontWeight = FontWeight.SemiBold)
                    Text("Instagram (tamamı) + YouTube Shorts, ortak süre", style = MaterialTheme.typography.bodySmall)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp),
                    )
                    Text("Kullanılan: ${formatSeconds(used)}")
                    Text("Kalan: ${formatSeconds(remaining)}")
                    if (remaining == 0L) Text("Bugünlük limit doldu.", color = MaterialTheme.colorScheme.error)
                }
            }

            // Limit seçimi
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Günlük limit", fontWeight = FontWeight.SemiBold)
                    if (!chosen) Text("Başlamak için bir limit seç (şimdilik varsayılan: $limit dk).")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (v in Store.LIMITS) {
                            FilterChip(
                                selected = chosen && v == limit,
                                onClick = { onChipClick(v) },
                                label = { Text("$v dk") },
                            )
                        }
                    }
                    // Manuel dakika girişi
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = customText,
                            onValueChange = { t -> customText = t.filter { it.isDigit() }.take(3) },
                            label = { Text("Kendin gir (dk)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        Button(onClick = {
                            val v = customText.toIntOrNull()
                            if (v == null || v < Store.MIN_LIMIT || v > Store.MAX_LIMIT) {
                                Toast.makeText(
                                    ctx,
                                    "${Store.MIN_LIMIT}–${Store.MAX_LIMIT} dk arası bir değer gir",
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                focus.clearFocus()
                                customText = ""
                                onChipClick(v)
                            }
                        }) { Text("Ayarla") }
                    }
                    if (chosen && limit !in Store.LIMITS) {
                        Text("Şu anki limit: $limit dk", fontWeight = FontWeight.SemiBold)
                    }
                    val msg = selectionMsg
                    if (msg != null) Text(msg, fontWeight = FontWeight.Medium)
                }
            }

            Button(
                onClick = { openSafely(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Erişilebilirlik ayarını aç") }

            OutlinedButton(
                onClick = {
                    openSafely(
                        ctx,
                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Pil optimizasyonunu kapat") }

            if (debug) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Debug: görülen view-id'ler (${entries.size})", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Instagram veya YouTube'u açıp Reels/Shorts'a gir, sonra buraya dön. Format: uygulama | id | açıklama",
                            fontSize = 12.sp,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, DebugLog.asText())
                                }
                                openSafely(ctx, Intent.createChooser(send, "Paylaş"))
                            }) { Text("Paylaş") }
                            OutlinedButton(onClick = { DebugLog.clear() }) { Text("Temizle") }
                        }
                        for (line in entries.takeLast(200)) {
                            Text(line, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
