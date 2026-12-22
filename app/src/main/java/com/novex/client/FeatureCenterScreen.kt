package com.novex.client

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.WeakHashMap
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

private const val PROFILE_KEY = "feature.profiles"
private const val CONFIG_SCHEMA = 1
private const val MAX_CONFIG_BYTES = 1_048_576
private val FeaturePanel = Color(0xFF171D2B)
private val FeatureMuted = Color(0xFFAAB3C5)
private val PreviewColors = listOf(
    Color(0xFFFF3B4D),
    Color(0xFFFF43B7),
    Color(0xFF9B75FF),
    Color(0xFF258BFF),
    Color(0xFF27D6B0),
    Color.White
)

private val settingsKeys = setOf(
    "lang",
    "theme_accent",
    "fast_drop",
    "drop_delay",
    "performance",
    "event_hud",
    "minimap",
    "underground",
    MarkerOverlayService.PREF_COORDINATES,
    MarkerOverlayService.PREF_COORD_VISIBLE,
    MarkerOverlayService.PREF_ENABLED,
    MarkerOverlayService.PREF_SIZE,
    MarkerOverlayService.PREF_BLUR,
    MarkerOverlayService.PREF_OPACITY,
    MarkerOverlayService.PREF_COLOR,
    MarkerOverlayService.PREF_X,
    MarkerOverlayService.PREF_Y
)

private fun isSettingsPreference(key: String): Boolean =
    key != PROFILE_KEY && (key in settingsKeys || key.startsWith("feature."))

internal fun clearNovexSettings(prefs: android.content.SharedPreferences) {
    val editor = prefs.edit()
    prefs.all.keys.filter(::isSettingsPreference).forEach(editor::remove)
    editor.apply()
    PreferenceStates.forget(prefs)
}

@Composable
internal fun FeatureCenterScreen(
    context: Context,
    lang: String,
    prefs: android.content.SharedPreferences,
    onExportConfig: () -> Unit,
    onImportConfig: () -> Unit,
    onReloadConfig: () -> Unit,
    onResetConfig: () -> Unit
) {
    var section by remember { mutableIntStateOf(0) }
    val sections = listOf(
        t(lang, "Тренировка", "Машыгуу", "Training"),
        t(lang, "Визуал", "Көрүнүш", "Visuals"),
        "HUD",
        t(lang, "Управление", "Башкаруу", "Controls"),
        t(lang, "Серверы", "Серверлер", "Servers"),
        t(lang, "Частицы", "Бөлүкчөлөр", "Particles"),
        t(lang, "Производительность", "Өндүрүмдүүлүк", "Performance"),
        t(lang, "Профили", "Профилдер", "Profiles")
    )
    Column(Modifier.fillMaxSize()) {
        Text(
            t(lang, "ЦЕНТР ИНСТРУМЕНТОВ NOVEX", "NOVEX КУРАЛДАР БОРБОРУ", "NOVEX TOOL CENTER"),
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            sections.forEachIndexed { index, label ->
                FilterChip(
                    selected = section == index,
                    onClick = { section = index },
                    label = { Text(label, fontSize = 11.sp) }
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        when (section) {
            0 -> TrainingScreen(lang, prefs)
            1 -> VisualLabScreen(lang, prefs)
            2 -> HudEditorScreen(lang, prefs)
            3 -> ControlsScreen(lang, prefs)
            4 -> ServerToolsScreen(context, lang, prefs)
            5 -> ParticleStudioScreen(lang, prefs)
            6 -> PerformanceScreen(context, lang, prefs)
            else -> ProfilesScreen(
                context = context,
                lang = lang,
                prefs = prefs,
                onExport = onExportConfig,
                onImport = onImportConfig,
                onReload = onReloadConfig,
                onReset = onResetConfig
            )
        }
    }
}

@Composable
private fun TrainingScreen(lang: String, prefs: android.content.SharedPreferences) {
    var running by remember { mutableStateOf(false) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var hits by remember { mutableIntStateOf(0) }
    var attempts by remember { mutableIntStateOf(0) }
    var targetX by remember { mutableFloatStateOf(0.5f) }
    var targetY by remember { mutableFloatStateOf(0.5f) }
    val duration = prefInt(prefs, "feature.aim.duration", 30, 10..120).value
    val targetSize = prefFloat(prefs, "feature.aim.target_size", 0.12f, 0.06f..0.22f)
    val sensitivity = prefFloat(prefs, "feature.aim.sensitivity", 1f, 0.2f..2f)
    val targetFraction = (targetSize.value / sensitivity.value).coerceIn(0.04f, 0.24f)
    val crosshairSize = prefFloat(prefs, "feature.crosshair.size", 16f, 4f..32f)
    val crosshairGap = prefFloat(prefs, "feature.crosshair.gap", 4f, 0f..12f)
    val crosshairThickness = prefFloat(prefs, "feature.crosshair.thickness", 2f, 1f..6f)
    val crosshairColor = prefColor(prefs, "feature.crosshair.color", Color(0xFF27D6B0))
    var animationTick by remember { mutableIntStateOf(0) }
    val reduceAnimations = prefBoolean(prefs, "feature.reduce_animations", false).value
    val soundEnabled = prefBoolean(prefs, "feature.sound.enabled", false).value
    val toneGenerator = remember {
        try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 35)
        } catch (_: IllegalStateException) {
            null
        }
    }
    DisposableEffect(toneGenerator) {
        onDispose { toneGenerator?.release() }
    }

    LaunchedEffect(running) {
        if (running) {
            val startedAt = SystemClock.elapsedRealtime()
            while (running) {
                delay(200)
                elapsedSeconds = ((SystemClock.elapsedRealtime() - startedAt) / 1_000L).toInt()
                if (elapsedSeconds >= duration) {
                    running = false
                }
            }
        }
    }

    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            SectionCard(
                t(lang, "Aim Trainer", "Aim Trainer", "Aim Trainer"),
                t(
                    lang,
                    "Самостоятельная тренировка реакции в NOVEX. Мишени существуют только в этой панели и не управляют прицелом Minecraft.",
                    "NOVEX ичиндеги реакция машыгуусу. Бута NOVEX панелинде гана; Minecraft көздөгүчүн башкарбайт.",
                    "A standalone reaction trainer in NOVEX. Targets exist only in this panel and do not control Minecraft's aim."
                )
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                MetricCard(t(lang, "Попадания", "Тийүүлөр", "Hits"), "$hits", Modifier.weight(1f))
                MetricCard(
                    t(lang, "Точность", "Тактык", "Accuracy"),
                    if (attempts == 0) "—" else "${(hits * 100 / attempts)}%",
                    Modifier.weight(1f)
                )
                MetricCard(
                    t(lang, "Время", "Убакыт", "Time"),
                    "${(duration - elapsedSeconds).coerceAtLeast(0)}s",
                    Modifier.weight(1f)
                )
            }
        }
        item {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
                    .background(Color(0xFF090C13), RoundedCornerShape(16.dp))
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .pointerInput(running, targetX, targetY, targetFraction) {
                        detectTapGestures { position ->
                            if (running) {
                                val x = position.x / size.width
                                val y = position.y / size.height
                                val distance = hypot(x - targetX, y - targetY)
                                attempts++
                                if (distance <= targetFraction) {
                                    hits++
                                    if (soundEnabled) {
                                        toneGenerator?.startTone(ToneGenerator.TONE_PROP_ACK, 100)
                                    }
                                    targetX = Random.nextFloat().coerceIn(0.12f, 0.88f)
                                    targetY = Random.nextFloat().coerceIn(0.12f, 0.88f)
                                    animationTick++
                                }
                            }
                        }
                    }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    if (running) {
                        val radius = (size.minDimension * targetFraction).coerceAtLeast(10f)
                        val center = Offset(size.width * targetX, size.height * targetY)
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(Color(0xFFFF5369), Color(0xFF981CFF)),
                                center,
                                radius
                            ),
                            radius = radius,
                            center = center
                        )
                        drawCircle(Color.White.copy(alpha = 0.8f), radius * 0.72f, center, style = Stroke(2.dp.toPx()))
                    } else {
                        drawLine(
                            Color.White.copy(alpha = 0.15f),
                            Offset(size.width * 0.5f, size.height * 0.35f),
                            Offset(size.width * 0.5f, size.height * 0.65f),
                            strokeWidth = 1.dp.toPx()
                        )
                        drawLine(
                            Color.White.copy(alpha = 0.15f),
                            Offset(size.width * 0.4f, size.height * 0.5f),
                            Offset(size.width * 0.6f, size.height * 0.5f),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
                Text(
                    if (running) t(lang, "Нажимай на цель", "Бутага бас", "Tap the target") else t(lang, "Площадка тренировки", "Машыгуу аянты", "Training area"),
                    color = FeatureMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.TopCenter).padding(10.dp)
                )
            }
        }
        item {
            Button(
                onClick = {
                    if (running) {
                        running = false
                    } else {
                        hits = 0
                        attempts = 0
                        elapsedSeconds = 0
                        targetX = 0.5f
                        targetY = 0.5f
                        running = true
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (running) t(lang, "Остановить тренировку", "Машыгууну токтотуу", "Stop training") else t(lang, "Начать тренировку", "Машыгууну баштоо", "Start training"))
            }
        }
        item { PreferenceSlider(lang, prefs, "feature.aim.duration", t(lang, "Длительность раунда (сек.)", "Раунддун узактыгы (сек.)", "Round duration (sec)"), 30f, 10f..120f, 10) }
        item { PreferenceSlider(lang, prefs, "feature.aim.target_size", t(lang, "Размер мишени", "Бутанын өлчөмү", "Target size"), 0.12f, 0.06f..0.22f, 7, format = { "${(it * 100).roundToInt()}%" }) }
        item { PreferenceSlider(lang, prefs, "feature.aim.sensitivity", t(lang, "Чувствительность тренировки", "Машыгуунун сезгичтиги", "Trainer sensitivity"), 1f, 0.2f..2f, 8, format = { "%.1fx".format(it) }) }
        item {
            SectionCard(
                t(lang, "Редактор прицела", "Көздөгүч редактору", "Crosshair editor"),
                t(lang, "Предпросмотр создаётся в NOVEX и не передаётся Minecraft.", "Алдын ала көрүү NOVEX ичинде гана; Minecraftка берилбейт.", "The preview is rendered in NOVEX and is not sent to Minecraft.")
            )
        }
        item {
            Box(
                Modifier.fillMaxWidth().height(116.dp)
                    .background(Color(0xFF090C13), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(96.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val unit = crosshairSize.value.dp.toPx()
                    val gap = crosshairGap.value.dp.toPx()
                    val stroke = crosshairThickness.value.dp.toPx()
                    drawLine(crosshairColor.value, Offset(c.x - unit, c.y), Offset(c.x - gap, c.y), strokeWidth = stroke)
                    drawLine(crosshairColor.value, Offset(c.x + gap, c.y), Offset(c.x + unit, c.y), strokeWidth = stroke)
                    drawLine(crosshairColor.value, Offset(c.x, c.y - unit), Offset(c.x, c.y - gap), strokeWidth = stroke)
                    drawLine(crosshairColor.value, Offset(c.x, c.y + gap), Offset(c.x, c.y + unit), strokeWidth = stroke)
                }
            }
        }
        item { ColorPreference(lang, prefs, "feature.crosshair.color", t(lang, "Цвет прицела", "Көздөгүч түсү", "Crosshair color"), Color(0xFF27D6B0)) }
        item { PreferenceSlider(lang, prefs, "feature.crosshair.size", t(lang, "Размер прицела", "Көздөгүч өлчөмү", "Crosshair size"), 16f, 4f..32f, 13, format = { "${it.roundToInt()} dp" }) }
        item { PreferenceSlider(lang, prefs, "feature.crosshair.gap", t(lang, "Зазор", "Аралык", "Gap"), 4f, 0f..12f, 11, format = { "${it.roundToInt()} dp" }) }
        item { PreferenceSlider(lang, prefs, "feature.crosshair.thickness", t(lang, "Толщина", "Калыңдык", "Thickness"), 2f, 1f..6f, 4, format = { "%.1f dp".format(it) }) }
        item {
            SectionCard(
                t(lang, "Анимации попадания и взмаха", "Тийүү жана шилтөө анимациялары", "Hit and swing animations"),
                t(lang, "Это локальные визуальные предпросмотры. В игру эффекты не внедряются.", "Бул жергиликтүү визуалдык көрүүлөр. Оюнга эффект кошулбайт.", "These are local visual previews; no effects are injected into the game.")
            )
        }
        item {
            Button(onClick = { animationTick++ }, modifier = Modifier.fillMaxWidth()) {
                Text(t(lang, "Показать анимацию", "Анимацияны көрсөтүү", "Preview animation"))
            }
        }
        item {
            PreferenceToggle(
                lang,
                prefs,
                "feature.sound.enabled",
                t(lang, "Звук попадания", "Тийүү үнү", "Hit sound"),
                t(lang, "Проигрывает короткий сигнал только при попадании в Aim Trainer.", "Aim Trainer бутага тийгенде гана кыска үн чыгарат.", "Plays a short tone only when you hit an Aim Trainer target."),
                false
            )
        }
        item {
            AnimationPreview(
                tick = animationTick,
                color = crosshairColor.value,
                reduceMotion = reduceAnimations,
                lang = lang
            )
        }
        item { PreferenceSlider(lang, prefs, "feature.animation.speed", t(lang, "Скорость анимации", "Анимация ылдамдыгы", "Animation speed"), 1f, 0.25f..2f, 7, format = { "%.2fx".format(it) }) }
    }
}

