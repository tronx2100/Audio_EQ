package com.audioeq.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.audioeq.audio.Ear
import com.audioeq.audio.HearingTestResult
import com.audioeq.model.OutputRoute
import com.audioeq.model.StoredHearingProfile
import com.audioeq.ui.HearingTestUiState
import com.audioeq.ui.HearingTestUiState.Phase
import com.audioeq.ui.l10n.Text
import com.audioeq.ui.theme.LocalMonetPalette
import com.audioeq.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.roundToInt

private val REFERENCE_COLOR = Color(0xFF9E9E9E)

private val LEFT_EAR_COLOR = Color(0xFF2F6FED)
private val RIGHT_EAR_COLOR = Color(0xFFE5484D)

// ---------------------------------------------------------------- main screen card

@Composable
fun HearingProfileCard(
    profile: StoredHearingProfile?,
    masterEnabled: Boolean,
    onStartTest: () -> Unit,
    onShowResult: () -> Unit,
    onSetCorrectionLevel: (Int) -> Unit = {},
    referenceAge: Int = com.audioeq.audio.AgeReference.DEFAULT_AGE,
    autoEqActive: Boolean = false,
    targetCurve: Int = 0,
    onSetTargetCurve: (Int) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val palette = LocalMonetPalette.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, palette.outlineV, RoundedCornerShape(22.dp))
            .testTag("hearing_profile_card"),
        shape = RoundedCornerShape(22.dp),
        color = palette.sCont.copy(alpha = if (masterEnabled) 1f else 0.6f)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Hearing, contentDescription = null, tint = palette.primary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Hearing profile",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    color = palette.onSurface
                )
            }
            if (profile == null) {
                Text(
                    text = "Test each ear with your headphones (about 4 min).",
                    fontSize = 13.sp,
                    color = palette.onVar
                )
                Button(
                    onClick = onStartTest,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("start_hearing_test_button")
                ) { Text("Start hearing test", maxLines = 1) }
            } else {
                val locale = LocalConfiguration.current.locales.get(0)
                val date = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).format(Date(profile.result.measuredAtMs))
                Text(
                    text = "Measured with ${profile.deviceLabel} on $date",
                    fontSize = 13.sp,
                    color = palette.onVar
                )
                Audiogram(profile.result, modifier = Modifier.fillMaxWidth().height(150.dp), referenceAge = referenceAge)
                Text(
                    text = "Hearing correction",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = palette.onSurface
                )
                Text(
                    text = "Balances what you hear less: the tones you miss come forward – the volume stays the same.",
                    fontSize = 12.sp,
                    color = palette.onVar
                )
                V7SegmentedRow(
                    options = listOf(0 to "Off", 1 to "Gentle", 2 to "Medium", 3 to "Strong"),
                    selectedValue = profile.correctionLevel.coerceIn(0, 3),
                    enabled = masterEnabled,
                    onSelect = onSetCorrectionLevel,
                    modifier = Modifier.testTag("hearing_correction_row")
                )
                Text(
                    text = "Tip: start with Gentle and move to Medium after a few days – your ears need time to get used to it.",
                    fontSize = 12.sp,
                    color = palette.onVar
                )
                if (autoEqActive && profile.correctionLevel > 0) {
                    Text(
                        text = "Tip: the hearing correction already balances your headphones – you usually don't need an extra AutoEq profile.",
                        fontSize = 12.sp,
                        color = palette.primary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = onShowResult,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Show result", maxLines = 1) }
                    OutlinedButton(
                        onClick = onStartTest,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) { Text("Test again", maxLines = 1) }
                }
            }
            Text(
                text = "Sound target",
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                color = palette.onSurface
            )
            Text(
                text = "Ears don't like it perfectly flat. Natural is what most people like best.",
                fontSize = 12.sp,
                color = palette.onVar
            )
            V7SegmentedRow(
                options = listOf(0 to "Neutral", 1 to "Natural", 2 to "Warm", 3 to "Clarity"),
                selectedValue = targetCurve.coerceIn(0, 3),
                enabled = masterEnabled,
                onSelect = onSetTargetCurve,
                modifier = Modifier.testTag("sound_target_row")
            )
        }
    }
}

