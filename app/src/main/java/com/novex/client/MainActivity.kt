package com.novex.client

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.toArgb
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import kotlin.math.roundToLong

private const val MINECRAFT_PACKAGE = "com.mojang.minecraftpe"
private const val PREFS_NAME = "novex_settings"
private const val PACKS_KEY = "resource_packs"
private val Bg = Color(0xFF0B0E16)
private val Panel = Color(0xFF171D2B)
private val Accent = Color(0xFF9B75FF)
private val Muted = Color(0xFFAAB3C5)

private data class Hotkey(val title: String, val command: String)
private data class Waypoint(val title: String, val coords: String)
private data class LocalFile(val name: String, val uri: String, val type: String)
private data class ResourcePack(
    val id: String,
    val uri: String,
    val name: String,
    val version: String,
    val iconBase64: String?,
    val enabled: Boolean,
    val priority: Int
)

class MainActivity : ComponentActivity() {
    private val importedPacks = mutableStateListOf<ResourcePack>()
    private val localFiles = mutableStateListOf<LocalFile>()
    private var skinBitmap by mutableStateOf<Bitmap?>(null)
    private var installedMinecraftVersion by mutableStateOf<String?>(null)
    private var overlayMarkerEnabled by mutableStateOf(false)
    private var requestedTab by mutableIntStateOf(0)
    private var pendingOverlayPermission = false
    private var pendingMinecraftLaunch = false

    private val packPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) importResourcePack(uri)
        }
    private val filePicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) addLocalFile(uri)
        }
    private val skinPicker =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) importSkin(uri)
        }
    private val skinSaver =
        registerForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri: Uri? ->
            val bitmap = skinBitmap
            if (uri != null && bitmap != null) {
                try {
                    contentResolver.openOutputStream(uri)?.use { output ->
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                            throw IOException("Could not encode skin PNG")
                        }
                    } ?: throw IOException("Could not open selected destination")
                    toast(this, t(language(), "Скин сохранён", "Скин сакталды", "Skin saved"))
                } catch (error: IOException) {
                    toast(this, t(language(), "Не удалось сохранить скин", "Скинди сактоо мүмкүн болгон жок", "Could not save skin"))
                }
            }
        }
    private val configExporter =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
            if (uri != null) {
                try {
                    exportNovexSettings(this, uri)
                    toast(this, t(language(), "Настройки экспортированы", "Жөндөөлөр экспорттолду", "Settings exported"))
                } catch (_: IOException) {
                    toast(this, t(language(), "Не удалось сохранить конфигурацию", "Конфигурацияны сактоо мүмкүн болгон жок", "Could not save configuration"))
                } catch (_: SecurityException) {
                    toast(this, t(language(), "Нет доступа к выбранному файлу", "Тандалган файлга уруксат жок", "Cannot access the selected file"))
                }
            }
        }
    private val configImporter =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                try {
                    if (importNovexSettings(this, uri)) {
                        toast(this, t(language(), "Настройки импортированы", "Жөндөөлөр импорттолду", "Settings imported"))
                        recreate()
                    } else {
                        toast(this, t(language(), "Файл конфигурации не подходит или повреждён", "Конфигурация файлы туура эмес же бузулган", "Config file is invalid or damaged"))
                    }
                } catch (_: IOException) {
                    toast(this, t(language(), "Не удалось прочитать конфигурацию", "Конфигурацияны окуу мүмкүн болгон жок", "Could not read configuration"))
                } catch (_: SecurityException) {
                    toast(this, t(language(), "Нет доступа к выбранному файлу", "Тандалган файлга уруксат жок", "Cannot access the selected file"))
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        importedPacks.addAll(loadPacks(prefs))
        localFiles.addAll(loadLocalFiles(prefs))
        overlayMarkerEnabled = prefs.getBoolean(MarkerOverlayService.PREF_ENABLED, false)
        requestedTab = intent.getIntExtra(MarkerOverlayService.EXTRA_OPEN_TAB, 0).coerceIn(0, 9)
        refreshMinecraftVersion()
        setContent {
            NovexApp(
                context = this,
                packs = importedPacks,
                localFiles = localFiles,
                initialSkinBitmap = skinBitmap,
                installedMinecraftVersion = installedMinecraftVersion,
                overlayMarkerEnabled = overlayMarkerEnabled,
                initialTab = requestedTab,
                onImportPack = { packPicker.launch(arrayOf("*/*")) },
                onPickFile = { filePicker.launch(arrayOf("*/*")) },
                onPickSkin = { skinPicker.launch(arrayOf("image/png")) },
                onSaveSkin = { bitmap ->
                    skinBitmap = bitmap
                    skinSaver.launch("novex-skin.png")
                },
                onOpenFile = { uri -> openLocalFile(uri) },
                onRefreshMinecraft = ::refreshMinecraftVersion,
                onOverlayEnabledChange = ::updateOverlayMarkerEnabled,
                onLaunchMinecraft = ::launchMinecraftWithMenu,
                onExportConfig = { configExporter.launch("novex-config.json") },
                onImportConfig = { configImporter.launch(arrayOf("application/json", "text/json", "*/*")) },
                onReloadConfig = { recreate() },
                onResetConfig = {
                    stopService(
                        Intent(this, MarkerOverlayService::class.java)
                            .setAction(MarkerOverlayService.ACTION_STOP)
                    )
                    clearNovexSettings(getSharedPreferences(PREFS_NAME, MODE_PRIVATE))
                    getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                        .putBoolean(MarkerOverlayService.PREF_ENABLED, false)
                        .apply()
                    recreate()
                }
            )
        }
    }

    private fun addLocalFile(uri: Uri) {
        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Some document providers grant only temporary access.
        }
        val name = contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameColumn >= 0) cursor.getString(nameColumn) else null
        } ?: uri.lastPathSegment ?: uri.toString()
        val type = contentResolver.getType(uri) ?: "application/octet-stream"
        if (localFiles.none { it.uri == uri.toString() }) {
            localFiles.add(LocalFile(name, uri.toString(), type))
            saveLocalFiles(getSharedPreferences(PREFS_NAME, MODE_PRIVATE), localFiles)
        }
    }

    private fun importSkin(uri: Uri) {
        try {
            val source = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                ?: throw IOException("Could not read selected image")
            skinBitmap = Bitmap.createScaledBitmap(source, 64, 64, false)
            if (source !== skinBitmap && !source.isRecycled) source.recycle()
        } catch (_: IOException) {
            toast(this, t(language(), "Не удалось открыть PNG скина", "Скиндин PNG файлын ачуу мүмкүн болгон жок", "Could not open skin PNG"))
        } catch (_: IllegalArgumentException) {
            toast(this, t(language(), "Файл не является изображением", "Файл сүрөт эмес", "File is not a valid image"))
        }
    }

    private fun openLocalFile(uri: String) {
        try {
            val fileUri = Uri.parse(uri)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(fileUri, contentResolver.getType(fileUri))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            toast(this, t(language(), "Нет приложения для этого файла", "Бул файлды ача турган колдонмо жок", "No app can open this file"))
        } catch (_: SecurityException) {
            toast(this, t(language(), "Нет доступа к файлу", "Файлга жетүү мүмкүн эмес", "File access is unavailable"))
        }
    }

    private fun language(): String =
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getString("lang", "ru") ?: "ru"

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        requestedTab = intent.getIntExtra(MarkerOverlayService.EXTRA_OPEN_TAB, 0).coerceIn(0, 9)
    }

    override fun onResume() {
        super.onResume()
        refreshMinecraftVersion()
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        if (pendingOverlayPermission) {
            pendingOverlayPermission = false
            if (Settings.canDrawOverlays(this)) {
                prefs.edit().putBoolean(MarkerOverlayService.PREF_ENABLED, true).apply()
                overlayMarkerEnabled = true
                startMarkerOverlayService(this)
            } else {
                toast(
                    this,
                    t(
                        prefs.getString("lang", "ru") ?: "ru",
                        "Разрешение на плавающую метку не предоставлено",
                        "Калкыма белгиге уруксат берилген жок",
                        "Overlay permission was not granted"
                    )
                )
            }
            if (pendingMinecraftLaunch) {
                pendingMinecraftLaunch = false
                launchMinecraft(this, prefs.getString("lang", "ru") ?: "ru")
            }
        } else {
            overlayMarkerEnabled = prefs.getBoolean(MarkerOverlayService.PREF_ENABLED, false)
            if (overlayMarkerEnabled && Settings.canDrawOverlays(this)) {
                startMarkerOverlayService(this)
            } else if (overlayMarkerEnabled) {
                prefs.edit().putBoolean(MarkerOverlayService.PREF_ENABLED, false).apply()
                overlayMarkerEnabled = false
            }
        }
    }

    private fun updateOverlayMarkerEnabled(enabled: Boolean) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val lang = prefs.getString("lang", "ru") ?: "ru"
        if (!enabled) {
            prefs.edit().putBoolean(MarkerOverlayService.PREF_ENABLED, false).apply()
            overlayMarkerEnabled = false
            stopService(Intent(this, MarkerOverlayService::class.java))
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            pendingOverlayPermission = true
            toast(
                this,
                t(
                    lang,
                    "Разрешите NOVEX показываться поверх других приложений",
                    "NOVEXке башка колдонмолордун үстүндө көрсөтүүгө уруксат бериңиз",
                    "Allow NOVEX to display over other apps"
                )
            )
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (_: android.content.ActivityNotFoundException) {
                pendingOverlayPermission = false
                toast(
                    this,
                    t(
                        lang,
                        "Не удалось открыть настройки разрешений Android",
                        "Android уруксат жөндөөлөрүн ачуу мүмкүн болгон жок",
                        "Could not open Android permission settings"
                    )
                )
            }
            return
        }

        prefs.edit().putBoolean(MarkerOverlayService.PREF_ENABLED, true).apply()
        overlayMarkerEnabled = true
        startMarkerOverlayService(this)
    }

    private fun launchMinecraftWithMenu() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val lang = prefs.getString("lang", "ru") ?: "ru"
        val launchIntent = packageManager.getLaunchIntentForPackage(MINECRAFT_PACKAGE)
        if (launchIntent == null) {
            toast(
                this,
                t(
                    lang,
                    "Minecraft Bedrock не установлен",
                    "Minecraft Bedrock орнотулган эмес",
                    "Minecraft Bedrock is not installed"
                )
            )
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            pendingOverlayPermission = true
            pendingMinecraftLaunch = true
            requestOverlayPermission(lang)
            return
        }

        prefs.edit().putBoolean(MarkerOverlayService.PREF_ENABLED, true).apply()
        overlayMarkerEnabled = true
        startMarkerOverlayService(this)
        startActivity(launchIntent)
    }

    private fun requestOverlayPermission(lang: String) {
        toast(
            this,
            t(
                lang,
                "Разрешите NOVEX показываться поверх Minecraft",
                "NOVEXке Minecraft үстүндө көрсөтүүгө уруксат бериңиз",
                "Allow NOVEX to display over Minecraft"
            )
        )
        try {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        } catch (_: android.content.ActivityNotFoundException) {
            pendingOverlayPermission = false
            pendingMinecraftLaunch = false
            toast(
                this,
                t(
                    lang,
                    "Не удалось открыть настройки разрешений Android",
                    "Android уруксат жөндөөлөрүн ачуу мүмкүн болгон жок",
                    "Could not open Android permission settings"
                )
            )
        }
    }

    private fun importResourcePack(uri: Uri) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val lang = prefs.getString("lang", "ru") ?: "ru"
        try {
            val parsed = inspectPackArchive(this, uri, lang)
            if (parsed.isEmpty()) {
                toast(
                    this,
                    t(
                        lang,
                        "Архив не содержит manifest.json ресурс-пака",
                        "Архивде ресурс топтомунун manifest.json файлы жок",
                        "The archive does not contain a resource-pack manifest.json"
                    )
                )
                return
            }
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
            val additions = parsed
                .filterNot { pack -> importedPacks.any { it.id == pack.id } }
                .mapIndexed { index, pack ->
                    pack.copy(priority = importedPacks.size + index)
                }
            importedPacks.addAll(additions)
            savePacks(prefs, importedPacks)
            toast(
                this,
                if (additions.isEmpty()) {
                    t(lang, "Этот ресурс-пак уже есть в списке", "Бул ресурстук топтом тизмеде бар", "This resource pack is already listed")
                } else {
                    t(
                        lang,
                        "Добавлен в список NOVEX; применение в Minecraft не подтверждено",
                        "NOVEX тизмесине кошулду; Minecraftта колдонулганы ырасталган жок",
                        "Added to NOVEX list; Minecraft application is unverified"
                    )
                }
            )
        } catch (_: IOException) {
            toast(
                this,
                t(
                    lang,
                    "Не удалось прочитать архив. Нужен ZIP, MCPACK или MCADDON.",
                    "Архивди окуу мүмкүн болгон жок. ZIP, MCPACK же MCADDON керек.",
                    "Could not read the archive. Use ZIP, MCPACK, or MCADDON."
                )
            )
        } catch (_: SecurityException) {
            toast(
                this,
                t(
                    lang,
                    "Android не разрешил сохранить доступ к файлу",
                    "Android файлга кирүү уруксатын сактоого жол берген жок",
                    "Android did not allow persistent access to the file"
                )
            )
        } catch (_: RuntimeException) {
            toast(
                this,
                t(lang, "Не удалось разобрать ресурс-пак", "Ресурстук топтомду окуу мүмкүн болгон жок", "Could not parse the resource pack")
            )
        }
    }

    private fun refreshMinecraftVersion() {
        installedMinecraftVersion = try {
            val info = if (Build.VERSION.SDK_INT >= 33) {
                packageManager.getPackageInfo(
                    MINECRAFT_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(MINECRAFT_PACKAGE, 0)
            }
            val versionCode = if (Build.VERSION.SDK_INT >= 28) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                info.versionCode.toLong()
            }
            "${info.versionName ?: "?"} ($versionCode)"
        } catch (_: PackageManager.NameNotFoundException) {
            null
        }
    }
}

