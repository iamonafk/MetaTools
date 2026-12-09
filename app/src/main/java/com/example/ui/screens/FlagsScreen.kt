package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.FlagCategory
import com.example.model.FlagSearchResult
import com.example.model.MappingSource
import com.example.model.MatchType
import com.example.model.SubFlag
import com.example.model.UniversalFlag
import com.example.ui.components.CategoryHeaderCard
import com.example.ui.components.FlagCard
import com.example.ui.theme.LocalMetaTheme
import com.example.viewmodel.MetaToolsViewModel

@Composable
fun FlagsScreen(
    viewModel: MetaToolsViewModel,
    modifier: Modifier = Modifier
) {
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val mappingSource by viewModel.mappingSource.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val expandedCategories by viewModel.expandedCategories.collectAsStateWithLifecycle()
    val expandedFlags by viewModel.expandedFlags.collectAsStateWithLifecycle()
    val categoryFlagsMap by viewModel.categoryFlagsMap.collectAsStateWithLifecycle()
    val categoryDisplayLimits by viewModel.categoryDisplayLimits.collectAsStateWithLifecycle()

    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
    val recentSearches by viewModel.recentSearches.collectAsStateWithLifecycle()

    val focusManager = LocalFocusManager.current
    val theme = LocalMetaTheme.current
    val searchCfg = theme.config.searchUi
    val hasPhoto = !theme.activePhoto.internalFilePath.isNullOrBlank()
    val searchBg = searchCfg.backgroundColorOverride?.let { androidx.compose.ui.graphics.Color(it) }
        ?: (if (hasPhoto) theme.cardContainerColor().copy(alpha = 0.90f) else theme.cardContainerColor())
    val searchBorder = searchCfg.borderColorOverride?.let { androidx.compose.ui.graphics.Color(it) } ?: theme.border
    val searchRadius = when (searchCfg.shapeStyle) {
        com.example.model.SearchFieldShape.SHARP -> 6.dp
        com.example.model.SearchFieldShape.ROUNDED -> 12.dp
        com.example.model.SearchFieldShape.PILL -> theme.searchRadius
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 2.dp)
    ) {
        // Top Search Field & Controls Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            // Rounded Search Field (Themed)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(theme.searchHeight)
                    .clip(RoundedCornerShape(searchRadius))
                    .background(searchBg)
                    .then(
                        if (searchCfg.showBorder) {
                            Modifier.border(
                                searchCfg.borderWidthDp.coerceIn(0.5f, 3f).dp,
                                searchBorder,
                                RoundedCornerShape(searchRadius)
                            )
                        } else Modifier
                    )
                    .padding(horizontal = searchCfg.horizontalPaddingDp.coerceIn(8, 24).dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_search),
                        contentDescription = "Search",
                        tint = searchCfg.iconColorOverride?.let { androidx.compose.ui.graphics.Color(it) }
                            ?: (if (searchQuery.isNotEmpty()) theme.searchHighlight else theme.textSecondary),
                        modifier = Modifier.size(20.dp)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Search flags, universe, sub-flags...",
                                color = searchCfg.placeholderColorOverride?.let { androidx.compose.ui.graphics.Color(it) }
                                    ?: theme.textTertiary,
                                fontFamily = theme.fontInput,
                                fontSize = theme.scaledSp(searchCfg.textSizeSp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.onSearchQueryChanged(it) },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = searchCfg.textColorOverride?.let { androidx.compose.ui.graphics.Color(it) }
                                    ?: theme.textPrimary,
                                fontFamily = theme.fontInput,
                                fontSize = theme.scaledSp(searchCfg.textSizeSp),
                                fontWeight = FontWeight.Normal
                            ),
                            cursorBrush = SolidColor(
                                searchCfg.cursorColorOverride?.let { androidx.compose.ui.graphics.Color(it) }
                                    ?: theme.searchHighlight
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    focusManager.clearFocus()
                                    viewModel.executeSearch(searchQuery)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("flags_search_input")
                        )
                    }

                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.clearSearch() },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Clear,
                                contentDescription = "Clear search",
                                tint = searchCfg.clearIconColorOverride?.let { androidx.compose.ui.graphics.Color(it) }
                                    ?: theme.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Mapping Source Status & Switch bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(theme.cardHover.copy(alpha = if (hasPhoto) 0.9f else theme.cardAlpha))
                    .border(theme.cardBorderWidth, theme.border, RoundedCornerShape(8.dp))
                    .clickable { viewModel.openSourceDialog() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = theme.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (mappingSource?.isCustom == true) "Custom: " else "Built-in: ",
                        color = theme.textTertiary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = mappingSource?.name ?: "Loading...",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(12f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(theme.accentContainer)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${mappingSource?.totalFlags ?: 0} flags",
                            color = theme.accent,
                            fontFamily = theme.fontButton,
                            fontSize = theme.scaledSp(11f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Switch mapping",
                        tint = theme.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Recent Searches Chips
            if (searchCfg.showRecentSearchChips && recentSearches.isNotEmpty() && searchQuery.isEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(vertical = 2.dp)
                ) {
                    items(recentSearches) { query ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(searchCfg.chipRadiusDp.coerceIn(4, 24).dp))
                                .background(
                                    searchCfg.chipBackgroundColorOverride?.let { androidx.compose.ui.graphics.Color(it) }
                                        ?: theme.cardContainerColor()
                                )
                                .border(
                                    theme.cardBorderWidth,
                                    theme.border,
                                    RoundedCornerShape(searchCfg.chipRadiusDp.coerceIn(4, 24).dp)
                                )
                                .clickable { viewModel.executeSearch(query) }
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = null,
                                tint = theme.textTertiary,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = query,
                                color = searchCfg.chipTextColorOverride?.let { androidx.compose.ui.graphics.Color(it) }
                                    ?: theme.textSecondary,
                                fontFamily = theme.fontBody,
                                fontSize = theme.scaledSp(11.5f)
                            )
                        }
                    }
                }
            }
        }

        // Main Content Area
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = theme.progressActive,
                        modifier = Modifier.size(40.dp),
                        strokeWidth = 3.dp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Loading and indexing MetaConfigs...",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(13f)
                    )
                }
            }
        } else if (searchQuery.trim().isNotEmpty()) {
            // Search Results Mode
            SearchResultsView(
                query = searchQuery,
                results = searchResults,
                isSearching = isSearching,
                expandedFlagCodes = expandedFlags,
                onToggleFlag = { viewModel.toggleFlagExpansion(it) },
                onCopyUniversalName = { viewModel.copyUniversalFlagName(it) },
                onCopyUniversalCode = { viewModel.copyUniversalFlagCode(it) },
                onCopySubFlagName = { viewModel.copySubFlagName(it) },
                onCopySubFlagCode = { viewModel.copySubFlagCode(it) },
                onShareFlag = { viewModel.shareUniversalFlag(it) },
                onShareSubFlag = { viewModel.shareSubFlag(it) }
            )
        } else {
            // Categories List Mode
            CategoriesListView(
                categories = categories,
                expandedCategoryIds = expandedCategories,
                expandedFlagCodes = expandedFlags,
                categoryFlagsMap = categoryFlagsMap,
                categoryDisplayLimits = categoryDisplayLimits,
                onToggleCategory = { viewModel.toggleCategory(it) },
                onLoadMoreCategory = { viewModel.loadMoreCategoryFlags(it) },
                onToggleFlag = { viewModel.toggleFlagExpansion(it) },
                onCopyUniversalName = { viewModel.copyUniversalFlagName(it) },
                onCopyUniversalCode = { viewModel.copyUniversalFlagCode(it) },
                onCopySubFlagName = { viewModel.copySubFlagName(it) },
                onCopySubFlagCode = { viewModel.copySubFlagCode(it) },
                onShareFlag = { viewModel.shareUniversalFlag(it) },
                onShareSubFlag = { viewModel.shareSubFlag(it) }
            )
        }
    }
}

