package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.BuilderPassport
import com.example.data.MilestoneStamp
import com.example.data.buildMrzLines
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

fun passportPhotoFile(context: Context, uid: String): File {
    val safeUid = uid.filter { it.isLetterOrDigit() }.ifBlank { "default" }
    return File(context.filesDir, "passport_photo_$safeUid.jpg")
}

fun savePickedPhotoLocally(context: Context, uid: String, sourceUri: Uri): File? {
    return try {
        val resolver = context.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxDim / sampleSize > 900) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = resolver.openInputStream(sourceUri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val outFile = passportPhotoFile(context, uid)
        FileOutputStream(outFile).use { stream ->
            decoded.compress(Bitmap.CompressFormat.JPEG, 88, stream)
        }
        decoded.recycle()
        outFile
    } catch (_: Exception) {
        null
    }
}

fun renderAndSharePassportCard(
    context: Context,
    passport: BuilderPassport,
    milestones: List<MilestoneStamp>,
    localPhotoFile: File?
): Result<Unit> {
    return try {
        val width = 1080
        val height = 1480
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val navy = Color.parseColor("#14213D")
        val deepNavy = Color.parseColor("#0D172B")
        val gold = Color.parseColor("#B8861B")
        val brightGold = Color.parseColor("#D9B24C")
        val cream = Color.parseColor("#FBF8F1")
        val linen = Color.parseColor("#EFE7D6")
        val ink = Color.parseColor("#1A1E28")
        val muted = Color.parseColor("#5A6070")

        val serifTypeface = ResourcesCompat.getFont(context, R.font.playfair_display) ?: Typeface.SERIF
        val sansTypeface = ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) ?: Typeface.SANS_SERIF
        val monoTypeface = ResourcesCompat.getFont(context, R.font.jetbrains_mono) ?: Typeface.MONOSPACE

        // Outer parchment background
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E8E0CF") }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // Passport card surface
        val cardRect = RectF(44f, 44f, width - 44f, height - 44f)
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cream }
        canvas.drawRoundRect(cardRect, 36f, 36f, cardPaint)

        // Subtle guilloche lines
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(18, 20, 33, 61)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        for (i in 0..14) {
            val cy = 320f + i * 72f
            canvas.drawCircle(width - 140f, cy, 260f, linePaint)
        }

        // Top Navy Passport Header Band
        val headerRect = RectF(44f, 44f, width - 44f, 250f)
        val headerPath = Path().apply {
            addRoundRect(
                headerRect,
                floatArrayOf(36f, 36f, 36f, 36f, 0f, 0f, 0f, 0f),
                Path.Direction.CW
            )
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 44f, width.toFloat(), 250f, deepNavy, navy, Shader.TileMode.CLAMP)
        }
        canvas.drawPath(headerPath, headerPaint)

        // Gold hairline below header
        val goldRule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = brightGold }
        canvas.drawRect(44f, 250f, width - 44f, 258f, goldRule)

        val eyebrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brightGold
            textSize = 24f
            letterSpacing = 0.22f
            typeface = Typeface.create(monoTypeface, Typeface.BOLD)
        }
        canvas.drawText("REPUBLIC OF BUILDERS", 90f, 118f, eyebrowPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 58f
            typeface = Typeface.create(serifTypeface, Typeface.BOLD)
        }
        canvas.drawText("Builder Passport ${passport.year}", 90f, 192f, titlePaint)

        val serialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            textSize = 24f
            typeface = monoTypeface
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(passport.passportNumber.ifBlank { "BP-${passport.year}" }, width - 90f, 118f, serialPaint)

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brightGold
            textSize = 22f
            typeface = Typeface.create(monoTypeface, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText("${milestones.size} STAMPS", width - 90f, 190f, badgePaint)

        // Portrait Photo Frame (Passport 3:4 aspect)
        val photoFrame = RectF(90f, 306f, 390f, 706f)
        val photoBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gold
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        canvas.drawRoundRect(photoFrame, 18f, 18f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = linen })

        val portraitBitmap = try {
            if (localPhotoFile != null && localPhotoFile.exists()) {
                BitmapFactory.decodeFile(localPhotoFile.absolutePath)
            } else {
                BitmapFactory.decodeResource(context.resources, R.drawable.img_builder_avatar)
            }
        } catch (_: Exception) {
            null
        }
        if (portraitBitmap != null) {
            canvas.save()
            val clipPath = Path().apply {
                addRoundRect(RectF(96f, 312f, 384f, 700f), 14f, 14f, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
            val srcW = portraitBitmap.width.toFloat()
            val srcH = portraitBitmap.height.toFloat()
            val dstW = 288f
            val dstH = 388f
            val scale = maxOf(dstW / srcW, dstH / srcH)
            val drawW = srcW * scale
            val drawH = srcH * scale
            val left = 96f + (dstW - drawW) / 2f
            val top = 312f + (dstH - drawH) / 2f
            canvas.drawBitmap(portraitBitmap, null, RectF(left, top, left + drawW, top + drawH), null)
            canvas.restore()
            portraitBitmap.recycle()
        }
        canvas.drawRoundRect(photoFrame, 18f, 18f, photoBorder)

        // Official Stamp Emblem overlapping bottom-right of portrait
        canvas.save()
        canvas.rotate(-14f, 382f, 682f)
        val stampRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(210, 155, 34, 38)
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        canvas.drawCircle(382f, 682f, 58f, stampRing)
        val stampText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 155, 34, 38)
            textSize = 18f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(monoTypeface, Typeface.BOLD)
        }
        canvas.drawText("VERIFIED", 382f, 676f, stampText)
        canvas.drawText("${passport.year}", 382f, 699f, stampText)
        canvas.restore()

        // Biodata Fields Column (right of portrait)
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 20f
            letterSpacing = 0.14f
            typeface = Typeface.create(monoTypeface, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 36f
            typeface = Typeface.create(sansTypeface, Typeface.BOLD)
        }
        val subValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navy
            textSize = 28f
            typeface = Typeface.create(sansTypeface, Typeface.NORMAL)
        }

        val fx = 440f
        canvas.drawText("FULL NAME", fx, 340f, labelPaint)
        canvas.drawText(passport.fullName.ifBlank { "Builder" }.take(24), fx, 388f, valuePaint)

        canvas.drawText("ROLE / CRAFT", fx, 448f, labelPaint)
        canvas.drawText(passport.roleTitle.ifBlank { "Creator & Builder" }.take(28), fx, 488f, subValuePaint)

        canvas.drawText("ARCHETYPE", fx, 548f, labelPaint)
        canvas.drawText(
            passport.aiArchetype.ifBlank { "Annual Builder" }.take(26),
            fx,
            588f,
            Paint(subValuePaint).apply {
                color = gold
                typeface = Typeface.create(sansTypeface, Typeface.BOLD)
            }
        )

        canvas.drawText("BASE / LOCATION", fx, 646f, labelPaint)
        canvas.drawText(passport.location.ifBlank { "India" }.take(24), fx, 686f, subValuePaint)

        // Divider
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DAD0BC")
            strokeWidth = 2f
        }
        canvas.drawLine(90f, 760f, width - 90f, 760f, divPaint)

        // AI Annual Biodata Summary Section
        canvas.drawText("ANNUAL BIODATA SUMMARY", 90f, 808f, labelPaint)
        val bioText = passport.aiBio.ifBlank {
            "Logged ${milestones.size} builder stamps in ${passport.year}. Generate AI Biodata inside Builder Passport for a complete yearly summary."
        }
        val bioPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 27f
            typeface = sansTypeface
        }
        val bioLayout = StaticLayout.Builder.obtain(bioText, 0, bioText.length, bioPaint, width - 180)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(8f, 1.0f)
            .setMaxLines(4)
            .build()
        canvas.save()
        canvas.translate(90f, 826f)
        bioLayout.draw(canvas)
        canvas.restore()

        // Highlights
        val highlightsY = 995f
        canvas.drawText("KEY HIGHLIGHTS", 90f, highlightsY, labelPaint)
        val highlightsToDraw = if (passport.aiHighlights.isNotEmpty()) {
            passport.aiHighlights.take(3)
        } else {
            milestones.take(3).map { "${it.title} (${it.parsedCategory.displayLabel})" }
        }
        val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ink
            textSize = 24f
            typeface = sansTypeface
        }
        var currY = highlightsY + 38f
        highlightsToDraw.forEach { hl ->
            val bullet = "•  ${hl.take(64)}"
            canvas.drawText(bullet, 98f, currY, itemPaint)
            currY += 38f
        }

        // Skills line
        val skillsY = 1168f
        canvas.drawText("VERIFIED SKILLS", 90f, skillsY, labelPaint)
        val skillsList = if (passport.aiSkills.isNotEmpty()) {
            passport.aiSkills.take(7)
        } else {
            milestones.flatMap { it.skills }.distinct().take(7)
        }
        val skillsLine = skillsList.joinToString("  ·  ").ifBlank { "Building · Crafting · Learning" }
        canvas.drawText(
            skillsLine.take(56),
            90f,
            skillsY + 38f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navy
                textSize = 24f
                typeface = Typeface.create(monoTypeface, Typeface.BOLD)
            }
        )

        // Bottom MRZ Strip
        val mrzRect = RectF(44f, height - 210f, width - 44f, height - 44f)
        val mrzPath = Path().apply {
            addRoundRect(
                mrzRect,
                floatArrayOf(0f, 0f, 0f, 0f, 36f, 36f, 36f, 36f),
                Path.Direction.CW
            )
        }
        canvas.drawPath(mrzPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = linen })
        canvas.drawLine(44f, height - 210f, width - 44f, height - 210f, divPaint)

        val (mrz1, mrz2) = buildMrzLines(passport, milestones.size)
        val mrzPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = deepNavy
            textSize = 28f
            letterSpacing = 0.08f
            typeface = monoTypeface
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(mrz1, width / 2f, height - 134f, mrzPaint)
        canvas.drawText(mrz2, width / 2f, height - 92f, mrzPaint)

        // Save to cache/passports/ and launch share intent
        val shareDir = File(context.cacheDir, "passports").apply { mkdirs() }
        val file = File(shareDir, "builder_passport_${passport.year}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()

        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, contentUri)
            putExtra(
                Intent.EXTRA_TEXT,
                "My ${passport.year} Builder Passport — ${passport.fullName} (${milestones.size} stamps)"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Builder Passport"))
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
