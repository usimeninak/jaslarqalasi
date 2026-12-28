const KEY = 'jaslarqalasi';
const COLS = ['id','updated','name','phone','age','area','config','rooms','budget','floor','job','comment','assistant','date','interest'];
function doPost(e) {
  const lock = LockService.getScriptLock();
  lock.waitLock(30000);
  try {
    const req = JSON.parse(e.postData.contents);
    if (req.key !== KEY) return out({ok: false, error: 'wrong key'});
    const sh = SpreadsheetApp.getActiveSpreadsheet().getSheets()[0];
    if (!sh.getLastRow()) sh.appendRow(COLS);
    const ids = sh.getRange(1, 1, sh.getLastRow(), 1).getValues().map(r => r[0]);
    req.leads.forEach(l => {
      const row = COLS.map(c => "'" + (l[c] === undefined ? '' : l[c]));
      let i = ids.indexOf(l.id);
      if (i < 0) { i = ids.length; ids.push(l.id); }
      sh.getRange(i + 1, 1, 1, COLS.length).setValues([row]);
    });
    SpreadsheetApp.flush();
    return out({ok: true});
  } finally { lock.releaseLock(); }
}
function out(o) { return ContentService.createTextOutput(JSON.stringify(o)); }
