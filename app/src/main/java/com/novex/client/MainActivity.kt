package com.novex.client

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

private val Bg = Color(0xFF0B0E16)
private val Panel = Color(0xFF171D2B)
private val Accent = Color(0xFF9B75FF)
private val Muted = Color(0xFFAAB3C5)

class MainActivity : ComponentActivity() {
    private var importedPackName by mutableStateOf<String?>(null)
    private val packPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            importedPackName = uri.lastPathSegment?.substringAfterLast('/') ?: "Resource pack"
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NovexApp(this, importedPackName) { packPicker.launch(arrayOf("*/*")) } }
    }
}

private data class Hotkey(val title: String, val command: String)
private data class Waypoint(val title: String, val coords: String)

@Composable
private fun NovexApp(context: Context, importedPackName: String?, onImportPack: () -> Unit) {
    val prefs = remember { context.getSharedPreferences("novex_settings", Context.MODE_PRIVATE) }
    var lang by remember { mutableStateOf(prefs.getString("lang", "ru") ?: "ru") }
    var tab by remember { mutableIntStateOf(0) }
    var itemName by remember { mutableStateOf("") }
    var rawPrices by remember { mutableStateOf("") }
    var adjustment by remember { mutableStateOf(0) }
    var autoSellConfirm by remember { mutableStateOf(true) }
    var commandTitle by remember { mutableStateOf("") }
    var commandText by remember { mutableStateOf("") }
    var waypointTitle by remember { mutableStateOf("") }
    var waypointCoords by remember { mutableStateOf("") }
    var fastDrop by remember { mutableStateOf(prefs.getBoolean("fast_drop", false)) }
    var fastDropDelay by remember { mutableFloatStateOf(prefs.getFloat("drop_delay", 0.5f)) }
    var performance by remember { mutableStateOf(prefs.getString("performance", "Balanced") ?: "Balanced") }
    var eventHud by remember { mutableStateOf(false) }
    var minimap by remember { mutableStateOf(false) }
    var underground by remember { mutableStateOf(false) }
    val hotkeys = remember { mutableStateListOf<Hotkey>().apply { addAll(loadHotkeys(prefs)) } }
    val waypoints = remember { mutableStateListOf<Waypoint>().apply { addAll(loadWaypoints(prefs)) } }
    val median = remember(rawPrices) {
        rawPrices.split(",", ";", " ", "\n").mapNotNull { it.trim().toLongOrNull() }.filter { it > 0 }.sorted()
    }.let { values ->
        when {
            values.isEmpty() -> null
            values.size % 2 == 1 -> values[values.size / 2]
            else -> (values[values.size / 2 - 1] + values[values.size / 2]) / 2
        }
    }
    val recommended = median?.let { (it * (100 + adjustment) / 100).coerceAtLeast(1) }
    val tr = when(lang) {
        "ky" -> listOf("Башкы бет", "Аукцион", "Баскычтар", "Белгилер", "Жөндөөлөр", "Жыйнак", "Бааларды үтүр менен киргизиңиз", "Орточо баа", "Сатуу буйругун көчүрүү", "Сактоо", "Аты", "Координаталар", "Тил")
        "en" -> listOf("Home", "Auction", "Hotkeys", "Markers", "Settings", "Modules", "Enter prices separated by commas", "Average price", "Copy sell command", "Save", "Name", "Coordinates", "Language")
        else -> listOf("Главная", "Аукцион", "Кнопки команд", "Метки", "Настройки", "Модули", "Введи цены через запятую", "Средняя цена", "Скопировать команду продажи", "Сохранить", "Название", "Координаты", "Язык")
    }
    MaterialTheme(colorScheme = darkColorScheme(background=Bg, surface=Panel, primary=Accent, onBackground=Color.White, onSurface=Color.White)) {
        Scaffold(containerColor=Bg) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(15.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("N", fontSize=34.sp, fontWeight=FontWeight.Black,
                        modifier=Modifier.background(Brush.verticalGradient(listOf(Color.Red, Accent, Color(0xFF258BFF))), RoundedCornerShape(10.dp)).padding(horizontal=12.dp, vertical=1.dp))
                    Spacer(Modifier.width(10.dp))
                    Column { Text("NOVEX CLIENT", fontSize=23.sp, fontWeight=FontWeight.Black); Text("BEDROCK COMPANION • ANDROID", color=Muted, fontSize=10.sp) }
                }
                Spacer(Modifier.height(14.dp))
                val labels = listOf(tr[0],tr[1],tr[2],tr[3],tr[4])
                Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) {
                    labels.forEachIndexed { i, s -> FilterChip(selected=tab==i, onClick={tab=i}, label={Text(s,fontSize=10.sp)}) }
                }
                Spacer(Modifier.height(10.dp))
                when(tab) {
                    0 -> LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                        item { InfoCard("NOVEX CLIENT 0.2.0", "Обновлённый компаньон Minecraft Bedrock. Игровая интеграция не подключена.") }
                        item { InfoCard("Что уже работает", "Расчёт медианной цены из введённых объявлений, создание команд, копирование хоткеев, локальное сохранение меток и настроек.") }
                        item { InfoCard("Что пока недоступно", "Приложение не читает предмет в руке, аукцион, координаты и блоки мира автоматически и не отправляет команды в игровой процесс.") }
                    }
                    1 -> LazyColumn(verticalArrangement=Arrangement.spacedBy(9.dp)) {
                        item { Text("AUCTION ASSISTANT", color=Accent, fontWeight=FontWeight.Bold) }
                        item { OutlinedTextField(itemName,{itemName=it},label={Text("Название предмета")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(rawPrices,{rawPrices=it},label={Text(tr[6])}, supportingText={Text("Например: 320000, 350000, 380000")}, modifier=Modifier.fillMaxWidth(), keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number)) }
                        item { Text("${tr[7]}: ${median?.toString() ?: "—"}", fontWeight=FontWeight.Bold) }
                        item { Text("Корректировка цены: ${adjustment}%", color=Muted) }
                        item { Slider(value=adjustment.toFloat(),onValueChange={adjustment=it.toInt()},valueRange=(-30f)..30f,steps=11) }
                        item { Text("Рекомендуемая цена: ${recommended?.toString() ?: "—"}", color=Accent, fontSize=20.sp, fontWeight=FontWeight.Bold) }
                        item { Row(verticalAlignment=Alignment.CenterVertically) { Checkbox(autoSellConfirm,{autoSellConfirm=it}); Text("Требовать подтверждение перед продажей") } }
                        item {
                            Button(enabled=recommended!=null && itemName.isNotBlank(), onClick={
                                val cmd="/ah sell ${recommended}"
                                copyText(context,cmd)
                            }, modifier=Modifier.fillMaxWidth()) { Text(tr[8]) }
                            Text("Команда копируется в буфер обмена. Цены вводятся вручную; серверный аукцион не подключён.",color=Muted,fontSize=11.sp)
                        }
                        item { OutlinedButton(onClick={rawPrices="";itemName=""},modifier=Modifier.fillMaxWidth()) { Text("Очистить") } }
                    }
                    2 -> LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        item { Text("COMMAND HOTKEYS",color=Accent,fontWeight=FontWeight.Bold) }
                        item { OutlinedTextField(commandTitle,{commandTitle=it},label={Text("Название кнопки")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(commandText,{commandText=it},label={Text("Команда, например /home")},modifier=Modifier.fillMaxWidth()) }
                        item { Button(onClick={
                            if(commandTitle.isNotBlank() && commandText.trim().startsWith("/")) {
                                hotkeys.add(Hotkey(commandTitle.trim(),commandText.trim())); saveHotkeys(prefs,hotkeys)
                                commandTitle="";commandText=""
                            } else toast(context,"Укажи название и команду, начинающуюся с /")
                        },modifier=Modifier.fillMaxWidth()) { Text("Добавить кнопку") } }
                        items(hotkeys) { h -> Row(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(12.dp)).padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(h.title,fontWeight=FontWeight.SemiBold);Text(h.command,color=Muted,fontSize=11.sp) }
                            Button(onClick={copyText(context,h.command)}) { Text("Копировать") }
                            TextButton(onClick={hotkeys.remove(h);saveHotkeys(prefs,hotkeys)}) { Text("×") }
                        } }
                        item { Text("Кнопка копирует команду. Отправка прямо в Minecraft требует интеграции с игрой.",color=Muted,fontSize=11.sp) }
                    }
                    3 -> LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                        item { Text("MAP MARKERS",color=Accent,fontWeight=FontWeight.Bold) }
                        item { OutlinedTextField(waypointTitle,{waypointTitle=it},label={Text(tr[10])},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(waypointCoords,{waypointCoords=it},label={Text("${tr[11]}: X, Y, Z")},modifier=Modifier.fillMaxWidth()) }
                        item { Button(onClick={
                            val parts=waypointCoords.split(",").map{it.trim()}
                            if(waypointTitle.isNotBlank() && parts.size==3 && parts.all{it.toDoubleOrNull()!=null}) {
                                waypoints.add(Waypoint(waypointTitle.trim(),parts.joinToString(", ")));saveWaypoints(prefs,waypoints)
                                waypointTitle="";waypointCoords=""
                            } else toast(context,"Введи координаты в формате X, Y, Z")
                        },modifier=Modifier.fillMaxWidth()) { Text(tr[9]) } }
                        items(waypoints) { w -> Row(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(12.dp)).padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text(w.title,fontWeight=FontWeight.Bold);Text(w.coords,color=Muted,fontSize=12.sp) }
                            TextButton(onClick={waypoints.remove(w);saveWaypoints(prefs,waypoints)}) { Text("Удалить") }
                        } }
                        item { InfoCard("Отображение в мире", "Метки сохраняются в приложении. Показать их поверх игрового мира без поддержки Minecraft API приложение пока не может.") }
                    }
                    4 -> LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        item { Text("SETTINGS",color=Accent,fontWeight=FontWeight.Bold) }
                        item { Text(tr[12],color=Muted) }
                        item { Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                            listOf("ru" to "Русский","ky" to "Кыргызча","en" to "English").forEach { (code,name) ->
                                FilterChip(selected=lang==code,onClick={lang=code;prefs.edit().putString("lang",code).apply()},label={Text(name,fontSize=10.sp)})
                            }
                        } }
                        item { ToggleRow("Fast Drop", "Только настройка-компаньон; не меняет обработку касания Minecraft",fastDrop) { fastDrop=it;prefs.edit().putBoolean("fast_drop",it).apply() } }
                        item { Text("Drop delay: ${"%.1f".format(fastDropDelay)} sec",color=Muted) }
                        item { Slider(value=fastDropDelay,onValueChange={fastDropDelay=it;prefs.edit().putFloat("drop_delay",it).apply()},valueRange=.2f..1.5f) }
                        item { Text("Performance mode",color=Muted) }
                        item { Row(horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                            listOf("Performance","Balanced","Battery Saver").forEach { m -> FilterChip(selected=performance==m,onClick={performance=m;prefs.edit().putString("performance",m).apply()},label={Text(m,fontSize=10.sp)}) }
                        } }
                        item { ToggleRow("Event HUD","Требует расписание/источник данных сервера",eventHud){eventHud=it} }
                        item { ToggleRow("Advanced Minimap","Макет настроек; карта мира не считывается",minimap){minimap=it} }
                        item { ToggleRow("Underground View","Требует данные блоков и чанков от интеграции",underground){underground=it} }
                        item { Text("Resource packs",color=Accent,fontWeight=FontWeight.Bold) }
                        item { Text(importedPackName ?: "Файл не выбран",color=Muted) }
                        item { Button(onClick=onImportPack) { Text("Выбрать ресурс-пак") } }
                        item { InfoCard("NOVEX CLIENT", "Версия 0.2.0 • com.novex.client") }
                    }
                }
            }
        }
    }
}

