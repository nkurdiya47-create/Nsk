package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.AiTaskState
import com.example.data.BuilderPassport
import com.example.data.MilestoneStamp
import com.example.data.buildMrzLines
import com.example.data.buildPassportNumber
import com.example.ui.components.EditProfileDialog
import com.example.ui.components.GuillocheBackgroundCanvas
import com.example.ui.components.OfficialStampSeal
import com.example.ui.theme.AntiqueGold
import com.example.ui.theme.BrightBrass
import com.example.ui.theme.DeepPassportNavy
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.StampCrimson
import com.example.util.passportPhotoFile
import com.example.util.renderAndSharePassportCard
import com.example.util.savePickedPhotoLocally

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PassportScreen(
    uid: String,
    defaultName: String,
    selectedYear: Int,
    passport: BuilderPassport?,
    milestones: List<MilestoneStamp>,
    aiBiodataState: AiTaskState,
    onGenerateAiBiodata: (BuilderPassport, List<MilestoneStamp>) -> Unit,
    onUpdateProfile: (String, String, String, String) -> Unit,
    onToggleLanguage: (BuilderPassport) -> Unit,
    onNavigateToStamps: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showEditDialog by remember { mutableStateOf(false) }
    var photoVersion by remember { mutableIntStateOf(0) }

    val localPhoto = remember(uid, photoVersion) {
        passportPhotoFile(context, uid).takeIf { it.exists() }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val saved = savePickedPhotoLocally(context, uid, uri)
            if (saved != null) {
                photoVersion++
                onShowMessage("Passport portrait updated!")
            } else {
                onShowMessage("Could not load selected image.")
            }
        }
    }

    val displayPassport = passport ?: BuilderPassport(
        userId = uid,
        year = selectedYear,
        fullName = defaultName.ifBlank { "Builder" },
        roleTitle = "Builder & Creator",
        location = "India",
        passportNumber = buildPassportNumber(selectedYear, uid),
        language = "hinglish"
    )

    val (mrzLine1, mrzLine2) = remember(displayPassport, milestones.size) {
        buildMrzLines(displayPassport, milestones.size)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .widthIn(max = 580.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Compact Controls Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${displayPassport.year} Edition · ${milestones.size} stamped entries",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Language Toggle Chip (Hinglish / English)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleLanguage(displayPassport) }
                        .testTag("language_toggle_chip")
                ) {
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = "Switch AI language",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (displayPassport.language == "hinglish") "HI-EN" else "ENG",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // ===== OFFICIAL BUILDER PASSPORT BIODATA CARD =====
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, AntiqueGold.copy(alpha = 0.55f)),
                shadowElevation = 6.dp,
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("passport_biodata_card")
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Subtle guilloché security linework behind the biodata page
                    GuillocheBackgroundCanvas(
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.matchParentSize()
                    )

                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Top Deep Navy Official Header Band
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(DeepPassportNavy, MidnightNavy)
                                    )
                                )
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = stringResource(R.string.passport_republic_label),
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 10.sp,
                                        letterSpacing = 1.6.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrightBrass
                                    )
                                    Text(
                                        text = "${stringResource(R.string.passport_doc_label)} · ${displayPassport.year}",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "PASSPORT NO.",
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 8.sp,
                                        letterSpacing = 1.sp,
                                        color = Color.White.copy(alpha = 0.65f)
                                    )
                                    Text(
                                        text = displayPassport.passportNumber.ifBlank {
                                            buildPassportNumber(selectedYear, uid)
                                        },
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BrightBrass
                                    )
                                }
                            }
                        }

                        // Thin Gold Divider Rule
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(AntiqueGold, BrightBrass, AntiqueGold)
                                    )
                                )
                        )

                        // Portrait + Official Fields Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            // Passport-size 3:4 Portrait Photo Frame
                            Box(modifier = Modifier.width(114.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(3f / 4f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = 2.dp,
                                            color = AntiqueGold,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(
                                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                                )
                                            )
                                        }
                                        .testTag("passport_photo_picker")
                                ) {
                                    if (localPhoto != null) {
                                        AsyncImage(
                                            model = ImageRequest.Builder(context)
                                                .data(localPhoto)
                                                .memoryCacheKey("passport_photo_${uid}_$photoVersion")
                                                .diskCacheKey("passport_photo_${uid}_$photoVersion")
                                                .crossfade(true)
                                                .build(),
                                            contentDescription = stringResource(R.string.cd_passport_photo),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_builder_avatar),
                                            contentDescription = stringResource(R.string.cd_passport_photo),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }

                                    // Compact bottom camera pill hint
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .background(DeepPassportNavy.copy(alpha = 0.72f))
                                            .padding(vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Rounded.CameraAlt,
                                                contentDescription = null,
                                                tint = BrightBrass,
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (localPhoto != null) "CHANGE" else "ADD PHOTO",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 8.sp,
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                // Tilted Official Red Stamp Overlapping Bottom-Right
                                OfficialStampSeal(
                                    code = "${displayPassport.year}",
                                    subtext = "VERIFIED",
                                    tint = StampCrimson,
                                    rotationDegrees = -15f,
                                    size = 50.dp,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = 12.dp, y = 10.dp)
                                )
                            }

                            // Two-Row Official Passport Fields
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PassportField(
                                    label = "FULL NAME",
                                    value = displayPassport.fullName.ifBlank { "Builder" },
                                    emphasized = true
                                )
                                PassportField(
                                    label = "ROLE / CRAFT",
                                    value = displayPassport.roleTitle.ifBlank { "Creator & Builder" }
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        PassportField(
                                            label = "BASE",
                                            value = displayPassport.location.ifBlank { "India" }
                                        )
                                    }
                                    Box(modifier = Modifier.weight(0.75f)) {
                                        PassportField(
                                            label = "STAMPS",
                                            value = milestones.size.toString().padStart(2, '0')
                                        )
                                    }
                                }
                                if (displayPassport.aiArchetype.isNotBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, AntiqueGold.copy(alpha = 0.45f))
                                    ) {
                                        Text(
                                            text = displayPassport.aiArchetype.uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )

                        // AI Annual Biodata Summary Section
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "ANNUAL BIODATA SUMMARY",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (displayPassport.hasAiBiodata()) {
                                    Text(
                                        text = "AI CRAFTED",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = AntiqueGold
                                    )
                                }
                            }

                            if (displayPassport.aiBio.isNotBlank()) {
                                Text(
                                    text = displayPassport.aiBio,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            } else {
                                Text(
                                    text = if (milestones.isEmpty()) {
                                        "Apne saal ki achievements Stamps tab mein add karein, phir \"Generate AI Biodata\" tap karke apna poora Builder Passport banayein."
                                    } else {
                                        "You have ${milestones.size} stamp(s) ready for ${displayPassport.year}. Tap \"Generate AI Biodata\" below to turn them into your complete passport bio."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (displayPassport.aiMotto.isNotBlank()) {
                                Text(
                                    text = "“${displayPassport.aiMotto}”",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontStyle = FontStyle.Italic
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            val skillsToShow = if (displayPassport.aiSkills.isNotEmpty()) {
                                displayPassport.aiSkills
                            } else {
                                milestones.flatMap { it.skills }.distinct().take(6)
                            }
                            if (skillsToShow.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    skillsToShow.forEach { skill ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = skill,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Authentic Bottom Machine Readable Zone (MRZ)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = mrzLine1,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.1.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = mrzLine2,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.1.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // AI Error / Status Feedback Banner
            AnimatedVisibility(visible = aiBiodataState is AiTaskState.Error) {
                val msg = (aiBiodataState as? AiTaskState.Error)?.message.orEmpty()
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            // Primary Action: Generate AI Biodata
            Button(
                onClick = {
                    if (milestones.isEmpty()) {
                        onNavigateToStamps()
                    } else {
                        onGenerateAiBiodata(displayPassport, milestones)
                    }
                },
                enabled = aiBiodataState !is AiTaskState.Working,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("generate_ai_biodata_button")
            ) {
                if (aiBiodataState is AiTaskState.Working) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(R.string.passport_generating_ai))
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (milestones.isEmpty()) {
                            "Add Your First Stamp"
                        } else {
                            stringResource(R.string.passport_generate_ai)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            // Secondary Action Row: Edit Info + Share Passport Image Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { showEditDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("edit_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.passport_edit_profile))
                }

                OutlinedButton(
                    onClick = {
                        renderAndSharePassportCard(
                            context = context,
                            passport = displayPassport,
                            milestones = milestones,
                            localPhotoFile = localPhoto
                        ).onFailure { err ->
                            onShowMessage(err.localizedMessage ?: "Failed to export card image.")
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("share_passport_card_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.passport_share_card))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            passport = displayPassport,
            onDismiss = { showEditDialog = false },
            onSave = { name, role, location, lang ->
                onUpdateProfile(name, role, location, lang)
                showEditDialog = false
            }
        )
    }
}

@Composable
private fun PassportField(
    label: String,
    value: String,
    emphasized: Boolean = false
) {
    Column {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            letterSpacing = 1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = if (emphasized) {
                MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp)
            } else {
                MaterialTheme.typography.titleSmall
            },
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
