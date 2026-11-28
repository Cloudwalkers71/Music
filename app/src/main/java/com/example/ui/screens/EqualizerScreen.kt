package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.SpatialAudioOff
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.DspUiState
import com.example.model.EqBandInfo
import com.example.model.EqPreset
import com.example.model.SpectrumSnapshot
import com.example.ui.components.LiveEqualizerBarsCanvas
import com.example.ui.components.fluidPressScale
import com.example.ui.components.liquidGlass
import com.example.ui.haptics.LocalHapticController
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassElevated
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.PulseMagenta
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(
    dspState: DspUiState,
    presets: List<EqPreset>,
    snapshot: SpectrumSnapshot,
    frameTick: State<Long>,
    isPlaying: Boolean,
    onToggleEnabled: (Boolean) -> Unit,
    onBandChange: (Int, Float) -> Unit,
    onBassChange: (Float) -> Unit,
    onTrebleChange: (Float) -> Unit,
    onVirtualizerChange: (Float) -> Unit,
    onApplyPreset: (EqPreset) -> Unit,
    onSavePreset: (String) -> Unit,
    onDeletePreset: (String) -> Unit,
    contentTopPadding: Dp,
    contentBottomPadding: Dp
) {
    val haptics = LocalHapticController.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var presetNameDraft by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dsp_studio_screen"),
        contentPadding = PaddingValues(
            top = contentTopPadding,
            bottom = contentBottomPadding,
            start = 16.dp,
            end = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Master Toggle
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(22.dp),
                        baseColor = GlassSurface.copy(alpha = 0.72f),
                        accentRim = if (dspState.isEnabled) HyperCyan else null
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DSP Audio Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = if (dspState.isEnabled) {
                            "Active Preset: ${dspState.activePresetName}"
                        } else {
                            "Bypassed • Original Flat Output"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (dspState.isEnabled) HyperCyan else TextSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = {
                            haptics?.lightClick()
                            presetNameDraft = ""
                            showSaveDialog = true
                        },
                        modifier = Modifier.testTag("save_eq_preset_button")
                    ) {
                        Icon(
                            Icons.Rounded.BookmarkAdd,
                            contentDescription = "Save custom preset",
                            tint = HyperCyan
                        )
                    }
                    Switch(
                        checked = dspState.isEnabled,
                        onCheckedChange = {
                            haptics?.playbackToggle()
                            onToggleEnabled(it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = TextPrimary,
                            checkedTrackColor = ElectricViolet,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = GlassElevated
                        ),
                        modifier = Modifier.testTag("dsp_master_switch")
                    )
                }
            }
        }

        // Live Output Spectrum Equalizer Bars Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(
                        shape = RoundedCornerShape(24.dp),
                        baseColor = GlassSurface.copy(alpha = 0.68f),
                        accentRim = if (isPlaying) HyperCyan else null
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Live Spectrum Analyzer",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = if (isPlaying) "LIVE" else "STANDBY",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPlaying) EmeraldMint else TextSecondary
                    )
                }
                LiveEqualizerBarsCanvas(
                    snapshot = snapshot,
                    frameTick = frameTick,
                    isPlaying = isPlaying,
                    barCount = 30,
                    showMirrorReflection = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .testTag("dsp_live_bars")
                )
            }
        }

        // Preset Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Sound Signatures",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        val selected = dspState.isEnabled && dspState.activePresetName == preset.name
                        val chipInteraction = remember { MutableInteractionSource() }
                        Row(
                            modifier = Modifier
                                .fluidPressScale(chipInteraction, pressedScale = 0.94f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) ElectricViolet.copy(alpha = 0.28f) else GlassSurface
                                )
                                .border(
                                    1.dp,
                                    if (selected) HyperCyan else GlassBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable(
                                    interactionSource = chipInteraction,
                                    indication = androidx.compose.material3.ripple(color = HyperCyan)
                                ) {
                                    haptics?.lightClick()
                                    onApplyPreset(preset)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("eq_preset_${preset.name}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) TextPrimary else TextSecondary
                            )
                            if (!preset.isBuiltIn) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Delete preset ${preset.name}",
                                    tint = PulseMagenta,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onDeletePreset(preset.name) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5-Band Equalizer Console + Live Frequency Curve
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(GlassSurface.copy(alpha = 0.85f))
                    .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "5-Band Live Equalizer",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "${dspState.minDb.toInt()} to +${dspState.maxDb.toInt()} dB",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                // Glowing Spline Response Curve Preview
                EqCurveCanvas(
                    bands = dspState.bands,
                    minDb = dspState.minDb,
                    maxDb = dspState.maxDb,
                    enabled = dspState.isEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                )

                // 5 Vertical Band Faders
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    dspState.bands.forEach { band ->
                        EqVerticalBandFader(
                            band = band,
                            minDb = dspState.minDb,
                            maxDb = dspState.maxDb,
                            enabled = dspState.isEnabled,
                            onValueChange = { newDb -> onBandChange(band.index, newDb) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        // Dedicated Low-End Bass Booster, High-End Treble Booster, and 3D Spatial Virtualizer (Atmos Vibes)
        item {
            BoosterSliderCard(
                title = "Bass Booster (Sub & Low Punch)",
                subtitle = "Hardware low-frequency shelf + punchy sub weight",
                icon = Icons.Rounded.GraphicEq,
                accentColor = PulseMagenta,
                value = dspState.bassStrength,
                enabled = dspState.isEnabled,
                onValueChange = onBassChange,
                testTag = "bass_boost_slider"
            )
        }

        item {
            BoosterSliderCard(
                title = "Higher / Treble Clarity Booster",
                subtitle = "Crisp upper harmonics, hi-hat sparkle & vocal air",
                icon = Icons.Rounded.VolumeUp,
                accentColor = HyperCyan,
                value = dspState.trebleStrength,
                enabled = dspState.isEnabled,
                onValueChange = onTrebleChange,
                testTag = "treble_boost_slider"
            )
        }

        item {
            BoosterSliderCard(
                title = "3D Spatializer (Atmos Vibes on Ear)",
                subtitle = "Wide binaural soundstage & immersive headphone depth",
                icon = if (dspState.isEnabled && dspState.virtualizerStrength > 0.05f) {
                    Icons.Rounded.SurroundSound
                } else {
                    Icons.Rounded.SpatialAudioOff
                },
                accentColor = ElectricViolet,
                value = dspState.virtualizerStrength,
                enabled = dspState.isEnabled,
                onValueChange = onVirtualizerChange,
                testTag = "spatial_virtualizer_slider"
            )
        }
    }

    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = GlassElevated,
            title = { Text("Save Custom EQ Preset", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = presetNameDraft,
                    onValueChange = { presetNameDraft = it },
                    placeholder = { Text("e.g. My Atmos Bass", color = TextSecondary) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (presetNameDraft.isNotBlank()) {
                            onSavePreset(presetNameDraft)
                            showSaveDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun EqCurveCanvas(
    bands: List<EqBandInfo>,
    minDb: Float,
    maxDb: Float,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(GlassElevated.copy(alpha = 0.55f))
    ) {
        val w = size.width
        val h = size.height
        val midY = h / 2f

        // Zero dB reference line
        drawLine(
            color = Color.White.copy(alpha = 0.12f),
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 2f
        )

        if (bands.isEmpty()) return@Canvas
        val range = (maxDb - minDb).coerceAtLeast(1f)
        val stepX = w / (bands.size + 1)

        val points = bands.mapIndexed { idx, band ->
            val norm = ((band.levelDb - minDb) / range).coerceIn(0f, 1f)
            val x = stepX * (idx + 1)
            val y = h * (0.85f - norm * 0.70f)
            Offset(x, y)
        }

        val path = Path().apply {
            moveTo(0f, midY)
            var prev = Offset(0f, midY)
            for (pt in points) {
                val cx = (prev.x + pt.x) / 2f
                cubicTo(cx, prev.y, cx, pt.y, pt.x, pt.y)
                prev = pt
            }
            val endX = w
            val cx = (prev.x + endX) / 2f
            cubicTo(cx, prev.y, cx, midY, endX, midY)
        }

        val brush = if (enabled) {
            Brush.horizontalGradient(listOf(PulseMagenta, ElectricViolet, HyperCyan))
        } else {
            Brush.horizontalGradient(listOf(TextSecondary, TextSecondary))
        }

        drawPath(
            path = path,
            brush = brush,
            style = Stroke(width = 5f, cap = StrokeCap.Round),
            alpha = if (enabled) 1f else 0.4f
        )

        points.forEach { pt ->
            drawCircle(
                color = if (enabled) HyperCyan else TextSecondary,
                radius = 6f,
                center = pt
            )
        }
    }
}

@Composable
private fun EqVerticalBandFader(
    band: EqBandInfo,
    minDb: Float,
    maxDb: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticController.current
    val range = (maxDb - minDb).coerceAtLeast(1f)
    val fraction = ((band.levelDb - minDb) / range).coerceIn(0f, 1f)

    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = String.format("%+.0fdB", band.levelDb),
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) HyperCyan else TextSecondary
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .width(42.dp)
                .pointerInput(minDb, maxDb) {
                    detectTapGestures { offset ->
                        val norm = (1f - (offset.y / size.height.toFloat())).coerceIn(0f, 1f)
                        haptics?.lightClick()
                        onValueChange(minDb + norm * range)
                    }
                }
                .pointerInput(minDb, maxDb) {
                    detectVerticalDragGestures(
                        onDragStart = { haptics?.resetSliderTracking() },
                        onDragEnd = { haptics?.resetSliderTracking() },
                        onDragCancel = { haptics?.resetSliderTracking() }
                    ) { change, _ ->
                        change.consume()
                        val norm = (1f - (change.position.y / size.height.toFloat())).coerceIn(0f, 1f)
                        haptics?.eqSliderStep(norm, steps = 20)
                        onValueChange(minDb + norm * range)
                    }
                }
                .testTag("eq_band_${band.index}"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val trackW = 8.dp.toPx()
                val trackX = (size.width - trackW) / 2f
                val padY = 10.dp.toPx()
                val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
                val zeroY = padY + usableH * 0.5f
                val thumbY = padY + usableH * (1f - fraction)

                // Background rail
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.12f),
                    topLeft = Offset(trackX, padY),
                    size = Size(trackW, usableH),
                    cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
                )

                // Active fill from center (0dB) to thumb
                val fillTop = minOf(zeroY, thumbY)
                val fillH = kotlin.math.abs(zeroY - thumbY).coerceAtLeast(4f)
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        if (enabled) listOf(HyperCyan, ElectricViolet, PulseMagenta)
                        else listOf(TextSecondary, TextSecondary)
                    ),
                    topLeft = Offset(trackX, fillTop),
                    size = Size(trackW, fillH),
                    cornerRadius = CornerRadius(trackW / 2f, trackW / 2f)
                )

                // Neon Thumb
                drawCircle(
                    color = if (enabled) TextPrimary else TextSecondary,
                    radius = 9.dp.toPx(),
                    center = Offset(size.width / 2f, thumbY)
                )
                drawCircle(
                    color = if (enabled) ElectricViolet else Color.Transparent,
                    radius = 5.dp.toPx(),
                    center = Offset(size.width / 2f, thumbY)
                )
            }
        }

        Text(
            text = band.label,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
        )
    }
}

@Composable
private fun BoosterSliderCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    testTag: String
) {
    val haptics = LocalHapticController.current
    val pct = (value * 100f).roundToInt()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(GlassSurface.copy(alpha = 0.85f))
            .border(
                width = 1.dp,
                color = if (enabled && value > 0.05f) accentColor.copy(alpha = 0.45f) else GlassBorder,
                shape = RoundedCornerShape(22.dp)
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor)
                }
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }

            Box(
                modifier = Modifier
                    .background(accentColor.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (enabled) accentColor else TextSecondary
                )
            }
        }

        Slider(
            value = value,
            onValueChange = { next ->
                haptics?.eqSliderStep(next, steps = 25)
                onValueChange(next)
            },
            onValueChangeFinished = { haptics?.resetSliderTracking() },
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = TextPrimary,
                activeTrackColor = accentColor,
                inactiveTrackColor = GlassElevated
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}