private fun loadHotkeys(prefs: android.content.SharedPreferences): List<Hotkey> = runCatching {
    val arr=JSONArray(prefs.getString("hotkeys","[]"))
    (0 until arr.length()).map { val o=arr.getJSONObject(it); Hotkey(o.getString("title"),o.getString("command")) }
}.getOrDefault(emptyList())
private fun saveHotkeys(prefs: android.content.SharedPreferences, values: List<Hotkey>) {
    val arr=JSONArray(); values.forEach { arr.put(JSONObject().put("title",it.title).put("command",it.command)) }
    prefs.edit().putString("hotkeys",arr.toString()).apply()
}
private fun loadWaypoints(prefs: android.content.SharedPreferences): List<Waypoint> = runCatching {
    val arr=JSONArray(prefs.getString("waypoints","[]"))
    (0 until arr.length()).map { val o=arr.getJSONObject(it); Waypoint(o.getString("title"),o.getString("coords")) }
}.getOrDefault(emptyList())
private fun saveWaypoints(prefs: android.content.SharedPreferences, values: List<Waypoint>) {
    val arr=JSONArray(); values.forEach { arr.put(JSONObject().put("title",it.title).put("coords",it.coords)) }
    prefs.edit().putString("waypoints",arr.toString()).apply()
}
@Composable private fun InfoCard(title:String,body:String) {
    Column(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(13.dp)).padding(13.dp)) {
        Text(title,fontWeight=FontWeight.Bold);Spacer(Modifier.height(4.dp));Text(body,color=Muted,fontSize=12.sp)
    }
}
@Composable private fun ToggleRow(title:String,detail:String,checked:Boolean,onChange:(Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(13.dp)).padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title,fontWeight=FontWeight.SemiBold);Text(detail,color=Muted,fontSize=11.sp) }
        Switch(checked=checked,onCheckedChange=onChange)
    }
}
private fun copyText(context:Context,value:String) {
    val clipboard=context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("NOVEX command",value))
    toast(context,"Команда скопирована")
}
private fun toast(context:Context,value:String) = Toast.makeText(context,value,Toast.LENGTH_SHORT).show()
