package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AiParsedMilestone
import com.example.data.AiTaskState
import com.example.data.BuilderPassport
import com.example.data.MONTH_SHORT_NAMES
import com.example.data.MilestoneStamp
import com.example.data.StampCategory
import com.example.data.monthShortName
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StampAmber
import com.example.ui.theme.StampCrimson
import com.example.ui.theme.StampForest
import com.example.ui.theme.StampIndigo
import com.example.ui.theme.StampPlum
import java.util.Calendar

fun stampCategoryColor(category: StampCategory): Color = when (category) {
    StampCategory.SHIPPED -> StampIndigo
    StampCategory.LEARNING -> StampForest
    StampCategory.MILESTONE -> StampCrimson
    StampCategory.COLLAB -> StampAmber
    StampCategory.IMPACT -> StampPlum
}

@Composable
fun GuillocheBackgroundCanvas(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 1.dp.toPx())
        val baseRadius = size.minDimension * 0.42f
        val centerRight = Offset(size.width * 0.94f, size.height * 0.56f)
        for (i in 0..8) {
            drawCircle(
                color = tint.copy(alpha = 0.055f),
                radius = baseRadius * (0.45f + i * 0.16f),
                center = centerRight,
                style = stroke
            )
        }
        val step = 18.dp.toPx()
        var y = step
        while (y < size.height) {
            drawLine(
                color = tint.copy(alpha = 0.028f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 0.8.dp.toPx()
            )
            y += step
        }
    }
}

@Composable
fun OfficialStampSeal(
    code: String,
    subtext: String,
    tint: Color,
    rotationDegrees: Float = -12f,
    size: Dp = 66.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .rotate(rotationDegrees)
            .border(width = 2.dp, color = tint.copy(alpha = 0.78f), shape = CircleShape)
            .padding(3.dp)
            .border(width = 0.8.dp, color = tint.copy(alpha = 0.55f), shape = CircleShape)
            .background(tint.copy(alpha = 0.06f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = code.uppercase(),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                color = tint,
                letterSpacing = 1.sp,
                lineHeight = 12.sp
            )
            Text(
                text = subtext.uppercase(),
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 8.sp,
                color = tint.copy(alpha = 0.85f),
                letterSpacing = 0.6.sp,
                lineHeight = 10.sp
            )
        }
    }
}

@Composable
fun EditProfileDialog(
    passport: BuilderPassport,
    onDismiss: () -> Unit,
    onSave: (fullName: String, roleTitle: String, location: String, language: String) -> Unit
) {
    var fullName by remember(passport) { mutableStateOf(passport.fullName) }
    var roleTitle by remember(passport) { mutableStateOf(passport.roleTitle) }
    var location by remember(passport) { mutableStateOf(passport.location) }
    var language by remember(passport) { mutableStateOf(passport.language.ifBlank { "hinglish" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Edit Passport Info",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { if (it.length <= 80) fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_full_name_input")
                )
                OutlinedTextField(
                    value = roleTitle,
                    onValueChange = { if (it.length <= 80) roleTitle = it },
                    label = { Text("Role / Craft") },
                    placeholder = { Text("e.g. Android Developer & Founder") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_role_input")
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { if (it.length <= 60) location = it },
                    label = { Text("City / Country") },
                    placeholder = { Text("e.g. Jaipur, IN") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_location_input")
                )
                Text(
                    text = "AI Biodata Language",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = language == "hinglish",
                        onClick = { language = "hinglish" },
                        label = { Text("Hinglish") }
                    )
                    FilterChip(
                        selected = language == "en",
                        onClick = { language = "en" },
                        label = { Text("English") }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(fullName, roleTitle, location, language) },
                enabled = fullName.isNotBlank(),
                modifier = Modifier.testTag("save_profile_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MilestoneEditorSheet(
    editingStamp: MilestoneStamp?,
    year: Int,
    aiParseState: AiTaskState,
    parsedDraft: AiParsedMilestone?,
    onRequestAiParse: (String) -> Unit,
    onConsumeDraft: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        category: StampCategory,
        month: Int,
        impactMetric: String,
        skillsText: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val defaultMonth = remember { Calendar.getInstance().get(Calendar.MONTH) + 1 }

    var quickNote by remember { mutableStateOf("") }
    var title by remember(editingStamp?.id) { mutableStateOf(editingStamp?.title.orEmpty()) }
    var description by remember(editingStamp?.id) { mutableStateOf(editingStamp?.description.orEmpty()) }
    var category by remember(editingStamp?.id) {
        mutableStateOf(editingStamp?.parsedCategory ?: StampCategory.SHIPPED)
    }
    var month by remember(editingStamp?.id) {
        mutableIntStateOf(editingStamp?.month ?: defaultMonth)
    }
    var impactMetric by remember(editingStamp?.id) {
        mutableStateOf(editingStamp?.impactMetric.orEmpty())
    }
    var skillsText by remember(editingStamp?.id) {
        mutableStateOf(editingStamp?.skills?.joinToString(", ").orEmpty())
    }

    LaunchedEffect(parsedDraft) {
        if (parsedDraft != null) {
            title = parsedDraft.title
            description = parsedDraft.description
            category = parsedDraft.category
            month = parsedDraft.month
            impactMetric = parsedDraft.impactMetric
            skillsText = parsedDraft.skills.joinToString(", ")
            onConsumeDraft()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .imePadding()
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (editingStamp == null) "New $year Passport Stamp" else "Edit Passport Stamp",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // AI Quick-Fill from casual Hinglish/English line
            if (editingStamp == null) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = AntiqueGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.stamps_ai_quick_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        OutlinedTextField(
                            value = quickNote,
                            onValueChange = { if (it.length <= 280) quickNote = it },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.stamps_ai_quick_hint),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_quick_note_input")
                        )
                        if (aiParseState is AiTaskState.Error) {
                            Text(
                                text = aiParseState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        OutlinedButton(
                            onClick = { onRequestAiParse(quickNote) },
                            enabled = quickNote.trim().length >= 6 && aiParseState !is AiTaskState.Working,
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("ai_quick_fill_button")
                        ) {
                            if (aiParseState is AiTaskState.Working) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Extracting…")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Auto-Fill with AI")
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 120) title = it },
                label = { Text("Achievement / Project Title *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("milestone_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 600) description = it },
                label = { Text("What did you build or achieve?") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("milestone_description_input")
            )

            // Stamp Category Picker
            Text(
                text = "STAMP CATEGORY",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StampCategory.entries.forEach { cat ->
                    val tint = stampCategoryColor(cat)
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.displayLabel) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = tint.copy(alpha = 0.16f),
                            selectedLabelColor = tint
                        )
                    )
                }
            }

            // Month Picker
            Text(
                text = "MONTH (${monthShortName(month)} $year)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MONTH_SHORT_NAMES.forEachIndexed { idx, label ->
                    val m = idx + 1
                    val selected = month == m
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { month = m }
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = impactMetric,
                onValueChange = { if (it.length <= 80) impactMetric = it },
                label = { Text("Impact / Result (Optional)") },
                placeholder = { Text("e.g. 500 users, won 1st place, shipped v1") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("milestone_impact_input")
            )

            OutlinedTextField(
                value = skillsText,
                onValueChange = { skillsText = it },
                label = { Text("Skills / Tools (comma-separated)") },
                placeholder = { Text("e.g. Kotlin, Compose, Firebase") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("milestone_skills_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        onSave(title, description, category, month, impactMetric, skillsText)
                    },
                    enabled = title.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("save_milestone_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}
