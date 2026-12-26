package com.example.ui.screens.devoptions

import android.app.NotificationManager
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.devoptions.DevOptionsDiagnosticsEngine
import com.example.data.devoptions.DevOptionsToolsEngine
import com.example.data.perf.PerformanceDiagnosticsManager
import com.example.model.DevLogLevel
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.DevOptionsViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

@Composable
fun DevOptionsToolsTab(
    viewModel: DevOptionsViewModel
) {
    val theme = LocalMetaTheme.current
    val context = LocalContext.current
    val activeTool by viewModel.activeToolSubKey.collectAsStateWithLifecycle()
    val consoleEntries by viewModel.consoleEntries.collectAsStateWithLifecycle()
    val benchmarks by viewModel.benchmarkResults.collectAsStateWithLifecycle()
    val lastSuite by viewModel.lastTestSuite.collectAsStateWithLifecycle()
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val perfSnapshot by PerformanceDiagnosticsManager.snapshot.collectAsStateWithLifecycle()
    val activeJobs = perfSnapshot.activeJobs
    val recentPerfErrorsCount = if (perfSnapshot.lastError != null) 1 else 0

    val toolTabs = remember {
        listOf(
            "console" to "Console",
            "json" to "JSON Lab",
            "anim" to "Anim Lab",
            "gesture" to "Gesture Lab",
            "network" to "Network",
            "api" to "API Mock",
            "notif" to "Notif",
            "tasks" to "Tasks",
            "errors" to "Errors",
            "tests" to "Tests",
            "bench" to "Bench",
            "datetime" to "Date/Time"
        )
    }

    Column(modifier = Modifier.fillMaxSize().testTag("dev_tools_tab")) {
        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
            DevMiniChipRow(
                items = toolTabs,
                selectedKey = activeTool,
                onSelect = { viewModel.openTool(it) },
                tagPrefix = "dev_tool"
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTool) {
                "console" -> {
                    item {
                        var cmd by remember { mutableStateOf("") }
                        DevCard {
                            DevSectionHeader("Developer Console", "Type 'help' for 19 internal commands")
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                DevOptionsToolsEngine.suggestedCommands.forEach { s ->
                                    DevGhostButton(s, onClick = { viewModel.runConsoleCommand(s) })
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = cmd,
                                    onValueChange = { cmd = it },
                                    placeholder = { Text("status, mem, get ..., search ...", color = theme.textTertiary) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("dev_console_input"),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = theme.textPrimary,
                                        unfocusedTextColor = theme.textPrimary,
                                        focusedBorderColor = theme.accent,
                                        unfocusedBorderColor = theme.border
                                    )
                                )
                                Spacer(Modifier.width(8.dp))
                                DevPrimaryButton(
                                    text = "Run",
                                    icon = Icons.Default.Send,
                                    testTag = "dev_console_run",
                                    onClick = {
                                        viewModel.runConsoleCommand(cmd)
                                        cmd = ""
                                    }
                                )
                            }
                        }
                    }
                    items(consoleEntries.reversed(), key = { it.id }) { e ->
                        DevCard(paddingDp = 10) {
                            Text("> ${e.input}", color = theme.accent, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                e.output,
                                color = if (e.isError) theme.errorColor else theme.textPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = theme.scaledSp(11f)
                            )
                        }
                    }
                }

                "json" -> item {
                    var jsonInput by remember { mutableStateOf(DevOptionsToolsEngine.sampleJsonPayload) }
                    var pathExpr by remember { mutableStateOf("$.summary.categories[0]") }
                    var jsonResult by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
                    var jsonMeta by remember { mutableStateOf("") }
                    DevCard {
                        DevSectionHeader("JSON Playground", "Format, minify, tree summary & path lookup")
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = jsonInput,
                            onValueChange = { jsonInput = it },
                            minLines = 5,
                            maxLines = 10,
                            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11f)),
                            modifier = Modifier.fillMaxWidth().testTag("dev_json_input"),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = theme.textPrimary,
                                unfocusedTextColor = theme.textPrimary,
                                focusedBorderColor = theme.accent,
                                unfocusedBorderColor = theme.border
                            )
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DevPrimaryButton(text = "Format", onClick = {
                                val r = DevOptionsToolsEngine.formatJson(jsonInput)
                                jsonMeta = r.detail
                                jsonResult = r.ok to (if (r.ok) r.output else r.detail)
                                if (r.ok) jsonInput = r.output
                            }, modifier = Modifier.weight(1f))
                            DevGhostButton(text = "Minify", onClick = {
                                val r = DevOptionsToolsEngine.minifyJson(jsonInput)
                                jsonMeta = r.detail
                                jsonResult = r.ok to (if (r.ok) r.output else r.detail)
                            }, modifier = Modifier.weight(1f))
                            DevGhostButton(text = "Tree", onClick = {
                                val r = DevOptionsToolsEngine.buildJsonTreeSummary(jsonInput)
                                jsonMeta = r.detail
                                jsonResult = r.ok to (if (r.ok) r.output else r.detail)
                            }, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = pathExpr,
                                onValueChange = { pathExpr = it },
                                label = { Text("JSON Path") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = theme.textPrimary,
                                    unfocusedTextColor = theme.textPrimary,
                                    focusedBorderColor = theme.accent,
                                    unfocusedBorderColor = theme.border
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                            DevGhostButton("Find", onClick = {
                                val r = DevOptionsToolsEngine.lookupJsonPath(jsonInput, pathExpr)
                                jsonMeta = r.detail
                                jsonResult = r.ok to (if (r.ok) r.output else r.detail)
                            })
                        }
                        jsonResult?.let { (ok, text) ->
                            Spacer(Modifier.height(8.dp))
                            Text(jsonMeta, color = if (ok) theme.successColor else theme.errorColor, fontSize = theme.scaledSp(10.5f))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(theme.cardHover)
                                    .padding(10.dp)
                            ) {
                                Text(text, color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11f))
                            }
                        }
                    }
                }

                "anim" -> item {
                    var toggled by remember { mutableStateOf(false) }
                    var durMs by remember { mutableFloatStateOf(300f) }
                    var useSpring by remember { mutableStateOf(false) }
                    val targetX by animateDpAsState(
                        targetValue = if (toggled) 210.dp else 0.dp,
                        animationSpec = if (useSpring) spring(dampingRatio = 0.5f, stiffness = 280f) else tween(durMs.toInt()),
                        label = "animLabBox"
                    )
                    DevCard {
                        DevSectionHeader("Animation Playground", "Test tween duration & spring bounce")
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.cardHover)
                                .border(1.dp, theme.border, RoundedCornerShape(12.dp))
                                .padding(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(x = targetX)
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.accent)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Duration: ${durMs.toInt()} ms", color = theme.textSecondary, fontSize = theme.scaledSp(11.5f))
                        Slider(
                            value = durMs,
                            onValueChange = { durMs = it },
                            valueRange = 50f..1000f,
                            colors = SliderDefaults.colors(thumbColor = theme.accent, activeTrackColor = theme.accent)
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DevPrimaryButton(text = "Animate", onClick = { toggled = !toggled }, modifier = Modifier.weight(1f), icon = Icons.Default.PlayArrow)
                            DevGhostButton(text = if (useSpring) "Mode: Spring" else "Mode: Tween", onClick = { useSpring = !useSpring }, modifier = Modifier.weight(1f))
                        }
                    }
                }

                "gesture" -> item {
                    var lastEvent by remember { mutableStateOf("Interact with the pad below") }
                    var dragX by remember { mutableFloatStateOf(0f) }
                    var dragY by remember { mutableFloatStateOf(0f) }
                    DevCard {
                        DevSectionHeader("Gesture Testing Playground", "Configured long-press: ${viewModel.longPressDurationMs()} ms")
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(theme.cardHover)
                                .border(1.dp, theme.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onTap = { lastEvent = "Tap @ (${it.x.roundToInt()}, ${it.y.roundToInt()})" },
                                        onDoubleTap = { lastEvent = "Double-Tap @ (${it.x.roundToInt()}, ${it.y.roundToInt()})" },
                                        onLongPress = { lastEvent = "Long-Press @ (${it.x.roundToInt()}, ${it.y.roundToInt()})" }
                                    )
                                }
                                .pointerInput(Unit) {
                                    detectDragGestures { _, amt ->
                                        dragX += amt.x
                                        dragY += amt.y
                                        lastEvent = "Drag Δ=(${dragX.roundToInt()}, ${dragY.roundToInt()})"
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset { IntOffset(dragX.roundToInt().coerceIn(-120, 120), dragY.roundToInt().coerceIn(-50, 50)) }
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(theme.accentContainer)
                                    .border(1.dp, theme.accent, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text("Tap / Double / Long / Drag", color = theme.accent, fontSize = theme.scaledSp(11.5f), fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(lastEvent, color = theme.textPrimary, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(11.5f))
                        Spacer(Modifier.height(4.dp))
                        DevGhostButton("Reset Offset", onClick = { dragX = 0f; dragY = 0f; lastEvent = "Offset reset" })
                    }
                }

                "network" -> item {
                    DevCard {
                        DevSectionHeader("Network & Offline Diagnostics")
                        Spacer(Modifier.height(6.dp))
                        DevKeyValueRow("INTERNET Permission", "Not Declared (Offline-first design)", valueColor = theme.successColor)
                        DevKeyValueRow("Cloud Telemetry", "Disabled (0 outbound calls)")
                        DevKeyValueRow("Local Diagnostics", "100% available offline")
                        DevKeyValueRow("Backup / Mapping IO", "Local SAF document URIs only")
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "MetaTools performs zero background network calls. Developer Options operates entirely on local device state.",
                            color = theme.textSecondary,
                            fontSize = theme.scaledSp(11.5f)
                        )
                    }
                }

                "api" -> item {
                    var endpoint by remember { mutableStateOf("local://metatools/v3/catalog/stats") }
                    var mockResp by remember { mutableStateOf<String?>(null) }
                    DevCard {
                        DevSectionHeader("Local API Mock Playground", "Safe offline simulator — never exposes credentials")
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = endpoint,
                            onValueChange = { endpoint = it },
                            label = { Text("Local Mock Route") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = theme.textPrimary,
                                unfocusedTextColor = theme.textPrimary,
                                focusedBorderColor = theme.accent,
                                unfocusedBorderColor = theme.border
                            )
                        )
                        Spacer(Modifier.height(8.dp))
                        DevPrimaryButton("Simulate GET", icon = Icons.Default.PlayArrow, onClick = {
                            mockResp = """
                                HTTP/1.1 200 OK (local-mock • 0ms network)
                                {
                                  "route": "$endpoint",
                                  "appVersion": "3.55.81",
                                  "offline": true,
                                  "settingsModified": ${viewModel.modifiedCount()}
                                }
                            """.trimIndent()
                        })
                        mockResp?.let { resp ->
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(theme.cardHover).padding(10.dp)) {
                                Text(resp, color = theme.successColor, fontFamily = FontFamily.Monospace, fontSize = theme.scaledSp(10.5f))
                            }
                        }
                    }
                }

                "notif" -> item {
                    val channels = remember { DevOptionsDiagnosticsEngine.inspectNotificationChannels(context) }
                    var title by remember { mutableStateOf("MetaTools Diagnostic Test") }
                    var body by remember { mutableStateOf("Local alert fired from Developer Options v3.55.81") }
                    DevCard {
                        DevSectionHeader("Notification Testing Center")
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = theme.textPrimary, unfocusedTextColor = theme.textPrimary, focusedBorderColor = theme.accent, unfocusedBorderColor = theme.border)
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = body, onValueChange = { body = it }, label = { Text("Body") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = theme.textPrimary, unfocusedTextColor = theme.textPrimary, focusedBorderColor = theme.accent, unfocusedBorderColor = theme.border)
                        )
                        Spacer(Modifier.height(8.dp))
                        DevPrimaryButton("Send Local Test Notification", icon = Icons.Default.Notifications, onClick = {
                            viewModel.sendLocalTestNotification(title, body, NotificationManager.IMPORTANCE_DEFAULT)
                        })
                        Spacer(Modifier.height(10.dp))
                        Text("Registered Channels (${channels.size}):", color = theme.textTertiary, fontSize = theme.scaledSp(11f), fontWeight = FontWeight.Bold)
                        channels.forEach { (id, name, imp) ->
                            DevKeyValueRow(name.ifBlank { id }, "importance=$imp")
                        }
                    }
                }

                "tasks" -> item {
                    DevCard {
                        DevSectionHeader("Task & Thread Manager", "Active coroutine jobs & JVM threads")
                        Spacer(Modifier.height(6.dp))
                        DevKeyValueRow("Active Threads", "${Thread.activeCount()}")
                        DevKeyValueRow("Tracked Background Jobs", "${activeJobs.size}")
                        activeJobs.forEach { j ->
                            DevKeyValueRow(j.title, j.stage.label)
                        }
                        if (activeJobs.isEmpty()) {
                            Text("No heavy background jobs currently running.", color = theme.successColor, fontSize = theme.scaledSp(11.5f))
                        }
                    }
                }

                "errors" -> {
                    item {
                        DevCard {
                            DevSectionHeader(
                                "Error & Internal Log Center",
                                "${logs.size} buffered logs • $recentPerfErrorsCount perf error(s)",
                                trailing = {
                                    DevGhostButton("Clear", icon = Icons.Default.Delete, onClick = { viewModel.clearLogs() })
                                }
                            )
                            Spacer(Modifier.height(6.dp))
                            DevGhostButton("Export Redacted Logs", onClick = {
                                viewModel.shareText(viewModel.exportLogsRedacted(), "Developer Logs (Redacted)")
                            })
                        }
                    }
                    items(logs.take(50), key = { it.id }) { l ->
                        val col = when (l.level) {
                            DevLogLevel.ERROR -> theme.errorColor
                            DevLogLevel.WARNING -> theme.warningColor
                            DevLogLevel.INFO -> theme.infoColor
                            else -> theme.textSecondary
                        }
                        val ts = remember(l.timestamp) { SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(l.timestamp)) }
                        Text(
                            "$ts [${l.level.short}] ${l.tag}: ${l.message}",
                            color = col,
                            fontFamily = FontFamily.Monospace,
                            fontSize = theme.scaledSp(10.5f),
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }

                "tests" -> item {
                    DevCard {
                        DevSectionHeader(
                            "Automated Self-Test Center",
                            "Verify catalog, search, storage, migration & math",
                            trailing = {
                                DevPrimaryButton("Run Suite", icon = Icons.Default.BugReport, testTag = "dev_run_tests_btn", onClick = { viewModel.runAutomatedTests() })
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        lastSuite?.let { suite ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DevStatTile("Passed", "${suite.passed}", Modifier.weight(1f), valueColor = theme.successColor)
                                DevStatTile("Failed", "${suite.failed}", Modifier.weight(1f), valueColor = if (suite.failed == 0) theme.successColor else theme.errorColor)
                                DevStatTile("Duration", "${suite.durationMs} ms", Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(8.dp))
                            suite.items.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                        Text(item.detail, color = theme.textSecondary, fontSize = theme.scaledSp(10.5f))
                                    }
                                    DevBadge(if (item.passed) "PASS" else "FAIL", if (item.passed) theme.successColor else theme.errorColor)
                                }
                            }
                        } ?: Text("Tap 'Run Suite' to execute 10 built-in verification checks.", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                    }
                }

                "bench" -> item {
                    DevCard {
                        DevSectionHeader(
                            "Performance Benchmark Lab",
                            "Repeat timing across search, JSON, storage & WCAG",
                            trailing = {
                                DevPrimaryButton("Run", icon = Icons.Default.Speed, onClick = { viewModel.runBenchmarks() })
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        if (benchmarks.isEmpty()) {
                            Text("Tap 'Run' to measure real on-device execution timings.", color = theme.textSecondary, fontSize = theme.scaledSp(12f))
                        } else {
                            benchmarks.forEach { b ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(b.name, color = theme.textPrimary, fontSize = theme.scaledSp(12f), fontWeight = FontWeight.SemiBold)
                                        Text(b.detail, color = theme.textTertiary, fontSize = theme.scaledSp(10.5f))
                                    }
                                    Text(
                                        "${"%.2f".format(b.avgMs)} ms",
                                        color = theme.accent,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = theme.scaledSp(12f)
                                    )
                                }
                            }
                        }
                    }
                }

                "datetime" -> item {
                    val now = remember { System.currentTimeMillis() }
                    val iso = remember(now) { SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.US).format(Date(now)) }
                    val utc = remember(now) {
                        SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
                            timeZone = TimeZone.getTimeZone("UTC")
                        }.format(Date(now))
                    }
                    DevCard {
                        DevSectionHeader("Date / Time & Timezone Tester")
                        Spacer(Modifier.height(6.dp))
                        DevKeyValueRow("Epoch ms", "$now")
                        DevKeyValueRow("ISO-8601 Local", iso)
                        DevKeyValueRow("UTC", utc)
                        DevKeyValueRow("Time Zone ID", TimeZone.getDefault().id)
                        DevKeyValueRow("Locale Format", SimpleDateFormat.getDateTimeInstance().format(Date(now)))
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}