@Composable
private fun AnimationPreview(tick: Int, color: Color, reduceMotion: Boolean, lang: String) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(tick, reduceMotion) {
        if (tick > 0) {
            phase = 0f
            if (!reduceMotion) {
                repeat(12) {
                    phase = (it + 1) / 12f
                    delay(20)
                }
            } else {
                phase = 1f
            }
        }
    }
    Box(
        Modifier.fillMaxWidth().height(100.dp)
            .background(FeaturePanel, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = 12.dp.toPx() + 28.dp.toPx() * phase
            drawCircle(color.copy(alpha = (1f - phase).coerceAtLeast(0.12f)), radius, center, style = Stroke(3.dp.toPx()))
            val swing = (phase - 0.5f) * 1.4f
            val end = Offset(center.x + kotlin.math.sin(swing) * 42.dp.toPx(), center.y + kotlin.math.cos(swing) * 24.dp.toPx())
            drawLine(Color.White.copy(alpha = 0.75f), center, end, strokeWidth = 2.dp.toPx())
        }
        Text(t(lang, "Удар / взмах • предпросмотр NOVEX", "Сокку / шилтөө • NOVEX көрүүсү", "Hit / swing • NOVEX preview"), color = FeatureMuted, fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp))
    }
}

@Composable
private fun VisualLabScreen(lang: String, prefs: android.content.SharedPreferences) {
    val features = listOf(
        "player_esp" to t(lang, "Player ESP", "Player ESP", "Player ESP"),
        "chest_esp" to t(lang, "Chest ESP", "Chest ESP", "Chest ESP"),
        "container_esp" to t(lang, "Container ESP", "Контейнерлер", "Container ESP"),
        "tracers" to t(lang, "Tracers", "Tracers", "Tracers"),
        "hit_particles" to t(lang, "Hit particles", "Тийүү бөлүкчөлөрү", "Hit particles"),
        "fog" to t(lang, "Fog customizer", "Туман жөндөөсү", "Fog customizer"),
        "full_bright" to t(lang, "Full bright", "Full bright", "Full bright"),
        "hat" to t(lang, "Hat visual", "Баш кийим көрүнүшү", "Hat visual"),
        "jump_ring" to t(lang, "Jump ring", "Секирүү шакеги", "Jump ring"),
        "target_line" to t(lang, "Target line", "Бута сызыгы", "Target line")
    )
    val color = prefColor(prefs, "feature.visual.color", Color(0xFF9B75FF))
    val opacity = prefFloat(prefs, "feature.visual.opacity", 0.8f, 0.1f..1f)
    val scale = prefFloat(prefs, "feature.visual.scale", 1f, 0.5f..1.8f)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionCard(
                t(lang, "Визуальная лаборатория", "Көрүнүш лабораториясы", "Visual lab"),
                t(
                    lang,
                    "Переключатели включают только элементы локального макета ниже. Без официального источника Minecraft они не обнаруживают игроков, сундуки или блоки.",
                    "Которгучтар төмөнкү жергиликтүү макетти гана өзгөртөт. Minecraftтын расмий булагы жок болсо, оюнчуларды, сандыктарды же блокторду таппайт.",
                    "Switches affect only the local mock scene below. Without an official Minecraft data source, they do not detect players, chests, or blocks."
                )
            )
        }
        item { VisualPreview(lang, prefs, color.value, opacity.value, scale.value) }
        item { ColorPreference(lang, prefs, "feature.visual.color", t(lang, "Цвет визуальных элементов", "Көрүнүш түсү", "Visual color"), Color(0xFF9B75FF)) }
        item { PreferenceSlider(lang, prefs, "feature.visual.opacity", t(lang, "Прозрачность", "Тунуктук", "Opacity"), 0.8f, 0.1f..1f, 8, format = { "${(it * 100).roundToInt()}%" }) }
        item { PreferenceSlider(lang, prefs, "feature.visual.scale", t(lang, "Масштаб", "Масштаб", "Scale"), 1f, 0.5f..1.8f, 12, format = { "%.1fx".format(it) }) }
        items(features, key = { it.first }) { (key, label) ->
            PreferenceToggle(
                lang,
                prefs,
                "feature.visual.$key",
                label,
                t(lang, "Только локальный предпросмотр; игровые данные не подключены.", "Жергиликтүү көрүү гана; оюн маалыматтары жок.", "Local preview only; no game data is connected."),
                false
            )
        }
    }
}

