package com.example.ui.screens.direct

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.direct.DirectPreferencesRegistry
import com.example.data.direct.DirectSettingType
import com.example.ui.components.preset.PresetSurfaceCard
import com.example.ui.theme.LocalMetaTheme

@Composable
fun DirectSettingsBrowserScreen(
    values: Map<String, String>,
    statusBanner: String?,
    errorMessage: String?,
    onDismissBanner: () -> Unit,
    onBackClick: () -> Unit,
    onUpdateValue: (String, String) -> Unit,
    onResetDefaults: () -> Unit
) {
    val theme = LocalMetaTheme.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var selectedCategory by remember { mutableStateOf("All") }
    var search by remember { mutableStateOf("") }

    val categories = remember { listOf("All") + DirectPreferencesRegistry.categories }
    val filtered = remember(search, selectedCategory) {
        DirectPreferencesRegistry.search(search, selectedCategory)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.background)
            .padding(top = statusTop, bottom = navBottom)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("direct_settings_back_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Direct Settings", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text("${filtered.size} of ${DirectPreferencesRegistry.totalCount} local controls (DataStore)", color = theme.textSecondary, fontSize = 11.sp)
            }
            IconButton(onClick = onResetDefaults, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Default.RestartAlt, "Reset defaults", tint = theme.textSecondary)
            }
        }

        DirectBannerBar(statusBanner, errorMessage, onDismissBanner)

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search ${DirectPreferencesRegistry.totalCount} local Direct settings…") },
            leadingIcon = { Icon(Icons.Default.Search, null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
                .testTag("direct_settings_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text(cat, fontSize = 11.sp) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "local_notice") {
                LocalOnlyModePill("All Direct settings are stored locally via Android DataStore. No cloud sync.")
            }

            if (selectedCategory == "Help") {
                item(key = "help_guide") {
                    PresetSurfaceCard(padding = 14.dp, accentBorder = true) {
                        Text("About Local Direct Messaging", color = theme.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "MetaTools Direct operates strictly on this device installation using Room database, Android DataStore, and app-private file storage. " +
                                "Messages, profiles, media, and notifications do not leave this device, and cross-device delivery or remote profile discovery is not available.",
                            color = theme.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            items(filtered, key = { it.id }) { item ->
                val currentValue = values[item.id] ?: item.defaultValue
                PresetSurfaceCard(padding = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.category, color = theme.accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = item.title,
                                color = theme.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.description,
                                color = theme.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        when (item.type) {
                            DirectSettingType.TOGGLE -> {
                                Switch(
                                    checked = currentValue.toBooleanStrictOrNull() ?: false,
                                    onCheckedChange = { onUpdateValue(item.id, it.toString()) }
                                )
                            }
                            DirectSettingType.SELECT -> {
                                var expanded by remember { mutableStateOf(false) }
                                Column {
                                    OutlinedButton(onClick = { expanded = true }) {
                                        Text(currentValue, fontSize = 11.sp, maxLines = 1)
                                    }
                                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                        item.options.forEach { opt ->
                                            DropdownMenuItem(
                                                text = { Text(opt) },
                                                onClick = {
                                                    onUpdateValue(item.id, opt)
                                                    expanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            DirectSettingType.SLIDER -> {
                                Text(
                                    text = "$currentValue ${item.unit}".trim(),
                                    color = theme.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    if (item.type == DirectSettingType.SLIDER) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val numeric = currentValue.toFloatOrNull() ?: item.defaultValue.toFloatOrNull() ?: item.minValue.toFloat()
                        Slider(
                            value = numeric.coerceIn(item.minValue.toFloat(), item.maxValue.toFloat()),
                            onValueChange = { onUpdateValue(item.id, it.toInt().toString()) },
                            valueRange = item.minValue.toFloat()..item.maxValue.toFloat()
                        )
                    }
                }
            }
        }
    }
}
