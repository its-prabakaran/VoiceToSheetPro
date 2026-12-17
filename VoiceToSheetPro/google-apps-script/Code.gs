// In Apps Script project settings set UPLOAD_KEY to a 32+ character random secret.
function doPost(e) {
 const lock=LockService.getScriptLock();
 try {
  const o=JSON.parse(e.postData.contents);
  const key=PropertiesService.getScriptProperties().getProperty('UPLOAD_KEY');
  if (!key || key.length<16 || o.key!==key) return reply({ok:false,error:'Unauthorized'});
  if (!lock.tryLock(20000)) return reply({ok:false,error:'Busy'});
  const ss=SpreadsheetApp.getActiveSpreadsheet();
  const sh=ss.getSheetByName('Entries')||ss.insertSheet('Entries');
  if(sh.getLastRow()===0)sh.appendRow(['Received','Entry ID','Form','Created','Data JSON']);
  const id=String(o.id||'').slice(0,100);
  if(!id)return reply({ok:false,error:'Missing ID'});
  const ids=sh.getLastRow()>1?sh.getRange(2,2,sh.getLastRow()-1,1).getDisplayValues().flat():[];
  const safe=v=>/^[=+@-]/.test(v)?"'"+v:v;
  if(!ids.includes(id))sh.appendRow([new Date(),safe(id),safe(String(o.form||'')),safe(String(o.created||'')),safe(JSON.stringify(o.data||{}))]);
  return reply({ok:true});
 }catch(err){return reply({ok:false,error:String(err)});}finally{try{lock.releaseLock();}catch(_){}}
}
function reply(o){return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON);}