// ---------------------------------------------------------------- test dialog

@Composable
fun HearingTestDialog(
    state: HearingTestUiState,
    activeRoute: OutputRoute,
    onStartVolumeSetup: () -> Unit,
    onStartSideCheck: () -> Unit,
    onAnswerSide: (Boolean) -> Unit,
    onRetrySide: () -> Unit,
    onAnswer: (Boolean) -> Unit,
    onResumeVolume: () -> Unit,
    onRefreshVolume: () -> Unit,
    onClose: () -> Unit,
    referenceAge: Int = com.audioeq.audio.AgeReference.DEFAULT_AGE,
    onSetReferenceAge: (Int) -> Unit = {}
) {
    val palette = LocalMonetPalette.current
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = palette.sCont) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (state.phase == Phase.RESULT) "Your hearing profile" else "Hearing test",
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp,
                        color = palette.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_hearing_test_button")) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = palette.onVar)
                    }
                }
                when (state.phase) {
                    Phase.INTRO -> IntroStep(activeRoute, onStartVolumeSetup)
                    Phase.SET_VOLUME -> SetVolumeStep(onStartSideCheck)
                    Phase.SIDE_CHECK -> SideCheckStep(onAnswerSide)
                    Phase.SIDE_WRONG -> SideWrongStep(onRetrySide)
                    Phase.TESTING -> QuestionStep(state, onAnswer)
                    Phase.VOLUME_CHANGED -> VolumeChangedStep(state, onResumeVolume)
                    Phase.RESULT -> state.result?.let { ResultStep(it, referenceAge, onSetReferenceAge, onClose) }
                    Phase.CLOSED -> Unit
                }
            }
        }
    }
}