@Composable
private fun CategoriesListView(
    categories: List<FlagCategory>,
    expandedCategoryIds: Set<String>,
    expandedFlagCodes: Set<String>,
    categoryFlagsMap: Map<String, List<UniversalFlag>>,
    categoryDisplayLimits: Map<String, Int>,
    onToggleCategory: (String) -> Unit,
    onLoadMoreCategory: (String) -> Unit,
    onToggleFlag: (String) -> Unit,
    onCopyUniversalName: (UniversalFlag) -> Unit,
    onCopyUniversalCode: (UniversalFlag) -> Unit,
    onCopySubFlagName: (SubFlag) -> Unit,
    onCopySubFlagCode: (SubFlag) -> Unit,
    onShareFlag: (UniversalFlag) -> Unit,
    onShareSubFlag: (SubFlag) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("categories_list"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        categories.forEach { category ->
            val isExpanded = expandedCategoryIds.contains(category.id)
            val allFlags = categoryFlagsMap[category.id]

            item(key = "cat_hdr_${category.id}") {
                CategoryHeaderCard(
                    category = category,
                    isExpanded = isExpanded,
                    isLoadingFlags = isExpanded && allFlags == null,
                    isEmptyAfterLoad = isExpanded && allFlags != null && allFlags.isEmpty(),
                    onToggleCategory = { onToggleCategory(category.id) }
                )
            }

            if (isExpanded && !allFlags.isNullOrEmpty()) {
                val limit = categoryDisplayLimits[category.id] ?: 60
                val visibleSlice = if (allFlags.size <= limit) allFlags else allFlags.take(limit)

                items(
                    items = visibleSlice,
                    key = { flag -> "cat_flag_${category.id}_${flag.code}_${flag.name}" }
                ) { flag ->
                    FlagCard(
                        flag = flag,
                        isExpanded = expandedFlagCodes.contains(flag.code),
                        onToggleExpand = { onToggleFlag(flag.code) },
                        onCopyUniversalName = { onCopyUniversalName(flag) },
                        onCopyUniversalCode = { onCopyUniversalCode(flag) },
                        onCopySubFlagName = onCopySubFlagName,
                        onCopySubFlagCode = onCopySubFlagCode,
                        onShareFlag = { onShareFlag(flag) },
                        onShareSubFlag = onShareSubFlag,
                        modifier = Modifier.padding(start = 6.dp, end = 6.dp)
                    )
                }

                if (visibleSlice.size < allFlags.size) {
                    item(key = "cat_more_${category.id}") {
                        val catTheme = LocalMetaTheme.current
                        OutlinedButton(
                            onClick = { onLoadMoreCategory(category.id) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = catTheme.accent),
                            shape = RoundedCornerShape(catTheme.buttonRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp)
                                .testTag("load_more_cat_${category.id}")
                        ) {
                            Text(
                                text = "Show more (${visibleSlice.size} of ${allFlags.size})",
                                fontFamily = catTheme.fontButton,
                                fontSize = catTheme.scaledSp(12.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultsView(
    query: String,
    results: List<FlagSearchResult>,
    isSearching: Boolean,
    expandedFlagCodes: Set<String>,
    onToggleFlag: (String) -> Unit,
    onCopyUniversalName: (UniversalFlag) -> Unit,
    onCopyUniversalCode: (UniversalFlag) -> Unit,
    onCopySubFlagName: (SubFlag) -> Unit,
    onCopySubFlagCode: (SubFlag) -> Unit,
    onShareFlag: (UniversalFlag) -> Unit,
    onShareSubFlag: (SubFlag) -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalMetaTheme.current
    Column(modifier = modifier.fillMaxSize()) {
        // Result summary header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "SEARCH RESULTS",
                color = theme.textTertiary,
                fontFamily = theme.fontCategoryHeader,
                fontSize = theme.scaledSp(11f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isSearching) {
                    CircularProgressIndicator(
                        color = theme.progressActive,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = "${results.size} match${if (results.size == 1) "" else "es"}",
                    color = theme.accent,
                    fontFamily = theme.fontBody,
                    fontSize = theme.scaledSp(12f),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (results.isEmpty() && !isSearching) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.SearchOff,
                        contentDescription = null,
                        tint = theme.textTertiary,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No flags match \"$query\"",
                        color = theme.textPrimary,
                        fontFamily = theme.fontHeading,
                        fontSize = theme.scaledSp(15f),
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Try searching by universal flag code, sub-flag name, or token words in any order",
                        color = theme.textSecondary,
                        fontFamily = theme.fontBody,
                        fontSize = theme.scaledSp(12f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            var searchVisibleLimit by remember(query, results.size) { mutableIntStateOf(60) }
            val visibleResults = remember(results, searchVisibleLimit) {
                if (results.size <= searchVisibleLimit) results else results.take(searchVisibleLimit)
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("search_results_list"),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = visibleResults,
                    key = { result ->
                        if (result.matchedSubFlag != null) {
                            "sr_${result.universalFlag.code}_${result.matchedSubFlag.code}_${result.matchedSubFlag.name}"
                        } else {
                            "sr_${result.universalFlag.code}_${result.universalFlag.name}"
                        }
                    }
                ) { result ->
                    val flag = result.universalFlag
                    val isExpanded = expandedFlagCodes.contains(flag.code)

                    Column {
                        // Category pill above card
                        Row(
                            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(theme.cardHover)
                                    .border(1.dp, theme.border, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = flag.category,
                                    color = theme.textSecondary,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(10.5f),
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            if (result.matchType == MatchType.SUBFLAG_NAME || result.matchType == MatchType.SUBFLAG_CODE) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Matched Sub-Flag",
                                    color = theme.accent,
                                    fontFamily = theme.fontBody,
                                    fontSize = theme.scaledSp(10.5f),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        FlagCard(
                            flag = flag,
                            isExpanded = isExpanded || result.matchedSubFlag != null,
                            onToggleExpand = { onToggleFlag(flag.code) },
                            onCopyUniversalName = { onCopyUniversalName(flag) },
                            onCopyUniversalCode = { onCopyUniversalCode(flag) },
                            onCopySubFlagName = onCopySubFlagName,
                            onCopySubFlagCode = onCopySubFlagCode,
                            onShareFlag = { onShareFlag(flag) },
                            onShareSubFlag = onShareSubFlag,
                            highlightedSubFlag = result.matchedSubFlag
                        )
                    }
                }

                if (visibleResults.size < results.size) {
                    item(key = "sr_load_more") {
                        OutlinedButton(
                            onClick = { searchVisibleLimit += 60 },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = theme.accent),
                            shape = RoundedCornerShape(theme.buttonRadius),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_load_more")
                        ) {
                            Text(
                                text = "Show 60 more results (${visibleResults.size} of ${results.size})",
                                fontFamily = theme.fontButton,
                                fontSize = theme.scaledSp(12.5f),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
