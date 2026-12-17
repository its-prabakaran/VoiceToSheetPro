package com.voicetosheetpro.app

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Store(a:Activity):SQLiteOpenHelper(a,"voice_to_sheet.db",null,1){
 override fun onCreate(db:SQLiteDatabase){db.execSQL("CREATE TABLE records(id INTEGER PRIMARY KEY AUTOINCREMENT, form TEXT, data TEXT, created TEXT, synced INTEGER DEFAULT 0)")}
 override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int){}
 data class Record(val id:Long,val form:String,val data:JSONObject,val created:String,val synced:Boolean)
 fun all():List<Record>{val list=mutableListOf<Record>();readableDatabase.rawQuery("SELECT id,form,data,created,synced FROM records ORDER BY id DESC",null).use{c->while(c.moveToNext())list.add(Record(c.getLong(0),c.getString(1),JSONObject(c.getString(2)),c.getString(3),c.getInt(4)!=0))};return list}
 fun save(id:Long?,form:String,data:JSONObject){val cv=ContentValues().apply{put("form",form);put("data",data.toString());put("created",SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US).format(Date()));put("synced",0)};if(id==null)writableDatabase.insertOrThrow("records",null,cv)else writableDatabase.update("records",cv,"id=?",arrayOf(id.toString()))}
 fun mark(id:Long){writableDatabase.execSQL("UPDATE records SET synced=1 WHERE id=?",arrayOf(id))}
 fun delete(id:Long){writableDatabase.delete("records","id=?",arrayOf(id.toString()))}
}
class MainActivity:ComponentActivity(){
 private var heard by mutableStateOf("")
 private var activeField by mutableStateOf("")
 private var status by mutableStateOf("")
 private var busy by mutableStateOf(false)
 private var endpoint by mutableStateOf("")
 private var secret by mutableStateOf("")
 private val speech=registerForActivityResult(ActivityResultContracts.StartActivityForResult()){result->if(result.resultCode==RESULT_OK)heard=result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()}
 private fun listen(tamil:Boolean){try{speech.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);putExtra(RecognizerIntent.EXTRA_LANGUAGE,if(tamil)"ta-IN" else "en-IN")})}catch(e:Exception){status="Speech service unavailable"}}
 private fun sync(store:Store,onDone:()->Unit){if(busy)return;if(!endpoint.startsWith("https://script.google.com/macros/s/")||!endpoint.endsWith("/exec")||secret.length<16){status="Enter Apps Script /exec URL and key (16+ characters)";return};busy=true;status="Sending records";val url=endpoint;val key=secret
  Thread{var count=0;var error="";for(r in store.all().filter{!it.synced}){try{val body=JSONObject().put("key",key).put("id",r.id.toString()).put("form",r.form).put("created",r.created).put("data",r.data).toString();val c=(URL(url).openConnection() as HttpURLConnection).apply{requestMethod="POST";doOutput=true;connectTimeout=20000;readTimeout=20000;setRequestProperty("Content-Type","text/plain; charset=utf-8")};try{c.outputStream.use{it.write(body.toByteArray(Charsets.UTF_8))};val response=c.inputStream.bufferedReader().use{it.readText()};if(!JSONObject(response).optBoolean("ok"))throw IllegalStateException("Script rejected entry");store.mark(r.id);count++}finally{c.disconnect()}}catch(e:Exception){error=e.message?:"Network error";break}};runOnUiThread{status=if(error.isEmpty())"Uploaded $count records" else "Uploaded $count, remaining pending: $error";busy=false;onDone()}}.start()
 }
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);val store=Store(this);val prefs=getSharedPreferences("settings",MODE_PRIVATE)
  setContent{
   var rows by remember{mutableStateOf(store.all())};var form by remember{mutableStateOf(prefs.getString("form","Sales")?:"Sales")};var fieldsText by remember{mutableStateOf(prefs.getString("fields","Customer,Product,Quantity,Amount")?:"Customer,Product,Quantity,Amount")};var values by remember{mutableStateOf(mapOf<String,String>())};var editing by remember{mutableStateOf<Long?>(null)};var query by remember{mutableStateOf("")};var tamil by remember{mutableStateOf(false)}
   LaunchedEffect(Unit){endpoint=prefs.getString("endpoint","").orEmpty();secret=prefs.getString("secret","").orEmpty()}
   LaunchedEffect(heard){if(activeField.isNotEmpty()&&heard.isNotEmpty()){values=values+(activeField to heard);activeField=""}}
   val fields=fieldsText.split(',').map{it.trim()}.filter{it.isNotEmpty()}.distinct().take(15)
   MaterialTheme{
    Column(Modifier.fillMaxSize().padding(16.dp)){
     Text("VoiceToSheetPro",style=MaterialTheme.typography.headlineMedium)
     Text("Voice-powered Google Sheets entries")
     Spacer(Modifier.height(8.dp))
     Column(Modifier.weight(1f).verticalScroll(rememberScrollState())){
      OutlinedTextField(form,{form=it},label={Text("Form name")},modifier=Modifier.fillMaxWidth())
      OutlinedTextField(fieldsText,{fieldsText=it},label={Text("Fields separated by commas")},modifier=Modifier.fillMaxWidth())
      Row{Text("Tamil voice",Modifier.weight(1f));Switch(tamil,{tamil=it})}
      OutlinedButton(onClick={prefs.edit().putString("form",form).putString("fields",fieldsText).apply();status="Form saved"}){Text("Save form")}
      HorizontalDivider()
      Text(if(editing==null)"New entry" else "Editing #$editing",style=MaterialTheme.typography.titleMedium)
      fields.forEach{f->Row{OutlinedTextField(values[f].orEmpty(),{values=values+(f to it)},label={Text(f)},modifier=Modifier.weight(1f));TextButton(onClick={activeField=f;heard="";listen(tamil)}){Text("Mic")}}}
      Row{Button(enabled=form.isNotBlank()&&values.values.any{it.isNotBlank()},onClick={val obj=JSONObject();fields.forEach{obj.put(it,values[it].orEmpty())};store.save(editing,form,obj);rows=store.all();editing=null;values=emptyMap();status="Saved locally"}){Text("Save entry")};TextButton(onClick={editing=null;values=emptyMap()}){Text("Clear")}}
      HorizontalDivider()
      Text("Google Sheets (Apps Script)",style=MaterialTheme.typography.titleMedium)
      OutlinedTextField(endpoint,{endpoint=it},label={Text("Web app URL ending /exec")},modifier=Modifier.fillMaxWidth())
      OutlinedTextField(secret,{secret=it},label={Text("Shared key")},modifier=Modifier.fillMaxWidth())
      Button(enabled=!busy,onClick={prefs.edit().putString("endpoint",endpoint).putString("secret",secret).apply();sync(store){rows=store.all()}}){Text("Send pending to Google Sheets")}
      Text(status)
      HorizontalDivider()
      OutlinedTextField(query,{query=it},label={Text("Search records")},modifier=Modifier.fillMaxWidth())
      OutlinedButton(onClick={val csv=buildString{append("ID,Form,Created,Data\n");rows.forEach{r->append(listOf(r.id.toString(),r.form,r.created,r.data.toString()).joinToString(","){"\""+it.replace("\"","\"\"")+"\""});append("\n")}};startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply{type="text/csv";putExtra(Intent.EXTRA_TEXT,csv)},"Share CSV"))}){Text("Share CSV")}
      rows.filter{it.form.contains(query,true)||it.data.toString().contains(query,true)}.forEach{r->Card(Modifier.fillMaxWidth().padding(vertical=4.dp)){Column(Modifier.padding(12.dp)){Text("${r.form} • ${r.created} • ${if(r.synced)"Synced" else "Pending"}");Text(r.data.toString());Row{TextButton(onClick={editing=r.id;form=r.form;fieldsText=r.data.keys().asSequence().toList().joinToString(",");values=r.data.keys().asSequence().associateWith{r.data.optString(it)}}){Text("Edit")};TextButton(onClick={store.delete(r.id);rows=store.all()}){Text("Delete")}}}}}
     }
    }
   }
  }
 }
}