@Composable
private fun BigText(text: String) {
    val palette = LocalMonetPalette.current
    Text(
        text = text,
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        color = palette.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Hint(text: String, color: Color = Color.Unspecified) {
    val palette = LocalMonetPalette.current
    Text(
        text = text,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = if (color == Color.Unspecified) palette.onVar else color,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun IntroStep(
    activeRoute: OutputRoute,
    onStart: () -> Unit
) {
    val palette = LocalMonetPalette.current
    val needsHeadphones = activeRoute == OutputRoute.SPEAKER
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Hint("1. Put on your headphones.", palette.onSurface)
        Hint("2. You'll hear short beeps: beep-beep-beep – and sometimes nothing at all.", palette.onSurface)
        Hint("3. Just answer honestly: do you hear something? Take all the time you need.", palette.onSurface)
        Spacer(Modifier.height(4.dp))
        Hint("Tinnitus? The test beeps wobble a little and come in threes – that's how you can tell them apart from the ringing in your ear.")
        Hint("Switch off your phone's own sound enhancements (for example Dolby Atmos) and sound modes in your headphones' app – they would change the beeps.")
        Hint("Takes about 4 minutes. Find a quiet place.")
    }
    if (needsHeadphones) {
        Hint("Please connect headphones – the test checks each ear on its own.", MaterialErrorColor())
    }
    Button(
        onClick = onStart,
        enabled = !needsHeadphones,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("hearing_test_go_button")
    ) { Text("Let's go", fontSize = 18.sp) }
    Hint("Not a medical test. The result shows how your ears hear compared with each other – with these headphones.")
}

@Composable
private fun MaterialErrorColor(): Color = androidx.compose.material3.MaterialTheme.colorScheme.error

@Composable
private fun AnswerButtons(
    yesText: String,
    noText: String,
    onYes: () -> Unit,
    onNo: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        Button(
            onClick = onYes,
            modifier = Modifier.weight(1f).height(72.dp).testTag("hearing_yes_button")
        ) { Text(yesText, fontSize = 20.sp) }
        OutlinedButton(
            onClick = onNo,
            modifier = Modifier.weight(1f).height(72.dp).testTag("hearing_no_button")
        ) { Text(noText, fontSize = 20.sp) }
    }
}

@Composable
private fun SetVolumeStep(onDone: () -> Unit) {
    Spacer(Modifier.height(24.dp))
    BigText("Set the volume")
    Hint("Please set your volume now so you can hear this tone clearly – on your phone or on your headphones. It should still feel comfortable, like quiet music.")
    Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("hearing_volume_ok_button")) {
        Text("That's good")
    }
    Hint("Please don't change the volume during the test.")
}

@Composable
private fun SideCheckStep(onAnswerSide: (Boolean) -> Unit) {
    Spacer(Modifier.height(24.dp))
    BigText("Where do you hear the beep?")
    Hint("Quick check that your headphones sit the right way round.")
    AnswerButtons("Left", "Right", onYes = { onAnswerSide(true) }, onNo = { onAnswerSide(false) })
    OutlinedButton(onClick = { onAnswerSide(false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text("I hear nothing")
    }
}

@Composable
private fun SideWrongStep(onRetry: () -> Unit) {
    Spacer(Modifier.height(24.dp))
    BigText("Please check your headphones")
    Hint("The left side (L) belongs on your left ear. If you heard nothing, turn the volume up a little.")
    Button(onClick = onRetry, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Try again") }
}

@Composable
private fun QuestionStep(state: HearingTestUiState, onAnswer: (Boolean) -> Unit) {
    val palette = LocalMonetPalette.current
    LinearProgressIndicator(
        progress = { state.progress },
        modifier = Modifier.fillMaxWidth().height(6.dp)
    )
    Text(
        text = "Question ${state.questionNumber}",
        fontSize = 13.sp,
        color = palette.onVar
    )
    Spacer(Modifier.height(32.dp))
    // deliberately no animation in sync with the tone: listen, don't watch
    BigText("Do you hear a beep?")
    Hint("Listen calmly – the beep comes and goes. Sometimes there is none.")
    Spacer(Modifier.height(16.dp))
    AnswerButtons("Yes", "No", onYes = { onAnswer(true) }, onNo = { onAnswer(false) })
}

@Composable
private fun VolumeChangedStep(state: HearingTestUiState, onResume: () -> Unit) {
    Spacer(Modifier.height(24.dp))
    BigText("The volume was changed")
    Hint("Please set it back to how it was at the start, then continue.")
    Hint("Now: ${state.currentVolume} · Start: ${state.startVolume}")
    Button(onClick = onResume, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Continue") }
}

@Composable
private fun ResultStep(
    result: HearingTestResult,
    referenceAge: Int,
    onSetReferenceAge: (Int) -> Unit,
    onDone: () -> Unit
) {
    val palette = LocalMonetPalette.current
    Audiogram(result, modifier = Modifier.fillMaxWidth().height(230.dp), referenceAge = referenceAge)
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("✕ Left ear", color = LEFT_EAR_COLOR, fontWeight = FontWeight.SemiBold)
        Text("○ Right ear", color = RIGHT_EAR_COLOR, fontWeight = FontWeight.SemiBold)
    }
    Text("Grey: typical at $referenceAge (guide value)", color = REFERENCE_COLOR, fontWeight = FontWeight.SemiBold)
    Text("Compare with age (optional):", fontSize = 13.sp, color = palette.onVar)
    V7SegmentedRow(
        options = com.audioeq.audio.AgeReference.AGES.map { it to "$it" },
        selectedValue = com.audioeq.audio.AgeReference.normalize(referenceAge),
        enabled = true,
        onSelect = onSetReferenceAge,
        modifier = Modifier.testTag("reference_age_row")
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.sLow, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        hearingSummary(result).forEach { Hint(it, palette.onSurface) }
    }
    Hint("Higher is better. 0 = your best hearing range. Arrow down = not heard even at the loudest step. Not a medical test.")
    Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) { Text("Done") }
}

// ---------------------------------------------------------------- audiogram

private fun freqLabel(hz: Int) = if (hz >= 1000) "${hz / 1000} kHz" else "$hz Hz"
private fun freqShort(hz: Int) = if (hz >= 1000) "${hz / 1000}k" else "$hz"

/** Classic hearing chart: frequency left→right, "hears less" downwards; left ✕ blue, right ○ red. */
@Composable
fun Audiogram(result: HearingTestResult, modifier: Modifier = Modifier, referenceAge: Int = com.audioeq.audio.AgeReference.DEFAULT_AGE) {
    val palette = LocalMonetPalette.current
    val gridColor = palette.outlineV
    val labelColor = palette.onVar
    val lossL = result.relativeLossDb(Ear.LEFT)
    val lossR = result.relativeLossDb(Ear.RIGHT)
    val refMax = result.frequenciesHz.maxOfOrNull { com.audioeq.audio.AgeReference.relativeLossDb(referenceAge, it) } ?: 0f
    val maxLoss = maxOf(30f, ceil((maxOf((lossL + lossR).maxOrNull() ?: 0f, refMax)) / 10f) * 10f)
    Canvas(modifier = modifier) {
        val padL = 34.dp.toPx()
        val padB = 34.dp.toPx()
        val padT = 6.dp.toPx()
        val padR = 10.dp.toPx()
        val w = size.width - padL - padR
        val h = size.height - padB - padT
        val fMin = ln(result.frequenciesHz.first().toFloat())
        val fMax = ln(result.frequenciesHz.last().toFloat())
        fun x(hz: Int) = padL + (ln(hz.toFloat()) - fMin) / (fMax - fMin) * w
        fun y(loss: Float) = padT + (loss.coerceIn(0f, maxLoss) / maxLoss) * h
        val paint = android.graphics.Paint().apply {
            isAntiAlias = true
            textSize = 10.sp.toPx()
            color = labelColor.toArgb()
        }
        var db = 0f
        while (db <= maxLoss) {
            val yy = y(db)
            drawLine(gridColor, Offset(padL, yy), Offset(padL + w, yy), strokeWidth = 1f)
            drawContext.canvas.nativeCanvas.drawText(if (db == 0f) "0" else "−${db.roundToInt()}", 2f, yy + 4f, paint)
            db += 10f
        }
        paint.textAlign = android.graphics.Paint.Align.CENTER
        result.frequenciesHz.forEach { hz ->
            drawLine(gridColor.copy(alpha = 0.5f), Offset(x(hz), padT), Offset(x(hz), padT + h), strokeWidth = 1f)
            drawContext.canvas.nativeCanvas.drawText(freqShort(hz), x(hz), size.height - 4f, paint)
        }
        // grey background: typical hearing at the chosen age (guide value)
        val ref = result.frequenciesHz.map { com.audioeq.audio.AgeReference.relativeLossDb(referenceAge, it) }
        val refPath = Path()
        val area = Path()
        area.moveTo(x(result.frequenciesHz.first()), y(0f))
        ref.forEachIndexed { i, l ->
            val px = x(result.frequenciesHz[i])
            val py = y(l)
            if (i == 0) refPath.moveTo(px, py) else refPath.lineTo(px, py)
            area.lineTo(px, py)
        }
        area.lineTo(x(result.frequenciesHz.last()), y(0f))
        area.close()
        drawPath(area, REFERENCE_COLOR.copy(alpha = 0.18f))
        drawPath(refPath, REFERENCE_COLOR.copy(alpha = 0.8f), style = Stroke(width = 3.dp.toPx()))

        fun curve(loss: List<Float>, color: Color, marker: (Offset) -> Unit) {
            val path = Path()
            loss.forEachIndexed { i, l ->
                val p = Offset(x(result.frequenciesHz[i]), y(l))
                if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            drawPath(path, color, style = Stroke(width = 2.dp.toPx()))
            loss.forEachIndexed { i, l -> marker(Offset(x(result.frequenciesHz[i]), y(l))) }
        }
        val m = 5.dp.toPx()
        curve(lossL, LEFT_EAR_COLOR) { p ->
            drawLine(LEFT_EAR_COLOR, Offset(p.x - m, p.y - m), Offset(p.x + m, p.y + m), strokeWidth = 2.5.dp.toPx())
            drawLine(LEFT_EAR_COLOR, Offset(p.x - m, p.y + m), Offset(p.x + m, p.y - m), strokeWidth = 2.5.dp.toPx())
        }
        curve(lossR, RIGHT_EAR_COLOR) { p ->
            drawCircle(RIGHT_EAR_COLOR, radius = m, center = p, style = Stroke(width = 2.5.dp.toPx()))
        }
        // "not heard even at the loudest step": small arrow down = at least this much
        fun arrows(notReached: List<Boolean>, loss: List<Float>, color: Color, dx: Float) {
            notReached.forEachIndexed { i, nr ->
                if (!nr) return@forEachIndexed
                val p = Offset(x(result.frequenciesHz[i]) + dx, y(loss[i]))
                val tip = Offset(p.x, p.y + 3.2f * m)
                drawLine(color, Offset(p.x, p.y + 1.3f * m), tip, strokeWidth = 2.dp.toPx())
                drawLine(color, tip, Offset(tip.x - 0.8f * m, tip.y - 0.8f * m), strokeWidth = 2.dp.toPx())
                drawLine(color, tip, Offset(tip.x + 0.8f * m, tip.y - 0.8f * m), strokeWidth = 2.dp.toPx())
            }
        }
        arrows(result.leftNotReached, lossL, LEFT_EAR_COLOR, -m)
        arrows(result.rightNotReached, lossR, RIGHT_EAR_COLOR, m)
    }
}

// ---------------------------------------------------------------- plain-language summary

/** Child-simple sentences about the result (English source, translated by the l10n layer). */
fun hearingSummary(r: HearingTestResult): List<String> {
    val lines = ArrayList<String>()
    for (ear in Ear.entries) {
        val loss = r.relativeLossDb(ear)
        val notReached = if (ear == Ear.LEFT) r.leftNotReached else r.rightNotReached
        // up to ~10 dB is normal variation (and low tones get masked by room noise): only mention 15 dB+
        val weak = loss.indices.filter { loss[it] >= 15f && !notReached[it] }
        val missing = loss.indices.filter { notReached[it] }
        val earName = if (ear == Ear.LEFT) "Left ear" else "Right ear"
        if (missing.isNotEmpty()) {
            val freqs = missing.joinToString(", ") { freqLabel(r.frequenciesHz[it]) }
            lines += "$earName: at $freqs you did not hear the beep even at the loudest step."
        }
        if (weak.isEmpty() && missing.isEmpty()) {
            lines += "$earName: hears evenly across all tones."
        } else if (weak.isNotEmpty()) {
            // one sentence per connected range, so a small low-tone dip is not averaged with a big
            // high-tone loss
            val ranges = ArrayList<MutableList<Int>>()
            for (i in weak) {
                if (ranges.isNotEmpty() && ranges.last().last() == i - 1) ranges.last() += i else ranges += mutableListOf(i)
            }
            for (range in ranges) {
                val avg = ((range.map { loss[it] }.average() / 5.0).roundToInt() * 5)
                lines += if (range.size == 1) {
                    "$earName: at ${freqLabel(r.frequenciesHz[range.first()])} you hear about $avg dB less than in your best range."
                } else {
                    "$earName: from ${freqLabel(r.frequenciesHz[range.first()])} to ${freqLabel(r.frequenciesHz[range.last()])} you hear about $avg dB less than in your best range."
                }
            }
        }
    }
    val diff = r.leftThresholdsDb.average() - r.rightThresholdsDb.average()
    val diffRounded = ((kotlin.math.abs(diff) / 5.0).roundToInt() * 5)
    if (diffRounded >= 5 && kotlin.math.abs(diff) >= 6) {
        lines += if (diff > 0) {
            "Overall your left ear hears about $diffRounded dB less than your right ear."
        } else {
            "Overall your right ear hears about $diffRounded dB less than your left ear."
        }
    }
    lines += when (r.reliability) {
        HearingTestResult.Reliability.HIGH -> "Very reliable: you never said yes when there was no beep."
        HearingTestResult.Reliability.OK ->
            "Reliable: ${r.catchFalseYes} of ${r.catchTrials} silent checks were answered with yes."
        HearingTestResult.Reliability.LOW ->
            "Not very reliable: ${r.catchFalseYes} of ${r.catchTrials} silent checks were answered with yes – better repeat the test."
    }
    return lines
}