@Composable
private fun NovexApp(
    context: Context,
    packs: androidx.compose.runtime.snapshots.SnapshotStateList<ResourcePack>,
    localFiles: androidx.compose.runtime.snapshots.SnapshotStateList<LocalFile>,
    initialSkinBitmap: Bitmap?,
    installedMinecraftVersion: String?,
    overlayMarkerEnabled: Boolean,
    initialTab: Int,
    onImportPack: () -> Unit,
    onPickFile: () -> Unit,
    onPickSkin: () -> Unit,
    onSaveSkin: (Bitmap) -> Unit,
    onOpenFile: (String) -> Unit,
    onRefreshMinecraft: () -> Unit,
    onOverlayEnabledChange: (Boolean) -> Unit,
    onLaunchMinecraft: () -> Unit,
    onExportConfig: () -> Unit,
    onImportConfig: () -> Unit,
    onReloadConfig: () -> Unit,
    onResetConfig: () -> Unit
) {
    val prefs = remember { context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE) }
    var lang by remember { mutableStateOf(prefs.getString("lang", "ru") ?: "ru") }
    var accent by remember {
        mutableStateOf(Color(prefs.getInt("theme_accent", Accent.toArgb())))
    }
    var tab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var skin by remember(initialSkinBitmap) {
        mutableStateOf(initialSkinBitmap?.copy(Bitmap.Config.ARGB_8888, true))
    }
    var skinRevision by remember { mutableIntStateOf(0) }
    var itemName by remember { mutableStateOf("") }
    var rawPrices by remember { mutableStateOf("") }
    var adjustment by remember { mutableIntStateOf(0) }
    var autoSellConfirm by remember { mutableStateOf(true) }
    var commandTitle by remember { mutableStateOf("") }
    var commandText by remember { mutableStateOf("") }
    var waypointTitle by remember { mutableStateOf("") }
    var waypointCoords by remember { mutableStateOf("") }
    var fastDrop by remember { mutableStateOf(prefs.getBoolean("fast_drop", false)) }
    var fastDropDelay by remember { mutableFloatStateOf(prefs.getFloat("drop_delay", 0.5f)) }
    var performance by remember {
        mutableStateOf(prefs.getString("performance", "balanced") ?: "balanced")
    }
    var eventHud by remember { mutableStateOf(prefs.getBoolean("event_hud", false)) }
    var minimap by remember { mutableStateOf(prefs.getBoolean("minimap", false)) }
    var underground by remember { mutableStateOf(prefs.getBoolean("underground", false)) }
    val hotkeys = remember {
        mutableStateListOf<Hotkey>().apply { addAll(loadHotkeys(prefs)) }
    }
    val waypoints = remember {
        mutableStateListOf<Waypoint>().apply { addAll(loadWaypoints(prefs)) }
    }

    val enteredPrices = remember(rawPrices) {
        rawPrices.split(",", ";", " ", "\n")
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it > 0 }
            .sorted()
    }
    val median = when {
        enteredPrices.isEmpty() -> null
        enteredPrices.size % 2 == 1 -> enteredPrices[enteredPrices.size / 2]
        else -> {
            val lower = enteredPrices[enteredPrices.size / 2 - 1]
            val upper = enteredPrices[enteredPrices.size / 2]
            lower + (upper - lower) / 2
        }
    }
    val average = enteredPrices.takeIf { it.isNotEmpty() }?.let {
        (it.sumOf(Long::toDouble) / it.size).roundToLong()
    }
    val recommended = median?.let { (it * (100 + adjustment) / 100).coerceAtLeast(1) }
    val tabs = listOf(
        t(lang, "Главная", "Башкы бет", "Home"),
        t(lang, "Аукцион", "Аукцион", "Auction"),
        t(lang, "Команды", "Буйруктар", "Hotkeys"),
        t(lang, "Метки", "Белгилер", "Markers"),
        t(lang, "Ресурсы", "Ресурстар", "Packs"),
        t(lang, "Совместимость", "Шайкештик", "Compatibility"),
        t(lang, "Настройки", "Жөндөөлөр", "Settings"),
        t(lang, "Файлы", "Файлдар", "Files"),
        t(lang, "Скин", "Скин", "Skin"),
        t(lang, "Инструменты", "Куралдар", "Tools")
    )

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Bg,
            surface = Panel,
            primary = accent,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Scaffold(containerColor = Bg) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 15.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.ic_novex_bolt),
                        contentDescription = "NOVEX CLIENT",
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF3D2D72), Color(0xFF171D2B))
                                ),
                                RoundedCornerShape(12.dp)
                            )
                            .padding(5.dp),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("NOVEX CLIENT", fontSize = 23.sp, fontWeight = FontWeight.Black)
                        Text(
                            t(lang, "ЛАУНЧЕР MINECRAFT BEDROCK", "MINECRAFT BEDROCK ЛАУНЧЕРИ", "MINECRAFT BEDROCK LAUNCHER"),
                            color = Muted,
                            fontSize = 10.sp
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tabs.forEachIndexed { index, label ->
                        FilterChip(
                            selected = tab == index,
                            onClick = { tab = index },
                            label = { Text(label, fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                when (tab) {
                    0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        item {
                            LauncherHero(
                                lang = lang,
                                installedMinecraftVersion = installedMinecraftVersion,
                                onLaunchMinecraft = onLaunchMinecraft,
                                onOpenSettings = { tab = 6 },
                                onOpenPacks = { tab = 4 }
                            )
                        }
                        item {
                            InfoCard(
                                t(lang, "Меню NOVEX", "NOVEX менюсу", "NOVEX menu"),
                                t(
                                    lang,
                                    "Настраивайте параметры самого NOVEX и открывайте инструменты из вкладок. Эти переключатели не меняют настройки или содержимое Minecraft.",
                                    "NOVEX жөндөөлөрүн өзгөртүп, бөлүмдөрдөгү куралдарды ачыңыз. Бул которгучтар Minecraft жөндөөлөрүн же мазмунун өзгөртпөйт.",
                                    "Adjust NOVEX preferences and open tools from the tabs. These switches do not change Minecraft settings or content."
                                )
                            )
                        }
                        item {
                            InfoCard(
                                t(lang, "Оригинальный лаунчер NOVEX", "Оригиналдуу NOVEX лаунчери", "An original NOVEX launcher"),
                                t(
                                    lang,
                                    "Кнопка запуска открывает установленное приложение Minecraft Bedrock. NOVEX не встраивается в игру и не копирует другой клиент.",
                                    "Ишке киргизүү баскычы орнотулган Minecraft Bedrock колдонмосун ачат. NOVEX оюнга кошулбайт жана башка клиентти көчүрбөйт.",
                                    "The launch button opens the installed Minecraft Bedrock app. NOVEX does not embed into the game or copy another client."
                                )
                            )
                        }
                    }

                    1 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        item {
                            Text(
                                t(lang, "ПОМОЩНИК АУКЦИОНА", "АУКЦИОН ЖАРДАМЧЫСЫ", "AUCTION ASSISTANT"),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        item {
                            OutlinedTextField(
                                itemName,
                                { itemName = it },
                                label = { Text(t(lang, "Название предмета", "Буюмдун аты", "Item name")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            OutlinedTextField(
                                rawPrices,
                                { rawPrices = it },
                                label = {
                                    Text(
                                        t(
                                            lang,
                                            "Цены через запятую",
                                            "Бааларды үтүр менен бөлүңүз",
                                            "Prices separated by commas"
                                        )
                                    )
                                },
                                supportingText = {
                                    Text(
                                        t(
                                            lang,
                                            "Например: 320000, 350000, 380000",
                                            "Мисалы: 320000, 350000, 380000",
                                            "Example: 320000, 350000, 380000"
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                        }
                        item {
                            Text(
                                "${t(lang, "Медианная цена", "Медианалык баа", "Median price")}: ${median ?: "—"}",
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${t(lang, "Средняя цена", "Орточо баа", "Average price")}: ${average ?: "—"}",
                                color = Muted,
                                fontSize = 12.sp
                            )
                        }
                        item {
                            Text(
                                "${t(lang, "Корректировка", "Түзөтүү", "Adjustment")}: $adjustment%",
                                color = Muted
                            )
                            Slider(
                                value = adjustment.toFloat(),
                                onValueChange = { adjustment = it.toInt() },
                                valueRange = -30f..30f,
                                steps = 11
                            )
                        }
                        item {
                            Text(
                                "${t(lang, "Рекомендуемая цена", "Сунушталган баа", "Recommended price")}: ${recommended ?: "—"}",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = autoSellConfirm,
                                    onCheckedChange = { autoSellConfirm = it }
                                )
                                Text(
                                    t(
                                        lang,
                                        "Подтверждать перед продажей",
                                        "Сатуудан мурун ырастоо",
                                        "Require confirmation before sale"
                                    )
                                )
                            }
                        }
                        item {
                            Button(
                                enabled = recommended != null && itemName.isNotBlank() && autoSellConfirm,
                                onClick = {
                                    copyText(context, "/ah sell $recommended")
                                    toast(
                                        context,
                                        t(lang, "Команда скопирована", "Буйрук көчүрүлдү", "Command copied")
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(t(lang, "Скопировать команду продажи", "Сатуу буйругун көчүрүү", "Copy sell command"))
                            }
                            Text(
                                t(
                                    lang,
                                    "Цены вводятся вручную; команда копируется, но не отправляется в Minecraft.",
                                    "Баалар кол менен киргизилет; буйрук көчүрүлөт, бирок Minecraftка жөнөтүлбөйт.",
                                    "Prices are entered manually; the command is copied, not sent to Minecraft."
                                ),
                                color = Muted,
                                fontSize = 11.sp
                            )
                        }
                        item {
                            OutlinedButton(
                                onClick = { rawPrices = ""; itemName = "" },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(t(lang, "Очистить", "Тазалоо", "Clear"))
                            }
                        }
                    }

                    2 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Text(
                                t(lang, "КОМАНДНЫЕ КНОПКИ", "БУЙРУК БАСЫЧТАРЫ", "COMMAND HOTKEYS"),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        item {
                            OutlinedTextField(
                                commandTitle,
                                { commandTitle = it },
                                label = { Text(t(lang, "Название кнопки", "Баскычтын аты", "Button name")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            OutlinedTextField(
                                commandText,
                                { commandText = it },
                                label = { Text(t(lang, "Команда, например /home", "Буйрук, мисалы /home", "Command, e.g. /home")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            Button(
                                onClick = {
                                    if (commandTitle.isNotBlank() && commandText.trim().startsWith("/")) {
                                        hotkeys.add(Hotkey(commandTitle.trim(), commandText.trim()))
                                        saveHotkeys(prefs, hotkeys)
                                        commandTitle = ""
                                        commandText = ""
                                    } else {
                                        toast(context, t(lang, "Укажите название и команду с /", "Атын жана / менен башталган буйрукту жазыңыз", "Enter a name and a command starting with /"))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(t(lang, "Добавить", "Кошуу", "Add"))
                            }
                        }
                        items(hotkeys) { hotkey ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .background(Panel, RoundedCornerShape(12.dp))
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(hotkey.title, fontWeight = FontWeight.SemiBold)
                                    Text(hotkey.command, color = Muted, fontSize = 11.sp)
                                }
                                Button(onClick = {
                                    copyText(context, hotkey.command)
                                    toast(context, t(lang, "Команда скопирована", "Буйрук көчүрүлдү", "Command copied"))
                                }) {
                                    Text(t(lang, "Копировать", "Көчүрүү", "Copy"))
                                }
                                TextButton(onClick = {
                                    hotkeys.remove(hotkey)
                                    saveHotkeys(prefs, hotkeys)
                                }) { Text("×") }
                            }
                        }
                        item {
                            Text(
                                t(
                                    lang,
                                    "Команды копируются в буфер обмена; отправки в игру нет.",
                                    "Буйруктар алмашуу буферине көчүрүлөт; оюнга жөнөтүлбөйт.",
                                    "Commands are copied to the clipboard; they are not sent to the game."
                                ),
                                color = Muted,
                                fontSize = 11.sp
                            )
                        }
                    }

                    3 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Text(
                                t(lang, "МЕТКИ КАРТЫ", "КАРТА БЕЛГИЛЕРИ", "MAP MARKERS"),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        item {
                            OutlinedTextField(
                                waypointTitle,
                                { waypointTitle = it },
                                label = { Text(t(lang, "Название", "Аты", "Name")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            OutlinedTextField(
                                waypointCoords,
                                { waypointCoords = it },
                                label = { Text(t(lang, "Координаты X, Y, Z", "X, Y, Z координаталары", "Coordinates X, Y, Z")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            Button(
                                onClick = {
                                    val parts = waypointCoords.split(",").map { it.trim() }
                                    if (waypointTitle.isNotBlank() && parts.size == 3 && parts.all { it.toDoubleOrNull() != null }) {
                                        waypoints.add(Waypoint(waypointTitle.trim(), parts.joinToString(", ")))
                                        saveWaypoints(prefs, waypoints)
                                        waypointTitle = ""
                                        waypointCoords = ""
                                    } else {
                                        toast(context, t(lang, "Введите координаты X, Y, Z", "X, Y, Z координаталарын киргизиңиз", "Enter coordinates as X, Y, Z"))
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(t(lang, "Сохранить", "Сактоо", "Save"))
                            }
                        }
                        items(waypoints) { waypoint ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .background(Panel, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(waypoint.title, fontWeight = FontWeight.Bold)
                                    Text(waypoint.coords, color = Muted, fontSize = 12.sp)
                                }
                                TextButton(onClick = {
                                    waypoints.remove(waypoint)
                                    saveWaypoints(prefs, waypoints)
                                }) {
                                    Text(t(lang, "Удалить", "Өчүрүү", "Delete"))
                                }
                            }
                        }
                        item {
                            InfoCard(
                                t(lang, "Только локальные метки", "Жергиликтүү белгилер гана", "Local markers only"),
                                t(
                                    lang,
                                    "Координаты не считываются из мира и не отображаются поверх Minecraft.",
                                    "Координаталар дүйнөдөн окулбайт жана Minecraft үстүнө чыгарылбайт.",
                                    "Coordinates are not read from the world or rendered over Minecraft."
                                )
                            )
                        }
                    }

                    4 -> ResourcePacksScreen(
                        lang = lang,
                        context = context,
                        packs = packs,
                        prefs = prefs,
                        onImportPack = onImportPack
                    )

                    5 -> CompatibilityScreen(
                        lang = lang,
                        installedMinecraftVersion = installedMinecraftVersion,
                        onRefreshMinecraft = onRefreshMinecraft,
                        onLaunchMinecraft = onLaunchMinecraft
                    )

                    6 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Text(t(lang, "НАСТРОЙКИ", "ЖӨНДӨӨЛӨР", "SETTINGS"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        item { Text(t(lang, "Язык", "Тил", "Language"), color = Muted) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf("ru" to "Русский", "ky" to "Кыргызча", "en" to "English").forEach { (code, name) ->
                                    FilterChip(
                                        selected = lang == code,
                                        onClick = {
                                            lang = code
                                            prefs.edit().putString("lang", code).apply()
                                        },
                                        label = { Text(name, fontSize = 10.sp) }
                                    )
                                }
                            }

                        }
                        item {
                            Text(
                                t(lang, "Цвет темы", "Теманын түсү", "Theme color"),
                                color = Muted
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                listOf(
                                    Color(0xFF9B75FF),
                                    Color(0xFF258BFF),
                                    Color(0xFFFF4F75),
                                    Color(0xFF27C781)
                                ).forEach { color ->
                                    Box(
                                        Modifier
                                            .size(32.dp)
                                            .background(color, RoundedCornerShape(10.dp))
                                            .border(
                                                width = if (accent == color) 3.dp else 1.dp,
                                                color = if (accent == color) Color.White else Muted,
                                                shape = RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                accent = color
                                                prefs.edit().putInt("theme_accent", color.toArgb()).apply()
                                            }
                                    )
                                }
                            }
                        }
                        item {
                            ToggleRow(
                                t(lang, "Fast Drop", "Fast Drop", "Fast Drop"),
                                t(lang, "Только настройка NOVEX; не меняет управление Minecraft", "NOVEX жөндөөсү гана; Minecraft башкаруусун өзгөртпөйт", "NOVEX preference only; does not change Minecraft controls"),
                                fastDrop
                            ) {
                                fastDrop = it
                                prefs.edit().putBoolean("fast_drop", it).apply()
                            }
                        }
                        item {
                            Text(
                                "${t(lang, "Задержка", "Кечигүү", "Delay")}: ${"%.1f".format(fastDropDelay)} ${t(lang, "сек.", "сек.", "sec")}",
                                color = Muted
                            )
                            Slider(
                                value = fastDropDelay,
                                onValueChange = {
                                    fastDropDelay = it
                                    prefs.edit().putFloat("drop_delay", it).apply()
                                },
                                valueRange = 0.2f..1.5f
                            )
                        }
                        item { Text(t(lang, "Режим производительности NOVEX", "NOVEX өндүрүмдүүлүк режими", "NOVEX performance mode"), color = Muted) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                listOf(
                                    "performance" to t(lang, "Быстрый", "Ылдам", "Performance"),
                                    "balanced" to t(lang, "Баланс", "Тең салмак", "Balanced"),
                                    "battery" to t(lang, "Экономия", "Үнөмдөө", "Battery saver")
                                ).forEach { (key, label) ->
                                    FilterChip(
                                        selected = performance == key,
                                        onClick = {
                                            performance = key
                                            prefs.edit().putString("performance", key).apply()
                                        },
                                        label = { Text(label, fontSize = 10.sp) }
                                    )
                                }
                            }

                        }
                        item {
                            ToggleRow(
                                t(lang, "Event HUD", "Event HUD", "Event HUD"),
                                t(lang, "Нет подтверждённого источника событий", "Ырасталган окуя булагы жок", "No verified event source"),
                                eventHud
                            ) {
                                eventHud = it
                                prefs.edit().putBoolean("event_hud", it).apply()
                            }
                        }
                        item {
                            ToggleRow(
                                t(lang, "Мини-карта", "Мини-карта", "Minimap"),
                                t(lang, "Настройка NOVEX; карта мира не считывается", "NOVEX жөндөөсү; дүйнөнүн картасы окулбайт", "NOVEX preference; world map is not read"),
                                minimap
                            ) {
                                minimap = it
                                prefs.edit().putBoolean("minimap", it).apply()
                            }
                        }
                        item {
                            ToggleRow(
                                t(lang, "Вид под землёй", "Жер астындагы көрүнүш", "Underground view"),
                                t(lang, "Не обнаруживает блоки или руды", "Блокторду же кендерди аныктабайт", "Does not detect blocks or ores"),
                                underground
                            ) {
                                underground = it
                                prefs.edit().putBoolean("underground", it).apply()
                            }
                        }
                        item {
                            FloatingMarkerSettings(
                                lang = lang,
                                context = context,
                                prefs = prefs,
                                enabled = overlayMarkerEnabled,
                                onEnabledChange = onOverlayEnabledChange
                            )
                        }
                        item {
                            InfoCard(
                                t(lang, "Minecraft Bedrock", "Minecraft Bedrock", "Minecraft Bedrock"),
                                t(
                                    lang,
                                    "Совместимость и ограничения управления описаны во вкладке «Совместимость».",
                                    "Шайкештик жана башкаруу чектөөлөрү «Шайкештик» бөлүмүндө.",
                                    "Compatibility and control limitations are described in the Compatibility tab."
                                )
                            )
                        }
                        item {
                            InfoCard(
                                "NOVEX CLIENT",
                                t(lang, "Версия 0.9.0 • com.novex.client", "Версия 0.9.0 • com.novex.client", "Version 0.9.0 • com.novex.client")
                            )
                        }
                    }

                    7 -> FileManagerScreen(
                        lang = lang,
                        files = localFiles,
                        onPickFile = onPickFile,
                        onOpenFile = onOpenFile
                    )

                    8 -> SkinEditorScreen(
                        lang = lang,
                        skin = skin,
                        revision = skinRevision,
                        onPickSkin = onPickSkin,
                        onCreateBlank = {
                            skin = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
                            skinRevision++
                        },
                        onSaveSkin = onSaveSkin,
                        onSkinChanged = { skinRevision++ }
                    ) { color, x, y ->
                        skin?.setPixel(x, y, color)
                        skinRevision++
                    }

                    9 -> FeatureCenterScreen(
                        context = context,
                        lang = lang,
                        prefs = prefs,
                        onExportConfig = onExportConfig,
                        onImportConfig = onImportConfig,
                        onReloadConfig = onReloadConfig,
                        onResetConfig = onResetConfig
                    )
                }
            }
        }
    }
}

@Composable
private fun FileManagerScreen(
    lang: String,
    files: List<LocalFile>,
    onPickFile: () -> Unit,
    onOpenFile: (String) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            Text(t(lang, "ФАЙЛЫ УСТРОЙСТВА", "ТҮЗМӨКТӨГҮ ФАЙЛДАР", "DEVICE FILES"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(
                t(
                    lang,
                    "Добавляйте файлы через системный выбор Android. NOVEX открывает только выбранные вами документы.",
                    "Файлдарды Android тандоосу аркылуу кошуңуз. NOVEX сиз тандаган документтерди гана ачат.",
                    "Add files through Android's system picker. NOVEX only accesses documents you choose."
                ),
                color = Muted,
                fontSize = 12.sp
            )
        }
        item {
            Button(onClick = onPickFile, modifier = Modifier.fillMaxWidth()) {
                Text(t(lang, "Добавить файл", "Файл кошуу", "Add file"))
            }
        }
        if (files.isEmpty()) {
            item {
                InfoCard(
                    t(lang, "Файлы не выбраны", "Файлдар тандалган жок", "No files selected"),
                    t(lang, "Нажмите «Добавить файл», чтобы открыть документы устройства.", "Түзмөктөгү документтерди ачуу үчүн «Файл кошуу» баскычын басыңыз.", "Tap Add file to choose a document from your device.")
                )
            }
        }
        items(files, key = { it.uri }) { file ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Panel, RoundedCornerShape(13.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(file.name, fontWeight = FontWeight.SemiBold)
                    Text(file.type, color = Muted, fontSize = 11.sp)
                }
                TextButton(onClick = { onOpenFile(file.uri) }) {
                    Text(t(lang, "Открыть", "Ачуу", "Open"))
                }
            }
        }
    }
}

@Composable
private fun SkinEditorScreen(
    lang: String,
    skin: Bitmap?,
    revision: Int,
    onPickSkin: () -> Unit,
    onCreateBlank: () -> Unit,
    onSaveSkin: (Bitmap) -> Unit,
    onSkinChanged: () -> Unit,
    onPaintPixel: (Int, Int, Int) -> Unit
) {
    var selectedColor by remember { mutableStateOf(Color(0xFF9B75FF)) }
    val palette = listOf(
        Color.White,
        Color.Black,
        Color(0xFF9B75FF),
        Color(0xFFFF4F75),
        Color(0xFF26C781),
        Color(0xFF258BFF)
    )
    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            Text(t(lang, "РЕДАКТОР СКИНОВ", "СКИН РЕДАКТОРУ", "SKIN EDITOR"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text(
                t(
                    lang,
                    "Откройте PNG 64×64 или создайте пустой холст. Касайтесь или проводите по пикселям, затем сохраните PNG.",
                    "64×64 PNG файлын ачыңыз же бош холст түзүңүз. Пикселдерди басып же сүйрөп, PNG катары сактаңыз.",
                    "Open a 64×64 PNG or create a blank canvas. Tap or drag to paint pixels, then save as PNG."
                ),
                color = Muted,
                fontSize = 12.sp
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPickSkin, modifier = Modifier.weight(1f)) {
                    Text(t(lang, "Открыть PNG", "PNG ачуу", "Open PNG"))
                }
                OutlinedButton(onClick = onCreateBlank, modifier = Modifier.weight(1f)) {
                    Text(t(lang, "Новый", "Жаңы", "New"))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                palette.forEach { color ->
                    Box(
                        Modifier
                            .size(32.dp)
                            .background(color, RoundedCornerShape(7.dp))
                            .border(
                                width = if (selectedColor == color) 3.dp else 1.dp,
                                color = if (selectedColor == color) MaterialTheme.colorScheme.primary else Muted,
                                shape = RoundedCornerShape(7.dp)
                            )
                            .clickable { selectedColor = color }
                    )
                }
            }
            Text(
                t(lang, "Выбранный цвет", "Тандалган түс", "Selected color"),
                color = Muted,
                fontSize = 11.sp
            )
        }
        item {
            if (skin == null) {
                InfoCard(
                    t(lang, "Холст не открыт", "Холст ачылган жок", "No canvas open"),
                    t(lang, "Создайте новый холст или выберите PNG-файл скина.", "Жаңы холст түзүңүз же скиндин PNG файлын тандаңыз.", "Create a blank canvas or choose a skin PNG.")
                )
            } else {
                Canvas(
                    modifier = Modifier
                        .size(256.dp)
                        .background(Color(0xFF202638), RoundedCornerShape(8.dp))
                        .pointerInput(skin, selectedColor) {
                            val cellSize = size.width / 64f
                            fun paint(position: Offset) {
                                val x = (position.x / cellSize).toInt().coerceIn(0, 63)
                                val y = (position.y / cellSize).toInt().coerceIn(0, 63)
                                onPaintPixel(selectedColor.toArgb(), x, y)
                            }
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                paint(down.position)
                                var pointer = down
                                while (pointer.pressed) {
                                    val event = awaitPointerEvent()
                                    pointer = event.changes.first()
                                    if (pointer.pressed) {
                                        paint(pointer.position)
                                        pointer.consume()
                                    }
                                }
                            }
                        }
                ) {
                    val cellSize = size.width / 64f
                    for (y in 0 until 64) {
                        for (x in 0 until 64) {
                            drawRect(
                                color = Color(skin.getPixel(x, y)),
                                topLeft = Offset(x * cellSize, y * cellSize),
                                size = androidx.compose.ui.geometry.Size(cellSize, cellSize)
                            )
                        }
                    }
                }
            }
        }
        if (skin != null) {
            item {
                Button(
                    onClick = {
                        onSkinChanged()
                        onSaveSkin(skin)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t(lang, "Сохранить PNG", "PNG сактоо", "Save PNG"))
                }
            }
        }
    }
}

@Composable
private fun ResourcePacksScreen(
    lang: String,
    context: Context,
    packs: androidx.compose.runtime.snapshots.SnapshotStateList<ResourcePack>,
    prefs: android.content.SharedPreferences,
    onImportPack: () -> Unit
) {
    fun persist() = savePacks(prefs, packs)

    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            Text(
                t(lang, "МЕНЕДЖЕР РЕСУРС-ПАКОВ", "РЕСУРСТУК ТОПТОМ МЕНЕДЖЕРИ", "RESOURCE PACK MANAGER"),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
        item {
            InfoCard(
                t(lang, "Статус игры не подтверждён", "Оюндун абалы ырасталган эмес", "Game status is not verified"),
                t(
                    lang,
                    "Переключатели и приоритеты ниже сохраняют только очередь NOVEX. Android не предоставляет официального API, чтобы менять пакеты в активном мире или узнать, какой мир открыт.",
                    "Төмөнкү которгучтар жана артыкчылыктар NOVEX кезегин гана сактайт. Android активдүү дүйнөдөгү топтомдорду өзгөртүү же кайсы дүйнө ачылганын билүү үчүн расмий API бербейт.",
                    "Switches and priorities below only save the NOVEX queue. Android has no official API to change packs in an active world or identify the open world."
                )
            )
        }
        item {
            Button(onClick = onImportPack, modifier = Modifier.fillMaxWidth()) {
                Text(t(lang, "Импортировать .mcpack / .mcaddon / ZIP", "Импорттоо .mcpack / .mcaddon / ZIP", "Import .mcpack / .mcaddon / ZIP"))
            }
        }
        if (packs.isEmpty()) {
            item {
                InfoCard(
                    t(lang, "Пакетов пока нет", "Топтомдор жок", "No packs yet"),
                    t(
                        lang,
                        "Выберите архив ресурс-пака. NOVEX прочитает manifest.json и покажет имя, версию и значок, если они есть.",
                        "Ресурстук топтом архивин тандаңыз. NOVEX manifest.json файлынан атын, версиясын жана белгисин окуйт.",
                        "Choose a resource-pack archive. NOVEX reads manifest.json and shows its name, version, and icon when available."
                    )
                )
            }
        }
        items(packs.sortedBy { it.priority }, key = { it.id }) { pack ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Panel, RoundedCornerShape(13.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PackIcon(pack.iconBase64)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(pack.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${t(lang, "Версия", "Версия", "Version")}: ${pack.version}",
                            color = Muted,
                            fontSize = 11.sp
                        )
                    }
                    Switch(
                        checked = pack.enabled,
                        onCheckedChange = { enabled ->
                            val index = packs.indexOfFirst { it.id == pack.id }
                            if (index >= 0) {
                                packs[index] = pack.copy(enabled = enabled)
                                persist()
                            }
                        }
                    )
                }
                Text(
                    if (pack.enabled) {
                        t(lang, "В очереди NOVEX: включён", "NOVEX кезегинде: күйгүзүлгөн", "NOVEX queue: enabled")
                    } else {
                        t(lang, "В очереди NOVEX: выключен", "NOVEX кезегинде: өчүрүлгөн", "NOVEX queue: disabled")
                    },
                    color = if (pack.enabled) MaterialTheme.colorScheme.primary else Muted,
                    fontSize = 11.sp
                )
                Text(
                    t(
                        lang,
                        "В Minecraft: применение не проверено",
                        "Minecraftта: колдонулганы текшерилген эмес",
                        "In Minecraft: application not verified"
                    ),
                    color = Muted,
                    fontSize = 11.sp
                )
                Text(
                    "${t(lang, "Приоритет NOVEX", "NOVEX артыкчылыгы", "NOVEX priority")}: ${pack.priority + 1}",
                    color = Muted,
                    fontSize = 11.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        val sorted = packs.sortedBy { it.priority }.toMutableList()
                        val index = sorted.indexOfFirst { it.id == pack.id }
                        if (index > 0) {
                            val current = sorted[index]
                            sorted[index] = sorted[index - 1]
                            sorted[index - 1] = current
                            sorted.forEachIndexed { priority, item ->
                                val stateIndex = packs.indexOfFirst { it.id == item.id }
                                if (stateIndex >= 0) packs[stateIndex] = item.copy(priority = priority)
                            }
                            persist()
                        }
                    }) { Text(t(lang, "Выше", "Жогору", "Move up")) }
                    TextButton(onClick = {
                        val sorted = packs.sortedBy { it.priority }.toMutableList()
                        val index = sorted.indexOfFirst { it.id == pack.id }
                        if (index >= 0 && index < sorted.lastIndex) {
                            val current = sorted[index]
                            sorted[index] = sorted[index + 1]
                            sorted[index + 1] = current
                            sorted.forEachIndexed { priority, item ->
                                val stateIndex = packs.indexOfFirst { it.id == item.id }
                                if (stateIndex >= 0) packs[stateIndex] = item.copy(priority = priority)
                            }
                            persist()
                        }
                    }) { Text(t(lang, "Ниже", "Төмөн", "Move down")) }
                    TextButton(onClick = {
                        packs.removeAll { it.id == pack.id }
                        packs.sortedBy { it.priority }.forEachIndexed { priority, item ->
                            val stateIndex = packs.indexOfFirst { it.id == item.id }
                            if (stateIndex >= 0) packs[stateIndex] = item.copy(priority = priority)
                        }
                        persist()
                    }) { Text(t(lang, "Удалить", "Өчүрүү", "Remove")) }
                }
                OutlinedButton(
                    onClick = { sharePackWithMinecraft(context, Uri.parse(pack.uri), lang) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(t(lang, "Передать архив в Minecraft…", "Архивди Minecraftка берүү…", "Share archive with Minecraft…"))
                }
            }
        }
        item {
            InfoCard(
                t(lang, "Самый быстрый поддерживаемый порядок", "Колдоого алынган эң тез тартип", "Fastest supported workflow"),
                t(
                    lang,
                    "Подготовьте пакеты здесь, передайте нужный архив в Minecraft и примените его в настройках игры. Изменение набора обычно требует перезагрузки мира или повторного входа; сервер может принудительно задавать свои пакеты. NOVEX не может применить пакет в фоне.",
                    "Топтомдорду бул жерде даярдап, керектүү архивди Minecraftка өткөрүп, оюндун жөндөөлөрүндө колдонуңуз. Өзгөртүү дүйнөнү кайра жүктөөнү же кайра кирүүнү талап кылышы мүмкүн; сервер өз топтомдорун милдеттүү кыла алат. NOVEX топтомду фондо колдоно албайт.",
                    "Prepare packs here, share the chosen archive with Minecraft, then apply it in game settings. Changing the pack set usually requires a world reload or rejoin; a server may enforce its own packs. NOVEX cannot apply packs in the background."
                )
            )
        }
    }
}

@Composable
private fun PackIcon(iconBase64: String?) {
    val bitmap = remember(iconBase64) {
        try {
            val bytes = iconBase64?.let { Base64.decode(it, Base64.NO_WRAP) }
            bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
        } catch (_: IllegalArgumentException) {
            null
        }
    }
    if (bitmap == null) {
        Text("📦", modifier = Modifier.size(44.dp), fontSize = 28.sp)
    } else {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier.size(44.dp),
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
private fun CompatibilityScreen(
    lang: String,
    installedMinecraftVersion: String?,
    onRefreshMinecraft: () -> Unit,
    onLaunchMinecraft: () -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        item {
            Text(t(lang, "СОВМЕСТИМОСТЬ", "ШАЙКЕШТИК", "COMPATIBILITY"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
        item {
            InfoCard(
                t(lang, "Установленная версия Minecraft", "Орнотулган Minecraft версиясы", "Installed Minecraft version"),
                installedMinecraftVersion
                    ?: t(lang, "Minecraft Bedrock не обнаружен", "Minecraft Bedrock табылган жок", "Minecraft Bedrock was not detected")
            )
        }
        item {
            Text(
                t(
                    lang,
                    "Запрошенная цель: Bedrock 26.71. Эта версия не тестировалась на устройстве. NOVEX не управляет игровым процессом.",
                    "Суралган максат: Bedrock 26.71. Бул версия түзмөктө текшерилген эмес. NOVEX оюнду башкарбайт.",
                    "Requested target: Bedrock 26.71. This version has not been device-tested. NOVEX does not control gameplay."
                ),
                color = Muted,
                fontSize = 12.sp
            )
        }
        item {
            OutlinedButton(onClick = onRefreshMinecraft, modifier = Modifier.fillMaxWidth()) {
                Text(t(lang, "Проверить версию снова", "Версияны кайра текшерүү", "Check version again"))
            }
        }
        item {
            InfoCard(
                t(lang, "Off-hand Parity", "Off-hand Parity", "Off-hand Parity"),
                t(
                    lang,
                    "NOVEX не может проверить, включён ли эксперимент в текущем мире. Если игра предлагает Off-hand Parity, включите его в настройках экспериментов мира до входа. Затем используйте штатный инвентарь и сенсорное управление Minecraft для предметов, поддерживаемых игрой.",
                    "NOVEX учурдагы дүйнөдө эксперимент күйгүзүлгөнүн текшере албайт. Эгер оюн Off-hand Parity сунуштаса, дүйнөгө кирерден мурун анын эксперимент жөндөөлөрүнөн күйгүзүңүз. Андан соң оюн колдогон буюмдар үчүн Minecraftтын өз инвентарындагы жана сенсордук башкаруусун колдонуңуз.",
                    "NOVEX cannot check whether the experiment is enabled in the current world. If the game offers Off-hand Parity, enable it in that world's experiment settings before joining. Then use Minecraft's own inventory and touch controls for supported items."
                )
            )
        }
        item {
            InfoCard(
                t(lang, "Почему нет кнопки OFF-HAND", "Эмне үчүн OFF-HAND баскычы жок", "Why there is no OFF-HAND button"),
                t(
                    lang,
                    "Android не предоставляет Bedrock API для отправки игрового касания или обмена рукой. Поэтому NOVEX не показывает неработающий оверлей и не утверждает, что предмет был перемещён.",
                    "Android Bedrock үчүн оюнга тийүүнү жөнөтүүчү же колду алмаштыруучу API бербейт. Ошондуктан NOVEX иштебеген калкыма баскычты көрсөтпөйт жана буюм алмашты деп билдирбейт.",
                    "Android exposes no Bedrock API for sending game touches or swapping hands. NOVEX therefore does not show a nonfunctional overlay button or claim that an item was moved."
                )
            )
        }
        item {
            InfoCard(
                t(lang, "Обнаружение мира", "Дүйнөнү аныктоо", "World detection"),
                t(
                    lang,
                    "Приложение может проверить установленную версию Minecraft, но не может узнать, подключены ли вы к миру/серверу или какие экспериментальные параметры там включены.",
                    "Колдонмо орнотулган Minecraft версиясын текшере алат, бирок дүйнөгө/серверге туташканыңызды же эксперимент параметрлерин биле албайт.",
                    "The app can check the installed Minecraft version, but cannot tell whether you are in a world/server or which experiments are enabled there."
                )
            )
        }
        item {
            Button(
                onClick = onLaunchMinecraft,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(t(lang, "Открыть Minecraft", "Minecraftты ачуу", "Open Minecraft"))
            }
        }
    }
}

@Composable
private fun LauncherHero(
    lang: String,
    installedMinecraftVersion: String?,
    onLaunchMinecraft: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPacks: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF21193A), Panel)),
                RoundedCornerShape(22.dp)
            )
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.ic_novex_bolt),
            contentDescription = "NOVEX CLIENT",
            modifier = Modifier
                .size(88.dp)
                .background(
                    Brush.linearGradient(listOf(Color(0xFF8055E8), Color(0xFF3B72D9))),
                    RoundedCornerShape(24.dp)
                )
                .padding(12.dp),
            contentScale = ContentScale.Fit
        )
        Spacer(Modifier.height(14.dp))
        Text("NOVEX CLIENT", fontSize = 25.sp, fontWeight = FontWeight.Black)
        Text(
            t(lang, "ЛАУНЧЕР BEDROCK", "BEDROCK ЛАУНЧЕРИ", "BEDROCK LAUNCHER"),
            color = MaterialTheme.colorScheme.primary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Text(
            installedMinecraftVersion?.let {
                "${t(lang, "Minecraft найден", "Minecraft табылды", "Minecraft detected")} • $it"
            } ?: t(
                lang,
                "Minecraft Bedrock не обнаружен на этом устройстве",
                "Бул түзмөктө Minecraft Bedrock табылган жок",
                "Minecraft Bedrock was not detected on this device"
            ),
            color = Muted,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = onLaunchMinecraft,
            enabled = installedMinecraftVersion != null,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(15.dp)
        ) {
            Text(
                t(lang, "ЗАПУСТИТЬ MINECRAFT", "MINECRAFTТЫ ИШКЕ КИРГИЗҮҮ", "LAUNCH MINECRAFT"),
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenPacks,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(13.dp)
            ) {
                Text(t(lang, "Ресурс-паки", "Ресурстук топтомдор", "Resource packs"), fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(13.dp)
            ) {
                Text(t(lang, "Настройки", "Жөндөөлөр", "Settings"), fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            t(
                lang,
                "NOVEX открывает Minecraft как отдельное приложение. Встроенное управление игрой Android не предоставляет.",
                "NOVEX Minecraftты өзүнчө колдонмо катары ачат. Android оюнду ичинен башкарууга уруксат бербейт.",
                "NOVEX opens Minecraft as a separate app. Android does not provide in-game control to this launcher."
            ),
            color = Muted,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun FloatingMarkerSettings(
    lang: String,
    context: Context,
    prefs: android.content.SharedPreferences,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit
) {
    var coordinates by remember {
        mutableStateOf(prefs.getString(MarkerOverlayService.PREF_COORDINATES, "") ?: "")
    }
    var markerSize by remember {
        mutableFloatStateOf(prefs.getFloat(MarkerOverlayService.PREF_SIZE, 1f))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(13.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            t(lang, "Плавающая метка", "Калкыма белги", "Floating marker"),
            fontWeight = FontWeight.SemiBold
        )
        Text(
            t(
                lang,
                "Показывает введённые координаты поверх Minecraft. Метка не считывает позицию игрока и её нужно обновлять вручную.",
                "Киргизилген координаталарды Minecraft үстүндө көрсөтөт. Белги оюнчунун ордун окубайт, координаталарды кол менен жаңыртуу керек.",
                "Shows entered coordinates over Minecraft. It does not read player position; update the coordinates manually."
            ),
            color = Muted,
            fontSize = 11.sp
        )
        OutlinedTextField(
            value = coordinates,
            onValueChange = { coordinates = it },
            label = { Text(t(lang, "Координаты X, Y, Z", "X, Y, Z координаталары", "Coordinates X, Y, Z")) },
            placeholder = { Text("130, 63, -1326") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            enabled = isValidCoordinateTriplet(coordinates),
            onClick = {
                val normalized = coordinates.split(",").map { it.trim().toInt().toString() }
                    .joinToString(", ")
                coordinates = normalized
                prefs.edit().putString(MarkerOverlayService.PREF_COORDINATES, normalized).apply()
                if (enabled) startMarkerOverlayService(context)
                toast(context, t(lang, "Координаты сохранены вручную", "Координаталар кол менен сакталды", "Coordinates saved manually"))
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(t(lang, "Сохранить координаты", "Координаталарды сактоо", "Save coordinates"))
        }
        Text(
            "${t(lang, "Размер кнопки меню", "Меню баскычынын өлчөмү", "Menu button size")}: ${"%.1f".format(markerSize)}×",
            color = Muted,
            fontSize = 12.sp
        )
        Slider(
            value = markerSize,
            onValueChange = {
                markerSize = it
                prefs.edit().putFloat(MarkerOverlayService.PREF_SIZE, it).apply()
                if (enabled) startMarkerOverlayService(context)
            },
            valueRange = 0.8f..1.5f
        )
        ToggleRow(
            title = t(lang, "Плавающее меню N поверх Minecraft", "Minecraft үстүндөгү калкыма N менюсу", "Floating N menu over Minecraft"),
            detail = t(
                lang,
                "Нужно разрешение Android на отображение поверх приложений",
                "Колдонмолордун үстүндө көрсөтүү үчүн Android уруксаты керек",
                "Android display-over-apps permission required"
            ),
            checked = enabled,
            onChange = onEnabledChange
        )
        Text(
            t(
                lang,
                "Перетаскивайте круглую кнопку N. Меню не считывает игровой мир и не меняет настройки Minecraft.",
                "Тегерек N баскычын сүйрөңүз. Меню оюн дүйнөсүн окубайт жана Minecraft жөндөөлөрүн өзгөртпөйт.",
                "Drag the N button to move it. The menu does not read the game world or change Minecraft settings."
            ),
            color = Muted,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(13.dp))
            .padding(13.dp)
    ) {
        Text(title, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(body, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun ToggleRow(
    title: String,
    detail: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(13.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, color = Muted, fontSize = 11.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

internal fun t(lang: String, ru: String, ky: String, en: String): String = when (lang) {
    "ky" -> ky
    "en" -> en
    else -> ru
}

private fun isValidCoordinateTriplet(value: String?): Boolean {
    val parts = value?.split(",")?.map { it.trim() } ?: return false
    return parts.size == 3 && parts.all { it.toIntOrNull() != null }
}

private fun startMarkerOverlayService(context: Context) {
    val intent = Intent(context, MarkerOverlayService::class.java)
        .setAction(MarkerOverlayService.ACTION_REFRESH)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
    } else {
        context.startService(intent)
    }
}

private fun inspectPackArchive(context: Context, uri: Uri, lang: String): List<ResourcePack> {
    val input = context.contentResolver.openInputStream(uri)
        ?: throw IOException("Cannot open selected archive")
    val manifests = linkedMapOf<String, ByteArray>()
    val icons = mutableMapOf<String, ByteArray>()
    input.use { stream ->
        ZipInputStream(stream).use { zip ->
            var entryCount = 0
            while (true) {
                val entry = zip.nextEntry ?: break
                entryCount++
                if (entryCount > 2_000) throw IOException("Archive has too many entries")
                val path = entry.name.trimStart('/')
                if (!entry.isDirectory && path.substringAfterLast('/') == "manifest.json") {
                    readEntryLimited(zip, 1024 * 1024)?.let { manifests[path] = it }
                } else if (!entry.isDirectory && path.substringAfterLast('/') == "pack_icon.png") {
                    readEntryLimited(zip, 32 * 1024)?.let { icons[path.substringBeforeLast('/', "")] = it }
                }
                zip.closeEntry()
            }
        }
    }
    return manifests.mapNotNull { (manifestPath, bytes) ->
        val root = JSONObject(String(bytes, Charsets.UTF_8))
        val header = root.optJSONObject("header") ?: return@mapNotNull null
        val folder = manifestPath.substringBeforeLast('/', "")
        val versionArray = header.optJSONArray("version")
        val version = if (versionArray == null) {
            "—"
        } else {
            (0 until versionArray.length()).joinToString(".") { versionArray.optString(it, "?") }
        }
        val name = header.optString("name").takeIf { it.isNotBlank() }
            ?: folder.substringAfterLast('/').ifBlank {
                t(lang, "Ресурс-пак", "Ресурстук топтом", "Resource pack")
            }
        val uuid = header.optString("uuid").ifBlank { manifestPath }
        val icon = icons[folder]?.takeIf { it.isNotEmpty() }
        val iconBase64 = icon?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
        ResourcePack(
            id = "${uri}::$uuid::$manifestPath",
            uri = uri.toString(),
            name = name,
            version = version,
            iconBase64 = iconBase64,
            enabled = false,
            priority = 0
        )
    }
}

private fun readEntryLimited(zip: ZipInputStream, limit: Int): ByteArray? {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (true) {
        val count = zip.read(buffer)
        if (count < 0) return output.toByteArray()
        if (output.size() + count > limit) return null
        output.write(buffer, 0, count)
    }
}

private fun loadPacks(prefs: android.content.SharedPreferences): List<ResourcePack> {
    return try {
        val array = JSONArray(prefs.getString(PACKS_KEY, "[]"))
        (0 until array.length()).mapNotNull { index ->
            val obj = array.optJSONObject(index) ?: return@mapNotNull null
            ResourcePack(
                id = obj.optString("id"),
                uri = obj.optString("uri"),
                name = obj.optString("name"),
                version = obj.optString("version", "—"),
                iconBase64 = obj.optString("icon").takeIf { it.isNotBlank() },
                enabled = obj.optBoolean("enabled", false),
                priority = obj.optInt("priority", index)
            ).takeIf { it.id.isNotBlank() && it.uri.isNotBlank() }
        }.sortedBy { it.priority }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun savePacks(
    prefs: android.content.SharedPreferences,
    packs: List<ResourcePack>
) {
    val array = JSONArray()
    packs.forEach { pack ->
        array.put(
            JSONObject()
                .put("id", pack.id)
                .put("uri", pack.uri)
                .put("name", pack.name)
                .put("version", pack.version)
                .put("icon", pack.iconBase64 ?: "")
                .put("enabled", pack.enabled)
                .put("priority", pack.priority)
        )
    }
    prefs.edit().putString(PACKS_KEY, array.toString()).apply()
}

private fun loadLocalFiles(prefs: android.content.SharedPreferences): List<LocalFile> = try {
    val array = JSONArray(prefs.getString("local_files", "[]"))
    (0 until array.length()).mapNotNull { index ->
        val obj = array.optJSONObject(index) ?: return@mapNotNull null
        LocalFile(
            name = obj.optString("name"),
            uri = obj.optString("uri"),
            type = obj.optString("type", "application/octet-stream")
        ).takeIf { it.uri.isNotBlank() }
    }
} catch (_: Exception) {
    emptyList()
}

private fun saveLocalFiles(
    prefs: android.content.SharedPreferences,
    files: List<LocalFile>
) {
    val array = JSONArray()
    files.forEach { file ->
        array.put(
            JSONObject()
                .put("name", file.name)
                .put("uri", file.uri)
                .put("type", file.type)
        )
    }
    prefs.edit().putString("local_files", array.toString()).apply()
}

private fun loadHotkeys(prefs: android.content.SharedPreferences): List<Hotkey> = try {
    val array = JSONArray(prefs.getString("hotkeys", "[]"))
    (0 until array.length()).mapNotNull { index ->
        val obj = array.optJSONObject(index) ?: return@mapNotNull null
        Hotkey(obj.optString("title"), obj.optString("command"))
    }
} catch (_: Exception) {
    emptyList()
}

private fun saveHotkeys(
    prefs: android.content.SharedPreferences,
    values: List<Hotkey>
) {
    val array = JSONArray()
    values.forEach { array.put(JSONObject().put("title", it.title).put("command", it.command)) }
    prefs.edit().putString("hotkeys", array.toString()).apply()
}

private fun loadWaypoints(prefs: android.content.SharedPreferences): List<Waypoint> = try {
    val array = JSONArray(prefs.getString("waypoints", "[]"))
    (0 until array.length()).mapNotNull { index ->
        val obj = array.optJSONObject(index) ?: return@mapNotNull null
        Waypoint(obj.optString("title"), obj.optString("coords"))
    }
} catch (_: Exception) {
    emptyList()
}

private fun saveWaypoints(
    prefs: android.content.SharedPreferences,
    values: List<Waypoint>
) {
    val array = JSONArray()
    values.forEach { array.put(JSONObject().put("title", it.title).put("coords", it.coords)) }
    prefs.edit().putString("waypoints", array.toString()).apply()
}

private fun sharePackWithMinecraft(context: Context, uri: Uri, lang: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "application/zip"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("Minecraft resource pack", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(
            Intent.createChooser(
                send,
                t(lang, "Выберите Minecraft, если он доступен", "Эгер бар болсо, Minecraftты тандаңыз", "Choose Minecraft if available")
            )
        )
        toast(
            context,
            t(
                lang,
                "Выберите Minecraft. NOVEX не может проверить результат импорта.",
                "Minecraftты тандаңыз. NOVEX импорттун жыйынтыгын текшере албайт.",
                "Choose Minecraft. NOVEX cannot verify the import result."
            )
        )
    } catch (_: android.content.ActivityNotFoundException) {
        toast(
            context,
            t(lang, "Нет приложения для передачи архива", "Архивди өткөрө турган колдонмо жок", "No app can receive the archive")
        )
    }
}

private fun launchMinecraft(context: Context, lang: String) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(MINECRAFT_PACKAGE)
    if (launchIntent == null) {
        toast(
            context,
            t(lang, "Minecraft Bedrock не установлен", "Minecraft Bedrock орнотулган эмес", "Minecraft Bedrock is not installed")
        )
    } else {
        context.startActivity(launchIntent)
    }
}

private fun copyText(context: Context, value: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("NOVEX command", value))
}

private fun toast(context: Context, value: String) {
    Toast.makeText(context, value, Toast.LENGTH_SHORT).show()
}