@Composable
private fun VisualPreview(lang: String, prefs: android.content.SharedPreferences, color: Color, opacity: Float, scale: Float) {
    val playerEsp = prefBoolean(prefs, "feature.visual.player_esp", false).value
    val tracer = prefBoolean(prefs, "feature.visual.tracers", false).value
    val targetLine = prefBoolean(prefs, "feature.visual.target_line", false).value
    val chest = prefBoolean(prefs, "feature.visual.chest_esp", false).value || prefBoolean(prefs, "feature.visual.container_esp", false).value
    val hat = prefBoolean(prefs, "feature.visual.hat", false).value
    val ring = prefBoolean(prefs, "feature.visual.jump_ring", false).value
    val hitParticles = prefBoolean(prefs, "feature.visual.hit_particles", false).value
    val fog = prefBoolean(prefs, "feature.visual.fog", false).value
    val fullBright = prefBoolean(prefs, "feature.visual.full_bright", false).value
    Box(
        Modifier.fillMaxWidth().height(220.dp)
            .background(Color(0xFF080B13), RoundedCornerShape(16.dp))
            .border(1.dp, color.copy(alpha = opacity), RoundedCornerShape(16.dp))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(if (fullBright) Color(0xFF29364A) else Color(0xFF080B13))
            if (fog) drawRect(Color(0xFF8794AC).copy(alpha = 0.22f))
            val floor = size.height * 0.78f
            drawLine(Color(0xFF30384A), Offset(0f, floor), Offset(size.width, floor), 2.dp.toPx())
            val cx = size.width * 0.62f
            val cy = size.height * 0.48f
            val unit = 22.dp.toPx() * scale
            if (tracer) drawLine(color.copy(alpha = opacity), Offset(size.width * 0.16f, floor), Offset(cx, cy), 2.dp.toPx())
            if (targetLine) drawLine(color.copy(alpha = opacity * 0.65f), Offset(size.width * 0.16f, cy), Offset(cx, cy), 1.dp.toPx())
            drawCircle(color.copy(alpha = opacity), 12.dp.toPx() * scale, Offset(cx, cy - unit * 1.1f))
            drawRoundRect(color.copy(alpha = opacity * 0.8f), Offset(cx - unit / 2f, cy - unit), Size(unit, unit * 1.7f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(7.dp.toPx()))
            if (playerEsp) {
                drawRoundRect(
                    Color(0xFF48F59B).copy(alpha = opacity),
                    Offset(cx - unit * 0.65f, cy - unit * 1.8f),
                    Size(unit * 1.3f, unit * 2.8f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(8.dp.toPx()),
                    style = Stroke(2.dp.toPx())
                )
            }
            if (hat) drawArc(color, 200f, 140f, false, Offset(cx - unit * 0.55f, cy - unit * 1.6f), Size(unit * 1.1f, unit * 0.5f), style = Stroke(3.dp.toPx()))
            if (ring) drawCircle(color.copy(alpha = opacity * 0.7f), 30.dp.toPx() * scale, Offset(cx, floor), style = Stroke(2.dp.toPx()))
            if (hitParticles) {
                repeat(8) { index ->
                    val angle = index * (Math.PI / 4.0)
                    val px = cx + kotlin.math.cos(angle).toFloat() * 32.dp.toPx()
                    val py = cy + kotlin.math.sin(angle).toFloat() * 32.dp.toPx()
                    drawCircle(color.copy(alpha = opacity), 2.5.dp.toPx(), Offset(px, py))
                }
            }
            if (chest) {
                val boxX = size.width * 0.3f
                val boxY = floor - 18.dp.toPx()
                drawRoundRect(Color(0xFF9C673B), Offset(boxX - 18.dp.toPx(), boxY - 15.dp.toPx()), Size(36.dp.toPx(), 30.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx()))
                drawLine(color, Offset(boxX - 18.dp.toPx(), boxY), Offset(boxX + 18.dp.toPx(), boxY), 2.dp.toPx())
            }
        }
        Text(
            t(lang, "СЦЕНА-ПРЕДПРОСМОТР • НЕ ИГРОВЫЕ ДАННЫЕ", "КӨРҮҮ САХНАСЫ • ОЮН МААЛЫМАТЫ ЭМЕС", "PREVIEW SCENE • NOT GAME DATA"),
            color = FeatureMuted,
            fontSize = 9.sp,
            modifier = Modifier.align(Alignment.TopCenter).padding(8.dp)
        )
    }
}

@Composable
private fun HudEditorScreen(lang: String, prefs: android.content.SharedPreferences) {
    val widgets = listOf(
        "fps" to "FPS",
        "cps" to "CPS",
        "armor" to t(lang, "Броня", "Соот", "Armor"),
        "potion" to t(lang, "Эффекты", "Эффекттер", "Effects"),
        "coordinates" to t(lang, "Координаты", "Координаталар", "Coordinates"),
        "keystrokes" to t(lang, "Клавиши", "Баскычтар", "Keystrokes"),
        "ping" to "Ping",
        "clock" to t(lang, "Часы", "Саат", "Clock"),
        "events" to t(lang, "События", "Окуялар", "Events")
    )
    var selectedWidget by remember { mutableStateOf("fps") }
    val selectedLabel = widgets.first { it.first == selectedWidget }.second
    val x = prefFloat(prefs, "feature.hud.$selectedWidget.x", 0.08f, 0f..0.9f)
    val y = prefFloat(prefs, "feature.hud.$selectedWidget.y", 0.1f, 0f..0.9f)
    val size = prefFloat(prefs, "feature.hud.$selectedWidget.size", 1f, 0.6f..1.8f)
    val opacity = prefFloat(prefs, "feature.hud.$selectedWidget.opacity", 0.8f, 0.1f..1f)
    val color = prefColor(prefs, "feature.hud.$selectedWidget.color", Color(0xFF258BFF))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionCard(
                t(lang, "HUD компоновщик", "HUD жайгаштыргыч", "HUD composer"),
                t(
                    lang,
                    "Настройка и предпросмотр NOVEX. Без официальной игровой интеграции FPS, CPS, броня, эффекты, координаты, клавиши, ping и события Minecraft недоступны; макет не показывает выдуманные значения.",
                    "NOVEX жөндөөсү жана көрүүсү. Расмий оюн интеграциясы жок болсо, Minecraft көрсөткүчтөрү жеткиликсиз; макет ойдон чыгарылган маанилерди көрсөтпөйт.",
                    "NOVEX layout editor and preview. Without an official game integration, Minecraft FPS, CPS, armor, effects, coordinates, keys, ping, and events are unavailable; no fabricated values are shown."
                )
            )
        }
        item {
            HudPreview(
                lang,
                selectedLabel,
                prefBoolean(prefs, "feature.hud.$selectedWidget", selectedWidget == "clock").value,
                x.value,
                y.value,
                size.value,
                opacity.value,
                color.value
            )
        }
        item {
            Text(t(lang, "Настройки выбранного элемента", "Тандалган элементтин жөндөөлөрү", "Selected widget settings"), color = FeatureMuted)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                widgets.forEach { (key, label) ->
                    FilterChip(
                        selected = selectedWidget == key,
                        onClick = { selectedWidget = key },
                        label = { Text(label, fontSize = 10.sp) }
                    )
                }
            }
        }
        item { PreferenceSlider(lang, prefs, "feature.hud.$selectedWidget.x", t(lang, "Положение по X", "X орду", "X position"), 0.08f, 0f..0.9f, 17, format = { "${(it * 100).roundToInt()}%" }) }
        item { PreferenceSlider(lang, prefs, "feature.hud.$selectedWidget.y", t(lang, "Положение по Y", "Y орду", "Y position"), 0.1f, 0f..0.9f, 17, format = { "${(it * 100).roundToInt()}%" }) }
        item { PreferenceSlider(lang, prefs, "feature.hud.$selectedWidget.size", t(lang, "Размер элемента", "Элемент өлчөмү", "Widget size"), 1f, 0.6f..1.8f, 11, format = { "%.1fx".format(it) }) }
        item { PreferenceSlider(lang, prefs, "feature.hud.$selectedWidget.opacity", t(lang, "Прозрачность", "Тунуктук", "Opacity"), 0.8f, 0.1f..1f, 8, format = { "${(it * 100).roundToInt()}%" }) }
        item { ColorPreference(lang, prefs, "feature.hud.$selectedWidget.color", t(lang, "Цвет HUD", "HUD түсү", "HUD color"), Color(0xFF258BFF)) }
        items(widgets, key = { it.first }) { (key, label) ->
            PreferenceToggle(
                lang,
                prefs,
                "feature.hud.$key",
                label,
                t(lang, "Положение и стиль сохраняются локально; источник игровых данных не подключён.", "Орду жана стили сакталат; оюн маалымат булагы туташкан эмес.", "Position and style are saved locally; no game data source is connected."),
                key == "clock"
            )
        }
        item {
            SectionCard(
                t(lang, "Доступные данные", "Жеткиликтүү маалымат", "Available data"),
                t(
                    lang,
                    "Системные показатели NOVEX отображаются в Performance Center. Android не предоставляет приложению данные о кадрах и ping другого процесса Minecraft.",
                    "NOVEX тутум көрсөткүчтөрү Өндүрүмдүүлүк борборунда көрсөтүлөт. Android башка Minecraft процессинин FPS жана ping маалыматтарын бербейт.",
                    "NOVEX system metrics are shown in Performance Center. Android does not expose another process's Minecraft FPS or ping to this app."
                )
            )
        }
    }
}

