package uz.yoshlar.sales
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import androidx.compose.ui.res.painterResource

private val io = CoroutineScope(Dispatchers.IO.limitedParallelism(1))

class MainActivity : ComponentActivity() {
 override fun onCreate(b: Bundle?) { super.onCreate(b); setContent {
  MaterialTheme(lightColorScheme(primary = Color(0xFF8A6A2F), secondaryContainer = Color(0xFFEBDDBD), background = Color.White, surface = Color.White)) {
   Surface(Modifier.fillMaxSize()) { App() } } } }

 @Composable fun App() {
  val dao = remember { Db.get(this).leads() }
  val leads by dao.all().collectAsState(emptyList())
  val p = remember { getSharedPreferences("p", 0) }
  var uz by remember { mutableStateOf(p.getBoolean("uz", false)) }
  fun t(ru: String, u: String) = if (uz) u else ru
  var page by remember { mutableStateOf("home") }
  var editing by remember { mutableStateOf<Lead?>(null) }
  var query by remember { mutableStateOf("") }
  var filter by remember { mutableStateOf("") }
  var msg by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  val scope = rememberCoroutineScope()
  val interests = listOf("yes" to t("Интересуется","Qiziqmoqda"), "buyer" to t("Потенциальный покупатель","Bo‘lajak xaridor"),
   "info" to t("Нужна информация","Ma’lumot kerak"), "no" to t("Не интересует","Qiziqmaydi"), "later" to t("Связаться позже","Keyinroq bog‘lanish"))
  val labels = listOf(t("Ф.И.О.","F.I.Sh."), t("Телефон","Telefon"), t("Возраст","Yoshi"), t("Район проживания","Yashash hududi"),
   t("Планировка","Reja turi"), t("Комнат","Xonalar soni"), t("Бюджет","Byudjet"), t("Этаж","Qavat"), t("Род занятий","Kasbi"),
   t("Комментарий","Izoh"), t("Консультант","Sotuv yordamchisi"), t("Дата контакта","Aloqa sanasi"), t("Интерес","Qiziqish"))
  fun new() { val d = JSONObject().put("assistant", p.getString("me", "")).put("date", SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
   editing = Lead(UUID.randomUUID().toString(), d.toString(), 0); page = "form" }
  @Composable fun Big(text: String, on: Boolean = true, f: () -> Unit) = Button(f, Modifier.fillMaxWidth().heightIn(min = 56.dp), enabled = on) { Text(text) }
  @Composable fun Field(label: String, v: String, f: (String) -> Unit) = OutlinedTextField(v, f, Modifier.fillMaxWidth(), label = { Text(label) })
  @Composable fun Pref(key: String, label: String) { var v by remember { mutableStateOf(p.getString(key, "")!!) }
   Field(label, v) { v = it; p.edit().putString(key, it).apply() } }
  BackHandler(page != "home") { page = "home" }

  LazyColumn(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
         item { Image(painterResource(R.drawable.logo), "Yoshlar Shahri", Modifier.fillMaxWidth().height(120.dp)) }
   item { Text("Yoshlar Shahri", style = MaterialTheme.typography.headlineLarge, fontFamily = FontFamily.Serif, color = Color(0xFF8A6A2F)) }
   if (page != "home") item { TextButton({ page = "home" }) { Text(t("Назад","Orqaga")) } }
   when (page) {
    "home" -> {
     item { TextButton({ uz = !uz; p.edit().putBoolean("uz", uz).apply() }) { Text(if (uz) "Русский" else "O‘zbekcha") } }
     item { Big(t("О проекте","Loyiha haqida")) { page = "about" } }
     item { Big(t("Планировки квартир","Xonadon rejalari")) { page = "plans" } }
     item { Big(t("Регистрация клиента","Mijozni ro‘yxatga olish")) { new() } }
     item { Big(t("Мои клиенты","Mijozlarim") + " (${leads.size})") { page = "list" } }
     item { Big(t("Отчёт","Hisobot")) { page = "stats" } }
     item { Big(t("Экспорт и синхронизация","Eksport va sinxronlash")) { msg = ""; page = "export" } }
    }
    "about" -> item { Pref("about", t("Информация о проекте (редактируется)","Loyiha haqida ma’lumot (tahrirlanadi)")) }
    "plans" -> {
     val files = assets.list("plans")!!.filter { it.substringAfterLast('.').lowercase() in listOf("jpg","jpeg","png","webp") }
     if (files.isEmpty()) item { Text(t("Планировки ещё не добавлены","Rejalar hali qo‘shilmagan")) }
     items(files) { n -> Big(n.substringBeforeLast('.')) { page = "plan:$n" } }
    }
    "list" -> {
     item { Field(t("Поиск по имени или телефону","Ism yoki telefon bo‘yicha qidirish"), query) { query = it } }
     item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      (listOf("" to t("Все","Barchasi"), "new" to t("Не отправлены","Yuborilmagan")) + interests).forEach { (k, v) -> FilterChip(filter == k, { filter = k }, { Text(v) }) } } }
     items(leads.filter { (it.get("name") + " " + it.get("phone")).contains(query, true) && (filter == "" || (if (filter == "new") !it.synced else it.get("interest") == filter)) }, { it.id }) { l ->
      OutlinedCard({ editing = l; page = "form" }, Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp)) {
       Text(l.get("name").ifBlank { t("Без имени","Ismsiz") }, style = MaterialTheme.typography.titleMedium); Text(l.get("phone"))
       if (!l.synced) Text(t("Не отправлено","Yuborilmagan"), color = MaterialTheme.colorScheme.primary) } } }
    }
    "form" -> editing?.let { l ->
     fun set(k: String, v: String) { val n = l.copy(data = JSONObject(l.data).put(k, v).toString(), updated = System.currentTimeMillis(), synced = false)
      editing = n; io.launch { dao.put(n) }; if (k == "assistant") p.edit().putString("me", v).apply() }
     item { Text(t("Сохраняется автоматически. Все поля необязательны.","Avtomatik saqlanadi. Barcha maydonlar ixtiyoriy.")) }
     item { Column { interests.forEach { (k, v) -> FilterChip(l.get("interest") == k, { set("interest", k) }, { Text(v) }) } } }
     items(keys.size - 1) { i -> Field(labels[i], l.get(keys[i])) { set(keys[i], it) } }
     item { Big(t("Готово","Tayyor")) { page = "list" } }
     item { var sure by remember(l.id) { mutableStateOf(false) }
      TextButton({ if (sure) { io.launch { dao.delete(l.id) }; page = "list" } else sure = true }) { Text(if (sure) t("Нажмите ещё раз для удаления","O‘chirish uchun yana bosing") else t("Удалить","O‘chirish")) } }
    }
    "stats" -> {
     item { Text(t("Всего клиентов","Jami mijozlar") + ": ${leads.size}") }
     items(interests) { (k, v) -> Text("$v: ${leads.count { it.get("interest") == k }}") }
     item { Text(t("Ожидают отправки","Yuborishni kutmoqda") + ": ${leads.count { !it.synced }}") }
    }
    "export" -> {
     item { Big(t("Поделиться Excel","Excel faylni ulashish"), leads.isNotEmpty()) {
      val f = File(cacheDir, "yoshlar_shahri_${System.currentTimeMillis()}.xlsx")
      xlsx(f, listOf(listOf("ID") + labels) + leads.map { l -> listOf(l.id) + keys.map { k -> if (k == "interest") interests.toMap()[l.get(k)] ?: "" else l.get(k) } })
      val u = FileProvider.getUriForFile(this@MainActivity, "uz.yoshlar.sales.files", f)
      startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)) } }
     item { Pref("url", "Apps Script URL") }
     item { Pref("key", t("Ключ доступа","Kirish kaliti")) }
     item { Big(t("Синхронизировать","Sinxronlash") + " (${leads.count { !it.synced }})", !busy) {
      busy = true; msg = "…"
      val wait = leads.filter { !it.synced }
      scope.launch { msg = try { withContext(Dispatchers.IO) { wait.chunked(50).forEach { part -> upload(p.getString("url", "")!!.trim(), p.getString("key", "")!!.trim(), part); part.forEach { dao.mark(it.id, it.updated) } } }
        t("Успешно отправлено","Muvaffaqiyatli yuborildi") } catch (e: Exception) { t("Ошибка","Xato") + ": ${e.message}" }; busy = false } } }
     item { Text(msg) }
    }
   }
  }
  if (page.startsWith("plan:")) Plan(page.removePrefix("plan:"))
 }

 @Composable fun Plan(name: String) {
  val img = remember(name) { assets.open("plans/$name").use { BitmapFactory.decodeStream(it) }.asImageBitmap() }
  var z by remember { mutableStateOf(1f) }; var o by remember { mutableStateOf(Offset.Zero) }
  Box(Modifier.fillMaxSize().background(Color.White).pointerInput(name) { detectTransformGestures { _, pan, zoom, _ -> z = (z * zoom).coerceIn(1f, 6f); o = if (z == 1f) Offset.Zero else o + pan } }) {
   Image(img, name, Modifier.fillMaxSize().graphicsLayer(scaleX = z, scaleY = z, translationX = o.x, translationY = o.y)) }
 }
}
