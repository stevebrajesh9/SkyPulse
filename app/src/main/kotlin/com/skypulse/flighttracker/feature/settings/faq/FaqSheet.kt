package com.skypulse.flighttracker.feature.settings.faq

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.skypulse.flighttracker.R
import com.skypulse.flighttracker.core.model.flight.ThemeMode
import com.skypulse.flighttracker.ui.animation.specs.LocalReducedMotion
import com.skypulse.flighttracker.ui.animation.specs.SkyPulseMotion
import com.skypulse.flighttracker.ui.animation.specs.bouncyPress
import com.skypulse.flighttracker.ui.design.controls.SheetHeader
import com.skypulse.flighttracker.ui.design.controls.skyPulseTextFieldColors
import com.skypulse.flighttracker.ui.design.sheets.AppleSheetOverlay
import com.skypulse.flighttracker.ui.design.surface.LocalDisplayCornerRadii
import com.skypulse.flighttracker.ui.design.theme.SkyPulseTheme

/**
 * Collapsible Help & FAQ sheet opened from the bottom of Settings -> About.
 */
@Composable
fun FaqSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onOpenFractionChanged: (Float) -> Unit = {}
) {
    AppleSheetOverlay(
        visible = visible,
        onDismiss = onDismiss,
        onOpenFractionChanged = onOpenFractionChanged,
        heightFraction = 0.90f
    ) { requestClose ->
        FaqSheetContent(onClose = requestClose)
    }
}

@Composable
internal fun FaqSheetContent(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = SkyPulseTheme.colors
    val cornerRadii = LocalDisplayCornerRadii.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scrollState = rememberScrollState()
    var searchQuery by remember { mutableStateOf("") }
    var expandedItemId by remember { mutableStateOf<String?>(null) }

    val localizedCategories = remember(context) {
        FaqCatalog.categories.map { category ->
            val title = FaqStringResMapper.titleResFor(category.id)?.let(context::getString) ?: category.title
            val items = category.items.map { item ->
                val q = FaqStringResMapper.questionResFor(item.id)?.let(context::getString) ?: item.question
                val a = FaqStringResMapper.answerResFor(item.id)?.let(context::getString) ?: item.answer
                item.copy(question = q, answer = a)
            }
            category.copy(title = title, items = items)
        }
    }
    val filteredCategories = remember(searchQuery, localizedCategories) {
        val tokens = searchQuery.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) localizedCategories
        else localizedCategories.mapNotNull { category ->
            val catLower = category.title.lowercase()
            val matched = category.items.filter { item ->
                val hay = "$catLower ${item.question.lowercase()} ${item.answer.lowercase()}"
                tokens.all { hay.contains(it) }
            }
            if (matched.isEmpty()) null else category.copy(items = matched)
        }
    }
    val matchCount = remember(filteredCategories) { filteredCategories.sumOf { it.items.size } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.sheetBackground)
            .imePadding()
            .navigationBarsPadding()
    ) {
        SheetHeader(
            title = stringResource(R.string.faq_title),
            subtitle = stringResource(R.string.faq_subtitle),
            onClose = onClose
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = {
                Text(
                    text = stringResource(R.string.faq_search_placeholder),
                    fontSize = 13.sp,
                    color = colors.textMuted
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_clear),
                            tint = colors.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            } else null,
            singleLine = true,
            textStyle = TextStyle(fontSize = 13.sp, color = colors.textPrimary),
            shape = RoundedCornerShape(14.dp),
            colors = skyPulseTextFieldColors(focusedAccent = colors.cyan),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        )

        if (searchQuery.isNotBlank()) {
            Text(
                text = if (matchCount == 1) {
                    stringResource(R.string.faq_results_one)
                } else {
                    stringResource(R.string.faq_results_many, matchCount)
                },
                fontSize = 11.sp,
                color = colors.textMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .padding(bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (filteredCategories.isEmpty()) {
                    Surface(
                        color = colors.cardSurface,
                        shape = RoundedCornerShape(cornerRadii.compactCardCornerRadius),
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.faq_no_results, searchQuery.trim()),
                            fontSize = 13.sp,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 24.dp)
                        )
                    }
                } else {
                    filteredCategories.forEach { category ->
                        FaqCategoryGroup(
                            category = category,
                            expandedItemId = expandedItemId,
                            cardRadius = cornerRadii.compactCardCornerRadius,
                            onToggleItem = { id ->
                                expandedItemId = if (expandedItemId == id) null else id
                            }
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, colors.sheetBackground)
                        )
                    )
            )
        }
    }
}

@Composable
private fun FaqCategoryGroup(
    category: FaqCategory,
    expandedItemId: String?,
    cardRadius: Dp,
    onToggleItem: (String) -> Unit
) {
    val colors = SkyPulseTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = category.title,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.1.sp,
            color = colors.textMuted,
            modifier = Modifier.padding(start = 4.dp)
        )
        Surface(
            color = colors.cardSurface,
            shape = RoundedCornerShape(cardRadius),
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                category.items.forEachIndexed { index, item ->
                    FaqAccordionRow(
                        item = item,
                        expanded = expandedItemId == item.id,
                        onClick = { onToggleItem(item.id) }
                    )
                    if (index < category.items.lastIndex) {
                        HorizontalDivider(
                            color = colors.cardBorder.copy(alpha = 0.65f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FaqAccordionRow(
    item: FaqItem,
    expanded: Boolean,
    onClick: () -> Unit
) {
    val colors = SkyPulseTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val interaction = remember { MutableInteractionSource() }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 90f else 0f,
        animationSpec = SkyPulseMotion.menuExpandSpec(reducedMotion),
        label = "faqChevron"
    )
    val expandEnter = remember(reducedMotion) {
        SkyPulseMotion.menuEnterTransition(reducedMotion)
    }
    val expandExit = remember(reducedMotion) {
        SkyPulseMotion.menuExitTransition(reducedMotion)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .bouncyPress(interaction, pressedScale = 0.985f)
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.question,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevronRotation }
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandEnter,
            exit = expandExit
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.cardElevated.copy(alpha = 0.5f))
                    .padding(horizontal = 14.dp, vertical = 11.dp)
            ) {
                Text(
                    text = item.answer,
                    fontSize = 12.sp,
                    color = colors.textSecondary,
                    lineHeight = 18.sp
                )
            }
        }
    }
}

@Preview(name = "FAQ Sheet Dark", widthDp = 412, heightDp = 820)
@Composable
private fun FaqSheetDarkPreview() {
    SkyPulseTheme(themeMode = ThemeMode.DARK) {
        FaqSheetContent(onClose = {})
    }
}

@Preview(name = "FAQ Sheet Light", widthDp = 412, heightDp = 820)
@Composable
private fun FaqSheetLightPreview() {
    SkyPulseTheme(themeMode = ThemeMode.LIGHT) {
        FaqSheetContent(onClose = {})
    }
}
