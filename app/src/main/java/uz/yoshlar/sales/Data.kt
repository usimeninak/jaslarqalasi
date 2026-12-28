package uz.yoshlar.sales
import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject
import java.io.File
import java.net.*
import java.util.zip.*

@Entity data class Lead(@PrimaryKey val id: String, val data: String, val updated: Long, val synced: Boolean = false) {
 fun get(k: String) = JSONObject(data).optString(k)
}
@Dao interface Leads {
 @Query("SELECT * FROM Lead ORDER BY updated DESC") fun all(): Flow<List<Lead>>
 @Insert(onConflict = OnConflictStrategy.REPLACE) fun put(l: Lead)
 @Query("DELETE FROM Lead WHERE id=:id") fun delete(id: String)
 @Query("UPDATE Lead SET synced=1 WHERE id=:id AND updated=:u") fun mark(id: String, u: Long)
}
@Database(entities = [Lead::class], version = 1, exportSchema = false) abstract class Db : RoomDatabase() {
 abstract fun leads(): Leads
 companion object { @Volatile private var i: Db? = null
  fun get(c: Context) = i ?: synchronized(this) { i ?: Room.databaseBuilder(c.applicationContext, Db::class.java, "leads").build().also { i = it } } }
}
val keys = listOf("name","phone","age","area","config","rooms","budget","floor","job","comment","assistant","date","interest")

fun xlsx(file: File, rows: List<List<String>>) {
 fun esc(s: String) = s.filter { it >= ' ' || it == '\n' || it == '\t' }.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
 val ns = "http://schemas.openxmlformats.org"
 val sheet = rows.joinToString("") { r -> "<row>" + r.joinToString("") { "<c t=\"inlineStr\"><is><t xml:space=\"preserve\">${esc(it)}</t></is></c>" } + "</row>" }
 val parts = mapOf(
  "[Content_Types].xml" to """<Types xmlns="$ns/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""",
  "_rels/.rels" to """<Relationships xmlns="$ns/package/2006/relationships"><Relationship Id="rId1" Type="$ns/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""",
  "xl/workbook.xml" to """<workbook xmlns="$ns/spreadsheetml/2006/main" xmlns:r="$ns/officeDocument/2006/relationships"><sheets><sheet name="Leads" sheetId="1" r:id="rId1"/></sheets></workbook>""",
  "xl/_rels/workbook.xml.rels" to """<Relationships xmlns="$ns/package/2006/relationships"><Relationship Id="rId1" Type="$ns/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""",
  "xl/worksheets/sheet1.xml" to """<worksheet xmlns="$ns/spreadsheetml/2006/main"><sheetData>$sheet</sheetData></worksheet>""")
 ZipOutputStream(file.outputStream()).use { z -> parts.forEach { (n, x) -> z.putNextEntry(ZipEntry(n)); z.write(x.toByteArray()); z.closeEntry() } }
}

fun upload(url: String, key: String, leads: List<Lead>) {
 val body = JSONObject().put("key", key).put("leads", org.json.JSONArray(leads.map { JSONObject(it.data).put("id", it.id).put("updated", it.updated) }))
 val c = URL(url).openConnection() as HttpURLConnection
 c.connectTimeout = 20000; c.readTimeout = 60000; c.requestMethod = "POST"; c.doOutput = true
 c.outputStream.use { it.write(body.toString().toByteArray()) }
 val reply = c.inputStream.bufferedReader().readText()
 check(JSONObject(reply).optBoolean("ok")) { reply }
}