@Composable
private fun HudPreview(
    lang: String,
    label: String,
    enabled: Boolean,
    x: Float,
    y: Float,
    scale: Float,
    opacity: Float,
    color: Color
) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(180.dp)
            .background(Color(0xFF080B13), RoundedCornerShape(16.dp))
    ) {
        if (enabled) {
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = maxWidth * x, top = maxHeight * y)
                    .background(color.copy(alpha = opacity), RoundedCornerShape(7.dp))
                    .padding((7 * scale).dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(t(lang, "ПРЕДПРОСМОТР", "АЛДЫН АЛА КӨРҮҮ", "PREVIEW"), color = Color.White, fontSize = (8 * scale).sp, fontWeight = FontWeight.Bold)
                Text(label, color = Color.White, fontSize = (10 * scale).sp)
            }
        } else {
            Text(
                t(lang, "Элемент выключен", "Элемент өчүк", "Widget is disabled"),
                color = FeatureMuted,
                modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
            )
        }
        Text(
            t(lang, "Пример макета, без игровых значений", "Макет үлгүсү, оюн маанилери жок", "Layout sample; no game values"),
            color = FeatureMuted,
            fontSize = 9.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(7.dp)
        )
    }
}

@Composable
private fun ControlsScreen(lang: String, prefs: android.content.SharedPreferences) {
    var offhandGuide by remember { mutableStateOf(false) }
    val showHoldReminder = prefBoolean(prefs, "feature.inventory.hold", false)
    val showInventoryGuide = prefBoolean(prefs, "feature.inventory.helper", true)
    val slots = remember {
        mutableStateListOf<String>().apply {
            val saved = prefs.getString("feature.inventory.quickbar", null)
            if (saved.isNullOrBlank()) addAll(List(9) { "" })
            else addAll(saved.split('|').take(9).let { values -> values + List((9 - values.size).coerceAtLeast(0)) { "" } })
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionCard(
                t(lang, "Управление и инвентарь", "Башкаруу жана инвентарь", "Controls and inventory"),
                t(
                    lang,
                    "Android не может отправлять касания в Minecraft или менять игровые механики. Здесь доступны локальные пресеты, тренировочные заметки и подсказки для штатного управления.",
                    "Android Minecraftка тийүүлөрдү жөнөтө албайт же оюн механикасын өзгөртө албайт. Бул жерде жергиликтүү пресеттер жана оюн башкаруусу боюнча кеңештер бар.",
                    "Android cannot send touches to Minecraft or change its mechanics. This page provides local presets, practice notes, and guidance for the game's own controls."
                )
            )
        }
        item {
            Button(onClick = { offhandGuide = true }, modifier = Modifier.fillMaxWidth()) {
                Text(t(lang, "Offhand — инструкция", "Offhand — нускама", "Offhand guide"))
            }
        }
        item {
            PreferenceSlider(lang, prefs, "feature.controls.sensitivity", t(lang, "Заметка о чувствительности", "Сезгичтик эскертмеси", "Sensitivity reference"), 1f, 0.1f..2f, 19, format = { "%.1fx".format(it) })
        }
        item {
            PreferenceSlider(lang, prefs, "feature.controls.viewmodel", t(lang, "Масштаб ViewModel (заметка)", "ViewModel масштабы (эскертме)", "ViewModel scale reference"), 1f, 0.5f..1.5f, 9, format = { "%.1fx".format(it) })
        }
        item {
            SectionCard(
                t(lang, "Sprint", "Sprint", "Sprint"),
                t(
                    lang,
                    "Для Auto Sprint или Toggle Sprint открой Minecraft → Settings → Touch и используй штатное управление спринтом. Доступность зависит от версии и раскладки. NOVEX не нажимает игровые кнопки.",
                    "Auto Sprint же Toggle Sprint үчүн Minecraft → Settings → Touch бөлүмүнөн оюндагы спринт башкаруусун колдон. Мүмкүнчүлүк версияга жана башкарууга жараша өзгөрөт. NOVEX оюн баскычтарын баспайт.",
                    "For Auto Sprint or Toggle Sprint, open Minecraft → Settings → Touch and use the game's own sprint controls. Availability depends on game version and layout. NOVEX does not press game buttons."
                )
            )
        }
        item {
            PreferenceToggle(lang, prefs, "feature.controls.left_hand", t(lang, "Левая рука — профиль NOVEX", "Сол кол — NOVEX профили", "Left-hand NOVEX preset"), t(lang, "Сохраняет только предпочтение профиля.", "Профиль тандоосун гана сактайт.", "Stores a profile preference only."), false)
        }
        item {
            PreferenceToggle(lang, prefs, "feature.controls.right_hand", t(lang, "Правая рука — профиль NOVEX", "Оң кол — NOVEX профили", "Right-hand NOVEX preset"), t(lang, "Сохраняет только предпочтение профиля.", "Профиль тандоосун гана сактайт.", "Stores a profile preference only."), true)
        }
        item {
            SectionCard(
                t(lang, "Quick Inventory — локальная раскладка", "Quick Inventory — жергиликтүү тизме", "Quick Inventory — local layout"),
                t(lang, "Введи подписи предметов для 9 слотов. NOVEX хранит список и не читает/перемещает предметы Minecraft.", "9 уячага буюм аттарын киргиз. NOVEX тизмени сактайт, Minecraft буюмдарын окубайт же жылдырбайт.", "Enter labels for nine slots. NOVEX stores the list and does not read or move Minecraft items.")
            )
        }
        items((0 until 9).toList()) { index ->
            OutlinedTextField(
                value = slots[index],
                onValueChange = { value ->
                    slots[index] = value.take(40)
                    prefs.edit().putString("feature.inventory.quickbar", slots.joinToString("|")).apply()
                },
                label = { Text("${t(lang, "Слот", "Уяча", "Slot")} ${index + 1}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            PreferenceToggle(
                lang, prefs, "feature.inventory.hold",
                t(lang, "Hold Inventory — показать подсказку", "Hold Inventory — кеңеш көрсөтүү", "Hold Inventory — show guidance"),
                t(lang, "Включает локальную инструкцию ниже, не блокирует игровой инвентарь.", "Төмөндөгү жергиликтүү кеңешти көрсөтөт, оюн инвентарин кулпулабайт.", "Shows the local guidance below; it does not lock the game inventory."),
                false
            ) { showHoldReminder.value = it }
        }
        if (showHoldReminder.value) {
            item {
                SectionCard(
                    t(lang, "Удержание инвентаря", "Инвентарды кармоо", "Hold inventory"),
                    t(lang, "Используй штатную кнопку инвентаря Minecraft. NOVEX не перехватывает нажатия и не удерживает экран.", "Minecraftтын өз инвентарь баскычын колдон. NOVEX басууларды кармабайт жана экранды кармап турбайт.", "Use Minecraft's own inventory control. NOVEX does not intercept presses or hold the screen.")
                )
            }
        }
        item {
            PreferenceToggle(
                lang, prefs, "feature.inventory.helper",
                t(lang, "Inventory Helper — показывать подсказку", "Inventory Helper — кеңеш көрсөтүү", "Inventory Helper reminder"),
                t(lang, "Подсказка объясняет, что управление выполняется в Minecraft.", "Башкаруу Minecraftта аткарыларын түшүндүрөт.", "Explains that inventory actions must be performed in Minecraft."),
                true
            ) { showInventoryGuide.value = it }
        }
        if (showInventoryGuide.value) {
            item {
                SectionCard(
                    t(lang, "Инвентарь Minecraft", "Minecraft инвентары", "Minecraft inventory"),
                    t(lang, "Раскладка и быстрые действия зависят от версии Bedrock и настроек управления. NOVEX хранит только подписи слотов, введённые тобой.", "Тизме жана тез аракеттер Bedrock версиясына жана башкаруу жөндөөлөрүнө жараша. NOVEX сен киргизген уячалардын аттарын гана сактайт.", "Layout and quick actions depend on Bedrock version and controls. NOVEX only stores slot labels you enter.")
                )
            }
        }
    }
    if (offhandGuide) {
        AlertDialog(
            onDismissRequest = { offhandGuide = false },
            title = { Text(t(lang, "Offhand в Minecraft", "Minecraftтагы Offhand", "Minecraft offhand")) },
            text = {
                Text(
                    t(
                        lang,
                        "NOVEX не может переместить предмет или проверить эксперимент текущего мира. Если Bedrock предлагает эксперимент Off-hand Parity, включи его в настройках мира до входа. Затем используй штатный инвентарь и сенсорное управление Minecraft для поддерживаемых предметов.",
                        "NOVEX буюмду жылдыра албайт жана дүйнөнүн экспериментин текшере албайт. Эгер Bedrock Off-hand Parity экспериментин сунуштаса, дүйнөгө кирерден мурда аны күйгүз. Андан соң оюндагы инвентарь жана сенсордук башкарууну колдон.",
                        "NOVEX cannot move an item or verify the current world's experiments. If Bedrock offers Off-hand Parity, enable it in the world's settings before joining, then use Minecraft's own inventory and touch controls for supported items."
                    )
                )
            },
            confirmButton = { TextButton(onClick = { offhandGuide = false }) { Text(t(lang, "Понятно", "Түшүнүктүү", "Got it")) } }
        )
    }
}

@Composable
private fun ServerToolsScreen(context: Context, lang: String, prefs: android.content.SharedPreferences) {
    val fuse = prefInt(prefs, "feature.tnt.fuse", 4, 1..120).value
    var timerRunning by remember { mutableStateOf(false) }
    var remaining by remember { mutableIntStateOf(0) }
    val flightSpeed = prefFloat(prefs, "feature.snowball.speed", 20f, 0.1f..100f)
    val flightTime = prefFloat(prefs, "feature.snowball.time", 1.5f, 0f..30f)
    val servers = listOf("Hive", "Lifeboat", "Funtime")
    LaunchedEffect(timerRunning) {
        while (timerRunning && remaining > 0) {
            delay(1_000)
            remaining--
            if (remaining == 0) timerRunning = false
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionCard(
                t(lang, "Помощники серверов", "Сервер жардамчылары", "Server helpers"),
                t(
                    lang,
                    "Нет подключённых API серверов. Заметки и команды вводятся пользователем; NOVEX не придумывает онлайн-статус, цены или события.",
                    "Сервер API туташкан эмес. Эскертмелерди жана буйруктарды колдонуучу киргизет; NOVEX онлайн абалды, бааларды же окуяларды ойлоп таппайт.",
                    "No server APIs are connected. Notes and commands are user supplied; NOVEX does not invent online status, prices, or events."
                )
            )
        }
        item {
            SectionCard(
                t(lang, "TNT Timer", "TNT таймери", "TNT timer"),
                t(lang, "Локальный таймер по введённой длительности. Он не обнаруживает TNT в мире.", "Киргизилген убакытка ылайык жергиликтүү таймер. Дүйнөдөгү TNTни таппайт.", "A local countdown using your entered duration. It does not detect TNT in a world.")
            )
        }
        item {
            PreferenceSlider(lang, prefs, "feature.tnt.fuse", t(lang, "Отсчёт (сек.)", "Санак (сек.)", "Countdown (sec)"), 4f, 1f..120f, 118, format = { "${it.roundToInt()}s" })
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        if (timerRunning) timerRunning = false
                        else {
                            remaining = fuse
                            timerRunning = true
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(if (timerRunning) t(lang, "Отмена", "Токтотуу", "Cancel") else t(lang, "Запустить", "Баштоо", "Start")) }
                Text(
                    if (timerRunning) "$remaining s" else t(lang, "Готов", "Даяр", "Ready"),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        item {
            SectionCard(
                t(lang, "Snowball Distance", "Snowball Distance", "Snowball distance"),
                t(lang, "Расстояние = введённая скорость × время полёта. Это оценка по твоим измерениям, не игровые данные.", "Аралык = киргизилген ылдамдык × учуу убактысы. Бул сенин өлчөөлөрүң боюнча эсеп, оюн маалыматы эмес.", "Distance = entered speed × flight time. This uses your measurements, not game telemetry.")
            )
        }
        item {
            PreferenceSlider(lang, prefs, "feature.snowball.speed", t(lang, "Скорость (блоков/с)", "Ылдамдык (блок/сек.)", "Speed (blocks/sec)"), 20f, 0.1f..100f, 19, format = { "%.1f".format(it) })
        }
        item {
            PreferenceSlider(lang, prefs, "feature.snowball.time", t(lang, "Время полёта (сек.)", "Учуу убактысы (сек.)", "Flight time (sec)"), 1.5f, 0f..30f, 29, format = { "%.1f".format(it) })
        }
        item {
            val distance = flightSpeed.value * flightTime.value
            MetricCard(t(lang, "Оценка расстояния", "Аралык баасы", "Estimated distance"), "%.1f blocks".format(distance), Modifier.fillMaxWidth())
        }
        item {
            SectionCard(
                t(lang, "Auction Helper", "Auction Helper", "Auction helper"),
                t(lang, "Используй вкладку «Аукцион»: ручные цены, медиана и команда с ручным подтверждением.", "«Аукцион» бөлүмүндө кол баалар, медиана жана кол менен ырасталуучу буйрук бар.", "Use the Auction tab for manual prices, a median, and a command you confirm yourself.")
            )
        }
        items(servers) { server ->
            ServerNoteCard(context, lang, prefs, server)
        }
        item {
            ServerNoteCard(context, lang, prefs, t(lang, "Loot helper", "Loot helper", "Loot helper"))
        }
        item {
            SectionCard(
                t(lang, "Event HUD и цены", "Event HUD жана баалар", "Event HUD and prices"),
                t(lang, "События и аукционы не загружаются автоматически: для этого нужен подтверждённый API или пользовательские данные.", "Окуялар жана аукцион автоматтык жүктөлбөйт: ырасталган API же колдонуучу маалыматы керек.", "Events and auction listings are not fetched automatically; a verified API or user-provided data is required.")
            )
        }
    }
}

@Composable
private fun ServerNoteCard(
    context: Context,
    lang: String,
    prefs: android.content.SharedPreferences,
    server: String
) {
    val key = "feature.server.${server.lowercase().replace(' ', '_')}"
    var notes by remember(key) { mutableStateOf(prefs.getString("$key.notes", "") ?: "") }
    var command by remember(key) { mutableStateOf(prefs.getString("$key.command", "") ?: "") }
    Column(
        Modifier.fillMaxWidth().background(FeaturePanel, RoundedCornerShape(13.dp)).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(server, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            notes,
            {
                notes = it.take(1000)
                prefs.edit().putString("$key.notes", notes).apply()
            },
            label = { Text(t(lang, "Твои заметки", "Эскертмелериң", "Your notes")) },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            command,
            {
                command = it.take(256)
                prefs.edit().putString("$key.command", command).apply()
            },
            label = { Text(t(lang, "Твоя команда (необязательно)", "Буйругуң (милдеттүү эмес)", "Your command (optional)")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = {
                if (command.isNotBlank()) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    clipboard.setPrimaryClip(android.content.ClipData.newPlainText("NOVEX server command", command))
                    Toast.makeText(context, t(lang, "Скопировано", "Көчүрүлдү", "Copied"), Toast.LENGTH_SHORT).show()
                }
            },
            enabled = command.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(t(lang, "Скопировать свою команду", "Өз буйругуңду көчүр", "Copy your command")) }
    }
}

@Composable
private fun ParticleStudioScreen(lang: String, prefs: android.content.SharedPreferences) {
    val enabled = prefBoolean(prefs, "feature.particles.enabled", true).value
    val color = prefColor(prefs, "feature.particles.color", Color(0xFFFF43B7))
    val density = prefFloat(prefs, "feature.particles.density", 0.5f, 0f..1f)
    val speed = prefFloat(prefs, "feature.particles.speed", 0.5f, 0f..1f)
    val direction = prefFloat(prefs, "feature.particles.direction", 0f, -1f..1f)
    val reduce = prefBoolean(prefs, "feature.reduce_particles", false).value ||
        prefBoolean(prefs, "feature.low_graphics", false).value
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionCard(
                t(lang, "Студия частиц", "Бөлүкчөлөр студиясы", "Particle studio"),
                t(lang, "Настраиваемая анимация работает только в предпросмотре NOVEX. Minecraft не получает эти эффекты.", "Жөндөлүүчү анимация NOVEX көрүүсүндө гана иштейт. Minecraft бул эффекттерди албайт.", "Configurable animation runs only in the NOVEX preview. Minecraft does not receive these effects.")
            )
        }
        item { ParticlePreview(enabled, color.value, density.value, speed.value, direction.value, reduce) }
        item { PreferenceToggle(lang, prefs, "feature.particles.enabled", t(lang, "Показывать предпросмотр", "Көрүүнү көрсөтүү", "Show preview"), t(lang, "Отключи, чтобы остановить локальную анимацию.", "Жергиликтүү анимацияны токтотуу үчүн өчүр.", "Turn off to stop the local animation."), true) }
        item { ColorPreference(lang, prefs, "feature.particles.color", t(lang, "Цвет", "Түс", "Color"), Color(0xFFFF43B7)) }
        item { PreferenceSlider(lang, prefs, "feature.particles.speed", t(lang, "Скорость", "Ылдамдык", "Speed"), 0.5f, 0f..1f, 9, format = { "${(it * 100).roundToInt()}%" }) }
        item { PreferenceSlider(lang, prefs, "feature.particles.density", t(lang, "Плотность", "Жыштык", "Density"), 0.5f, 0f..1f, 9, format = { "${(it * 100).roundToInt()}%" }) }
        item { PreferenceSlider(lang, prefs, "feature.particles.direction", t(lang, "Направление X", "X багыты", "X direction"), 0f, -1f..1f, 19, format = { "%.1f".format(it) }) }
        item { PreferenceToggle(lang, prefs, "feature.reduce_particles", t(lang, "Уменьшить эффекты NOVEX", "NOVEX эффекттерин азайтуу", "Reduce NOVEX effects"), t(lang, "Влияет на локальный предпросмотр, не на Minecraft.", "Жергиликтүү көрүүгө гана таасир этет.", "Affects the local preview, not Minecraft."), false) }
    }
}

@Composable
private fun ParticlePreview(enabled: Boolean, color: Color, density: Float, speed: Float, direction: Float, reduce: Boolean) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(enabled, speed, reduce) {
        if (enabled && !reduce) {
            while (true) {
                phase = (phase + 0.03f + speed * 0.06f) % 1f
                delay(50)
            }
        } else {
            phase = 0f
        }
    }
    Canvas(
        Modifier.fillMaxWidth().height(190.dp)
            .background(Color(0xFF080B13), RoundedCornerShape(16.dp))
    ) {
        if (enabled) {
            val count = if (reduce) 6 else (8 + (density * 34).roundToInt())
            repeat(count) { index ->
                val seed = index * 0.618f
                val x = ((seed + phase * direction + 1f) % 1f) * size.width
                val y = ((seed * 1.73f + phase * (if (direction >= 0f) 1f else -1f) + 1f) % 1f) * size.height
                val radius = (2.5f + ((index % 4) * 0.8f)) * if (reduce) 0.7f else 1f
                drawCircle(color.copy(alpha = 0.45f + (index % 3) * 0.15f), radius, Offset(x, y))
            }
        }
    }
}

@Composable
private fun PerformanceScreen(context: Context, lang: String, prefs: android.content.SharedPreferences) {
    var fps by remember { mutableIntStateOf(0) }
    var battery by remember { mutableIntStateOf(readBatteryLevel(context)) }
    var temperature by remember { mutableStateOf(readBatteryTemperature(context)) }
    val reduceAnimations = prefBoolean(prefs, "feature.reduce_animations", false)
    val reduceParticles = prefBoolean(prefs, "feature.reduce_particles", false)
    val performanceMode = prefString(prefs, "performance", "balanced")
    val backgroundOptimization = prefBoolean(prefs, "feature.background_optimization", false)
    val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val systemBatterySaver = powerManager.isPowerSaveMode
    val thermalStatus = readThermalStatus(powerManager)
    LaunchedEffect(backgroundOptimization.value) {
        if (backgroundOptimization.value) {
            fps = 0
            return@LaunchedEffect
        }
        var frames = 0
        var windowStart = 0L
        while (true) {
            val frameTime = withFrameNanos { it }
            if (windowStart == 0L) windowStart = frameTime
            frames++
            if (frameTime - windowStart >= 1_000_000_000L) {
                fps = frames
                frames = 0
                windowStart = frameTime
                battery = readBatteryLevel(context)
                temperature = readBatteryTemperature(context)
            }
        }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionCard(
                t(lang, "Performance Center", "Өндүрүмдүүлүк борбору", "Performance center"),
                t(
                    lang,
                    "Показатели относятся к NOVEX и Android. Это не FPS Minecraft и не обещание ускорения игры.",
                    "Көрсөткүчтөр NOVEX жана Android үчүн. Бул Minecraft FPS эмес жана оюнду тездетүү кепилдиги эмес.",
                    "Metrics refer to NOVEX and Android. This is not Minecraft FPS and does not promise to speed up the game."
                )
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                MetricCard(t(lang, "Кадры NOVEX", "NOVEX кадрлары", "NOVEX FPS"), if (fps == 0) "…" else "$fps", Modifier.weight(1f))
                MetricCard(t(lang, "Батарея", "Батарея", "Battery"), if (battery < 0) "—" else "$battery%", Modifier.weight(1f))
                MetricCard(t(lang, "Температура", "Температура", "Temperature"), temperature ?: "—", Modifier.weight(1f))
            }
        }
        item {
            SectionCard(
                t(lang, "Состояние Android", "Android абалы", "Android status"),
                "${t(lang, "Энергосбережение системы", "Тутум энергия үнөмдөө", "System battery saver")}: ${if (systemBatterySaver) t(lang, "включено", "күйүк", "on") else t(lang, "выключено", "өчүк", "off")}\n" +
                    "${t(lang, "Тепловой статус", "Жылуулук абалы", "Thermal status")}: $thermalStatus"
            )
        }
        item {
            Text(t(lang, "Режим NOVEX", "NOVEX режими", "NOVEX mode"), color = FeatureMuted)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf(
                    "performance" to t(lang, "Быстрый", "Ылдам", "Performance"),
                    "balanced" to t(lang, "Баланс", "Тең салмак", "Balanced"),
                    "battery" to t(lang, "Экономия", "Үнөмдөө", "Battery saver")
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = performanceMode.value == key,
                        onClick = {
                            performanceMode.value = key
                            val editor = prefs.edit().putString("performance", key)
                            if (key == "battery") {
                                reduceAnimations.value = true
                                reduceParticles.value = true
                                editor.putBoolean("feature.reduce_animations", true)
                                editor.putBoolean("feature.reduce_particles", true)
                            } else if (key == "performance") {
                                reduceAnimations.value = false
                                reduceParticles.value = false
                                editor.putBoolean("feature.reduce_animations", false)
                                editor.putBoolean("feature.reduce_particles", false)
                            }
                            editor.apply()
                        },
                        label = { Text(label, fontSize = 10.sp) }
                    )
                }
            }
        }
        item { PreferenceToggle(lang, prefs, "feature.low_graphics", t(lang, "Упрощённый интерфейс NOVEX", "Жөнөкөйлөтүлгөн NOVEX интерфейси", "Simplified NOVEX UI"), t(lang, "Сохраняет предпочтение для минимизации эффектов в NOVEX.", "NOVEX эффекттерин азайтуу тандоосун сактайт.", "Stores a preference to minimize NOVEX effects."), false) }
        item {
            Row(
                Modifier.fillMaxWidth().background(FeaturePanel, RoundedCornerShape(12.dp)).padding(11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(t(lang, "Фоновая экономия NOVEX", "NOVEX фондук үнөмдөө", "NOVEX background optimization"), fontWeight = FontWeight.SemiBold)
                    Text(t(lang, "При включении останавливает локальный монитор кадров.", "Күйгүзүлгөндө жергиликтүү кадр мониторун токтотот.", "Stops the local frame monitor while enabled."), color = FeatureMuted, fontSize = 11.sp)
                }
                Switch(
                    checked = backgroundOptimization.value,
                    onCheckedChange = {
                        backgroundOptimization.value = it
                        prefs.edit().putBoolean("feature.background_optimization", it).apply()
                    }
                )
            }
        }
        item { PreferenceToggle(lang, prefs, "feature.reduce_animations", t(lang, "Уменьшить анимации NOVEX", "NOVEX анимацияларын азайтуу", "Reduce NOVEX animations"), t(lang, "Отключает движение в предпросмотрах NOVEX.", "NOVEX көрүүлөрүндөгү кыймылды өчүрөт.", "Disables movement in NOVEX previews."), reduceAnimations.value) }
        item { PreferenceToggle(lang, prefs, "feature.reduce_particles", t(lang, "Уменьшить частицы NOVEX", "NOVEX бөлүкчөлөрүн азайтуу", "Reduce NOVEX particles"), t(lang, "Уменьшает число частиц в студии NOVEX.", "NOVEX студиясындагы бөлүкчөлөрдүн санын азайтат.", "Reduces particles in the NOVEX studio."), reduceParticles.value) }
        item {
            Button(
                onClick = {
                    try {
                        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    } catch (_: android.content.ActivityNotFoundException) {
                        Toast.makeText(context, t(lang, "Настройки батареи недоступны", "Батарея жөндөөлөрү жеткиликсиз", "Battery settings are unavailable"), Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(t(lang, "Открыть настройки батареи Android", "Android батарея жөндөөлөрүн ачуу", "Open Android battery settings"))
            }
        }
        item {
            SectionCard(
                t(lang, "Minecraft", "Minecraft", "Minecraft"),
                t(
                    lang,
                    "Параметры игры открываются в самом Minecraft. NOVEX не меняет графику, частоту кадров, тепловые лимиты или фоновые ограничения Android.",
                    "Оюн жөндөөлөрү Minecraft ичинде өзгөртүлөт. NOVEX графиканы, кадр жыштыгын, жылуулук чектерин же Android чектөөлөрүн өзгөртпөйт.",
                    "Change game settings inside Minecraft. NOVEX does not change its graphics, frame rate, thermal limits, or Android background restrictions."
                )
            )
        }
    }
}

@Composable
private fun ProfilesScreen(
    context: Context,
    lang: String,
    prefs: android.content.SharedPreferences,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onReload: () -> Unit,
    onReset: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }
    val profiles = remember {
        mutableStateListOf<FeatureProfile>().apply { addAll(readProfiles(prefs)) }
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionCard(
                t(lang, "Профили конфигурации", "Конфигурация профилдери", "Configuration profiles"),
                t(
                    lang,
                    "Профили и JSON-файлы содержат только настройки NOVEX; списки паков, файлов, хоткеев и меток не включаются. Импорт применяет настройки только из выбранного файла.",
                    "Профилдер жана JSON файлдар NOVEX жөндөөлөрүн гана камтыйт; пактар, файлдар, баскычтар жана белгилер кирбейт. Импорт тандалган файлдын жөндөөлөрүн гана колдонот.",
                    "Profiles and JSON files contain NOVEX settings only; packs, files, hotkeys, and markers are excluded. Import applies only settings from the selected file."
                )
            )
        }
        item {
            OutlinedTextField(
                name,
                { name = it.take(40) },
                label = { Text(t(lang, "Название профиля", "Профиль аты", "Profile name")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    if (cleanName.isNotEmpty()) {
                        val existing = profiles.indexOfFirst { it.name.equals(cleanName, ignoreCase = true) }
                        val profile = FeatureProfile(cleanName, encodeSettings(prefs).toString())
                        if (existing >= 0) profiles[existing] = profile
                        else if (profiles.size < 20) profiles.add(profile)
                        else Toast.makeText(context, t(lang, "Максимум 20 профилей", "Эң көп 20 профиль", "Maximum 20 profiles"), Toast.LENGTH_SHORT).show()
                        saveProfiles(prefs, profiles)
                        name = ""
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text(t(lang, "Сохранить профиль", "Профилди сактоо", "Save profile")) }
        }
        if (profiles.isEmpty()) {
            item {
                SectionCard(
                    t(lang, "Сохранённых профилей нет", "Сакталган профиль жок", "No saved profiles"),
                    t(lang, "Создай профиль, чтобы сохранить набор настроек NOVEX.", "NOVEX жөндөөлөрүн сактоо үчүн профиль түз.", "Create a profile to save a set of NOVEX preferences.")
                )
            }
        }
        items(profiles, key = { it.name.lowercase() }) { profile ->
            Row(
                Modifier.fillMaxWidth().background(FeaturePanel, RoundedCornerShape(12.dp)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(profile.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                TextButton(onClick = {
                    val applied = applySettingsSnapshot(prefs, JSONObject(profile.snapshot))
                    if (applied) {
                        Toast.makeText(context, t(lang, "Профиль загружен", "Профиль жүктөлдү", "Profile loaded"), Toast.LENGTH_SHORT).show()
                        onReload()
                    } else {
                        Toast.makeText(context, t(lang, "Профиль повреждён", "Профиль бузулган", "Profile is invalid"), Toast.LENGTH_SHORT).show()
                    }
                }) { Text(t(lang, "Загрузить", "Жүктөө", "Load")) }
                TextButton(onClick = {
                    profiles.remove(profile)
                    saveProfiles(prefs, profiles)
                }) { Text("×") }
            }
        }
        item {
            OutlinedButton(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
                Text(t(lang, "Экспортировать настройки JSON", "JSON жөндөөлөрүн экспорттоо", "Export settings as JSON"))
            }
        }
        item {
            OutlinedButton(onClick = onImport, modifier = Modifier.fillMaxWidth()) {
                Text(t(lang, "Импортировать настройки JSON", "JSON жөндөөлөрүн импорттоо", "Import settings JSON"))
            }
        }
        item {
            OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                Text(t(lang, "Сбросить настройки NOVEX", "NOVEX жөндөөлөрүн тазалоо", "Reset NOVEX settings"))
            }
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(t(lang, "Сбросить настройки?", "Жөндөөлөр тазалансынбы?", "Reset settings?")) },
            text = { Text(t(lang, "Будут сброшены параметры приложения и плавающего меню. Ваши пакеты, файлы, команды, метки и профили останутся.", "Колдонмо жана калкыма меню жөндөөлөрү тазаланат. Пактар, файлдар, буйруктар, белгилер жана профилдер калат.", "App and floating-menu preferences will reset. Packs, files, hotkeys, markers, and profiles remain.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    onReset()
                }) { Text(t(lang, "Сбросить", "Тазалоо", "Reset")) }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text(t(lang, "Отмена", "Жокко чыгаруу", "Cancel")) } }
        )
    }
}

private data class FeatureProfile(val name: String, val snapshot: String)

private fun readProfiles(prefs: android.content.SharedPreferences): List<FeatureProfile> = try {
    val array = JSONArray(prefs.getString(PROFILE_KEY, "[]"))
    (0 until array.length()).mapNotNull { index ->
        val obj = array.optJSONObject(index) ?: return@mapNotNull null
        val name = obj.optString("name").trim()
        val snapshot = obj.optString("snapshot")
        if (name.isBlank() || snapshot.isBlank()) null else FeatureProfile(name, snapshot)
    }.take(20)
} catch (_: Exception) {
    emptyList()
}

private fun saveProfiles(prefs: android.content.SharedPreferences, profiles: List<FeatureProfile>) {
    val array = JSONArray()
    profiles.take(20).forEach { array.put(JSONObject().put("name", it.name).put("snapshot", it.snapshot)) }
    prefs.edit().putString(PROFILE_KEY, array.toString()).apply()
}

private fun encodeSettings(prefs: android.content.SharedPreferences): JSONObject {
    val values = JSONObject()
    prefs.all.forEach { (key, value) ->
        if (isSettingsPreference(key)) {
            encodePreference(value)?.let { values.put(key, it) }
        }
    }
    return JSONObject().put("schemaVersion", CONFIG_SCHEMA).put("preferences", values)
}

private fun encodePreference(value: Any?): JSONObject? {
    val (type, jsonValue) = when (value) {
        is String -> "string" to value
        is Boolean -> "boolean" to value
        is Int -> "int" to value
        is Long -> "long" to value
        is Float -> if (value.isFinite()) "float" to value.toDouble() else return null
        is Set<*> -> {
            val strings = value.filterIsInstance<String>()
            if (strings.size != value.size || strings.size > 100) return null
            "string_set" to JSONArray(strings)
        }
        else -> return null
    }
    return JSONObject().put("type", type).put("value", jsonValue)
}

private fun applySettingsSnapshot(
    prefs: android.content.SharedPreferences,
    snapshot: JSONObject
): Boolean {
    if (snapshot.optInt("schemaVersion", -1) != CONFIG_SCHEMA) return false
    val values = snapshot.optJSONObject("preferences") ?: return false
    if (values.length() > 300) return false
    val decoded = linkedMapOf<String, Any>()
    val keys = values.keys()
    while (keys.hasNext()) {
        val key = keys.next()
        if (!isSettingsPreference(key)) return false
        val item = values.optJSONObject(key) ?: return false
        val value = when (item.optString("type")) {
            "string" -> item.optString("value").takeIf { it.length <= 8_192 } ?: return false
            "boolean" -> item.opt("value") as? Boolean ?: return false
            "int" -> item.opt("value").let {
                (it as? Number)?.toLong()?.takeIf { n ->
                    n in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()
                }?.toInt()
            } ?: return false
            "long" -> item.opt("value").let { (it as? Number)?.toLong() } ?: return false
            "float" -> item.opt("value").let { (it as? Number)?.toFloat()?.takeIf(Float::isFinite) } ?: return false
            "string_set" -> {
                val array = item.optJSONArray("value") ?: return false
                if (array.length() > 100) return false
                val strings = linkedSetOf<String>()
                for (i in 0 until array.length()) {
                    val entry = array.optString(i)
                    if (entry.length > 1_024) return false
                    strings.add(entry)
                }
                strings
            }
            else -> return false
        }
        decoded[key] = value
    }
    val editor = prefs.edit()
    prefs.all.keys.filter(::isSettingsPreference).forEach(editor::remove)
    decoded.forEach { (key, value) ->
        when (value) {
            is String -> editor.putString(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Float -> editor.putFloat(key, value)
            is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
        }
    }
    editor.apply()
    PreferenceStates.forget(prefs)
    return true
}

internal fun exportNovexSettings(context: Context, uri: Uri) {
    val prefs = context.getSharedPreferences("novex_settings", Context.MODE_PRIVATE)
    val output = context.contentResolver.openOutputStream(uri)
        ?: throw IOException("Could not open selected export destination")
    output.bufferedWriter(Charsets.UTF_8).use { it.write(encodeSettings(prefs).toString(2)) }
}

internal fun importNovexSettings(context: Context, uri: Uri): Boolean {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IOException("Could not open selected config file")
    val bytes = input.use { stream ->
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            if (output.size() + count > MAX_CONFIG_BYTES) throw IOException("Config file is too large")
            output.write(buffer, 0, count)
        }
        output.toByteArray()
    }
    val parsed = try {
        JSONObject(String(bytes, Charsets.UTF_8))
    } catch (error: Exception) {
        throw IOException("Config file is not valid JSON", error)
    }
    return applySettingsSnapshot(
        context.getSharedPreferences("novex_settings", Context.MODE_PRIVATE),
        parsed
    )
}

@Composable
private fun PreferenceToggle(
    lang: String,
    prefs: android.content.SharedPreferences,
    key: String,
    title: String,
    detail: String,
    default: Boolean,
    onChanged: (Boolean) -> Unit = {}
) {
    val checked = prefBoolean(prefs, key, default)
    Row(
        Modifier.fillMaxWidth().background(FeaturePanel, RoundedCornerShape(12.dp)).padding(11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, color = FeatureMuted, fontSize = 11.sp)
        }
        Switch(
            checked = checked.value,
            onCheckedChange = {
                checked.value = it
                prefs.edit().putBoolean(key, it).apply()
                onChanged(it)
            }
        )
    }
}

@Composable
private fun PreferenceSlider(
    lang: String,
    prefs: android.content.SharedPreferences,
    key: String,
    title: String,
    default: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    format: (Float) -> String = { "%.1f".format(it) }
) {
    val value = prefFloat(prefs, key, default, range)
    Column(
        Modifier.fillMaxWidth().background(FeaturePanel, RoundedCornerShape(12.dp)).padding(11.dp)
    ) {
        Text("$title: ${format(value.value)}", color = Color.White, fontSize = 12.sp)
        Slider(
            value = value.value,
            onValueChange = {
                value.value = it
                prefs.edit().putFloat(key, it).apply()
            },
            valueRange = range,
            steps = steps
        )
    }
}

@Composable
private fun ColorPreference(
    lang: String,
    prefs: android.content.SharedPreferences,
    key: String,
    title: String,
    default: Color
) {
    val selected = prefColor(prefs, key, default)
    Column(
        Modifier.fillMaxWidth().background(FeaturePanel, RoundedCornerShape(12.dp)).padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(title, color = Color.White, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PreviewColors.forEach { color ->
                Box(
                    Modifier.size(30.dp)
                        .background(color, CircleShape)
                        .border(if (selected.value == color) 3.dp else 1.dp, if (selected.value == color) Color.White else FeatureMuted, CircleShape)
                        .clickable {
                            prefs.edit().putInt(key, color.toArgb()).apply()
                            selected.value = color
                        }
                )
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, text: String) {
    Column(
        Modifier.fillMaxWidth().background(FeaturePanel, RoundedCornerShape(14.dp)).padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold)
        Text(text, color = FeatureMuted, fontSize = 12.sp)
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier.background(FeaturePanel, RoundedCornerShape(12.dp)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(title, color = FeatureMuted, fontSize = 10.sp)
        Text(value, color = MaterialTheme.colorScheme.primary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun prefFloat(
    prefs: android.content.SharedPreferences,
    key: String,
    default: Float,
    range: ClosedFloatingPointRange<Float>
): androidx.compose.runtime.MutableState<Float> {
    return PreferenceStates.float(prefs, key, default, range)
}

@Composable
private fun prefInt(
    prefs: android.content.SharedPreferences,
    key: String,
    default: Int,
    range: IntRange
): androidx.compose.runtime.MutableIntState {
    return PreferenceStates.integer(prefs, key, default, range)
}

@Composable
private fun prefBoolean(
    prefs: android.content.SharedPreferences,
    key: String,
    default: Boolean
): androidx.compose.runtime.MutableState<Boolean> = PreferenceStates.boolean(prefs, key, default)

@Composable
private fun prefString(
    prefs: android.content.SharedPreferences,
    key: String,
    default: String
): androidx.compose.runtime.MutableState<String> = PreferenceStates.string(prefs, key, default)

@Composable
private fun prefColor(
    prefs: android.content.SharedPreferences,
    key: String,
    default: Color
): androidx.compose.runtime.MutableState<Color> {
    return PreferenceStates.color(prefs, key, default)
}

private object PreferenceStates {
    private val booleans = WeakHashMap<android.content.SharedPreferences, MutableMap<String, androidx.compose.runtime.MutableState<Boolean>>>()
    private val floats = WeakHashMap<android.content.SharedPreferences, MutableMap<String, androidx.compose.runtime.MutableState<Float>>>()
    private val integers = WeakHashMap<android.content.SharedPreferences, MutableMap<String, androidx.compose.runtime.MutableIntState>>()
    private val strings = WeakHashMap<android.content.SharedPreferences, MutableMap<String, androidx.compose.runtime.MutableState<String>>>()
    private val colors = WeakHashMap<android.content.SharedPreferences, MutableMap<String, androidx.compose.runtime.MutableState<Color>>>()

    @Synchronized
    fun boolean(prefs: android.content.SharedPreferences, key: String, default: Boolean) =
        booleans.getOrPut(prefs) { mutableMapOf() }.getOrPut(key) {
            mutableStateOf(prefs.getBoolean(key, default))
        }

    @Synchronized
    fun float(
        prefs: android.content.SharedPreferences,
        key: String,
        default: Float,
        range: ClosedFloatingPointRange<Float>
    ) = floats.getOrPut(prefs) { mutableMapOf() }.getOrPut(key) {
        mutableFloatStateOf(prefs.getFloat(key, default).coerceIn(range))
    }

    @Synchronized
    fun integer(
        prefs: android.content.SharedPreferences,
        key: String,
        default: Int,
        range: IntRange
    ) = integers.getOrPut(prefs) { mutableMapOf() }.getOrPut(key) {
        mutableIntStateOf(prefs.getInt(key, default).coerceIn(range))
    }

    @Synchronized
    fun string(prefs: android.content.SharedPreferences, key: String, default: String) =
        strings.getOrPut(prefs) { mutableMapOf() }.getOrPut(key) {
            mutableStateOf(prefs.getString(key, default) ?: default)
        }

    @Synchronized
    fun color(prefs: android.content.SharedPreferences, key: String, default: Color) =
        colors.getOrPut(prefs) { mutableMapOf() }.getOrPut(key) {
            mutableStateOf(Color(prefs.getInt(key, default.toArgb())))
        }

    @Synchronized
    fun forget(prefs: android.content.SharedPreferences) {
        booleans.remove(prefs)
        floats.remove(prefs)
        integers.remove(prefs)
        strings.remove(prefs)
        colors.remove(prefs)
    }
}

private fun readBatteryLevel(context: Context): Int {
    val manager = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    return manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 } ?: -1
}

private fun readBatteryTemperature(context: Context): String? {
    val intent = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        ?: return null
    val tenthsCelsius = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
    if (tenthsCelsius == Int.MIN_VALUE || tenthsCelsius !in -500..1_000) return null
    return "%.1f°C".format(tenthsCelsius / 10f)
}

private fun readThermalStatus(powerManager: PowerManager): String {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return "—"
    val status = powerManager.currentThermalStatus
    return when (status) {
        PowerManager.THERMAL_STATUS_NONE -> "normal"
        PowerManager.THERMAL_STATUS_LIGHT -> "light"
        PowerManager.THERMAL_STATUS_MODERATE -> "moderate"
        PowerManager.THERMAL_STATUS_SEVERE -> "severe"
        PowerManager.THERMAL_STATUS_CRITICAL -> "critical"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "shutdown"
        else -> "unknown"
    }
}
