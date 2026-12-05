package com.gladbox.driftscroll;
import android.app.*;
import android.os.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;

public class FlowActivity extends Activity {
    @Override protected void onResume(){super.onResume();DriftTheme.refresh(this);}
    private LinearLayout root;
    private TextView status;
    private Button prepare;
    private JSONArray queue;
    private android.content.SharedPreferences prefs;
    private int generation;
    public void onCreate(Bundle state){
        super.onCreate(state);prefs=getSharedPreferences("flow",MODE_PRIVATE);
        ScrollView scroll=new ScrollView(this);root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,24,24,24);scroll.addView(root);setContentView(scroll);DriftTheme.header(this,root);
        label("Flow mode");
        label("A folder of code, spreadsheets and Word text. Alt+Tab switching only. Before Start, arrange the Windows switcher as PyCharm, Excel, Word, spacedesk, with PyCharm active. Keep one window per app and no extra windows. Flow tracks changes to this order. Reset the order before every new session.");
        label("Prepare PyCharm with an empty file and Excel with a blank sheet, only A1 selected. Keep one window per app. Start in PyCharm if code exists; otherwise Excel if workbook tasks exist; otherwise Word. For a partial queue, activate that app from the stated initial order before Start. Keep the intended document selected in each app. Do not change windows manually during a session.");
        button("Choose folder",()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),61));
        field("Session active minutes · 0 = unlimited","minutes","0");
        check("Sleep PC when timer ends (10-second cancel countdown)","sleepOnTimer",false);
        label("Sleep is Windows-only via spacedesk: the app sends Win+R and a fixed PowerShell sleep request. It cannot verify the Run window or PC sleep. Keep an English keyboard layout. Off by default; untick to only stop typing. The session timer excludes breaks, pauses and destination setup.");
        label("Session mood");
        Spinner mood=new Spinner(this);mood.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,FlowStyle.MOODS));
        mood.setSelection(Math.max(0,Math.min(2,prefs.getInt("mood",1))));root.addView(mood);
        mood.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> parent){}
            public void onItemSelected(android.widget.AdapterView<?> parent,android.view.View view,int index,long id){prefs.edit().putInt("mood",index).apply();}
        });
        check("Finish the code section / Excel row before switching","finishSection",true);
        label("Switch grace: up to 90 active seconds, then switch at the next completed line/cell. Final session timer and Stop are never extended. Section detection is based on indentation, blank lines and closing braces.");
        field("Switch after · minimum minutes","minMinutes","10");field("Maximum minutes","maxMinutes","40");
        field("Take a break after · minimum active minutes","workMin","40");field("Maximum active minutes","workMax","60");
        field("Break duration · minimum minutes","restMin","5");field("Maximum minutes","restMax","8");
        check("Occasional review scrolling","review",true);
        label("Review scrolls up and back down with PyCharm Ctrl+Up/Down or Excel Scroll Lock + arrows. Start with Scroll Lock OFF and verify your PC keymap. Excel review starts only after row 100 is completed. Typing position is retained by these shortcuts, but Android cannot verify PC focus or delivery.");
        label("Existing code and Excel timing, pauses, and typo settings are reused. Flow enters each file once; individual timers and repeat settings are overridden. Scheduled start is available in the typing panel. At each additional file/sheet, Flow asks you to prepare a separate blank destination. It does not save PC files automatically.");
        status=new TextView(this);root.addView(status);
        prepare=button("Use this queue for Flow",()->prepare());prepare.setEnabled(false);
        button("Choose typing keyboard",()->((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
        File saved=new File(getFilesDir(),"flow-queue.json");
        if(saved.exists()){status.setText("A previously prepared queue is available in the typing panel. Choose a folder to replace it.");}
    }
    private void label(String t){TextView v=new TextView(this);v.setText(t);v.setPadding(0,12,0,12);root.addView(v);}
    private Button button(String t,Runnable r){Button b=new Button(this);b.setText(t);root.addView(b);b.setOnClickListener(v->r.run());return b;}
    private void check(String t,String key,boolean fallback){CheckBox b=new CheckBox(this);b.setText(t);b.setChecked(prefs.getBoolean(key,fallback));root.addView(b);b.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean(key,on).apply());}
    private void field(String t,String key,String fallback){label(t);EditText e=new EditText(this);e.setInputType(2);e.setText(prefs.getString(key,fallback));root.addView(e);e.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void afterTextChanged(android.text.Editable e){}public void onTextChanged(CharSequence s,int a,int b,int c){prefs.edit().putString(key,s.toString()).apply();}});}
    protected void onActivityResult(int r,int result,Intent data){
        super.onActivityResult(r,result,data);if(r!=61||result!=RESULT_OK||data==null)return;
        Uri tree=data.getData();int token=++generation;status.setText("Reading folder…");prepare.setEnabled(false);queue=null;
        try{getContentResolver().takePersistableUriPermission(tree,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}
        prefs.edit().putString("folder",tree.toString()).apply();
        new Thread(()->{
            JSONArray tasks=new JSONArray();StringBuilder preview=new StringBuilder();int skipped=0;
            try{
                Map<String,Uri> files=new TreeMap<>();
                Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
                try(Cursor cursor=getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){
                    if(cursor!=null)while(cursor.moveToNext()){
                        if(DocumentsContract.Document.MIME_TYPE_DIR.equals(cursor.getString(2))){skipped++;continue;}
                        files.put(cursor.getString(1),DocumentsContract.buildDocumentUriUsingTree(tree,cursor.getString(0)));
                    }
                }
                boolean hasDocuments=false;
                for(Map.Entry<String,Uri> entry:files.entrySet()){
                    String name=entry.getKey(),lower=name.toLowerCase(Locale.ROOT);
                    try{
                        if(lower.endsWith(".docx")){
                            File f=File.createTempFile("flow-word",".docx",getCacheDir());
                            try{
                                try(InputStream in=getContentResolver().openInputStream(entry.getValue());OutputStream out=new FileOutputStream(f)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
                                String text=DocxText.read(f);
                                tasks.put(new JSONObject().put("name",name).put("excel",false).put("document",true).put("code",text));
                                hasDocuments=true;preview.append("Word · ").append(name).append(" · ").append(SourceText.lines(text)).append(" text lines\n");
                            }finally{f.delete();}
                        }else if(lower.endsWith(".xlsx")){
                            File f=File.createTempFile("flow",".xlsx",getCacheDir());
                            try{
                                try(InputStream in=getContentResolver().openInputStream(entry.getValue());OutputStream out=new FileOutputStream(f)){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);}
                                ExcelBook book=ExcelBook.read(f);
                                for(Map.Entry<String,List<ExcelBook.Cell>> sheet:book.sheets.entrySet()){
                                    if(sheet.getValue().isEmpty()){preview.append("Skipped empty sheet: ").append(name).append(" / ").append(sheet.getKey()).append('\n');continue;}
                                    JSONArray cells=new JSONArray();for(ExcelBook.Cell c:sheet.getValue())cells.put(new JSONObject().put("address",c.address()).put("value",c.value()).put("text",c.text()));
                                    String title=name+" / "+sheet.getKey();
                                    tasks.put(new JSONObject().put("name",title).put("excel",true).put("cells",cells));
                                    preview.append("Excel · ").append(title).append(" · ").append(cells.length()).append(" values\n");
                                }
                            }finally{f.delete();}
                        }else if(lower.matches(".*\\.(txt|py|java|c|cpp|h|js|ts|cs|go|rs)$")){
                            SourceText.ImportResult imported;try(InputStream in=getContentResolver().openInputStream(entry.getValue())){imported=SourceText.readForImport(in);}
                            String code=imported.text();
                            if(ImportCompatibility.needsDirectText(code))preview.append("Unicode direct text enabled: ").append(name).append("\n");
                            if(imported.removed()>0)preview.append("Cleaned ").append(name).append(": removed ").append(imported.removed()).append(" invisible control characters from the imported copy; original unchanged. Review the source before running.\n");
                            tasks.put(new JSONObject().put("name",name).put("excel",false).put("code",code));
                            preview.append("Code · ").append(imported.encoding()).append(imported.guessed()?" (assumed; check text) · ":" · ").append(name).append(" · ").append(SourceText.lines(code)).append(" lines\n");
                        }else{skipped++;preview.append("Unsupported: ").append(name).append('\n');}
                    }catch(Exception e){skipped++;preview.append("Skipped ").append(name).append(": ").append(e.getMessage()).append('\n');}
                }
                preview.append("\n").append(tasks.length()).append(" tasks · ").append(skipped).append(" skipped. Queue is frozen when prepared. Subfolders and legacy .doc files are not included.");
                if(hasDocuments)preview.append("\nALT+TAB SETUP: initial order PyCharm, Excel, Word, spacedesk. Keep one window per app. Flow tracks Tab counts automatically. Word imports body text only; table cells become separate paragraphs. Images, styles, headers/footers and list numbering are omitted. Review scrolling is disabled in Word.");
                runOnUiThread(()->{if(isDestroyed()||token!=generation)return;queue=tasks;status.setText(preview);prepare.setEnabled(tasks.length()>0);DriftTheme.apply(this,root);});
            }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&token==generation)status.setText("Folder could not be read: "+e.getMessage());});}
        },"flow-folder-reader").start();
    }
    static FlowClock clock(android.content.SharedPreferences p){
        return new FlowClock(Integer.parseInt(p.getString("minMinutes","10")),Integer.parseInt(p.getString("maxMinutes","40")),
            Integer.parseInt(p.getString("workMin","40")),Integer.parseInt(p.getString("workMax","60")),
            Integer.parseInt(p.getString("restMin","5")),Integer.parseInt(p.getString("restMax","8")),new Random());
    }
    private void prepare(){
        try{
            clock(prefs);new SessionCountdown(Integer.parseInt(prefs.getString("minutes","0")));if(queue==null||queue.length()==0)throw new Exception("Choose a folder first.");
            android.util.AtomicFile file=new android.util.AtomicFile(new File(getFilesDir(),"flow-queue.json"));
            FileOutputStream out=null;
            try{out=file.startWrite();out.write(queue.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));file.finishWrite(out);}
            catch(Exception e){if(out!=null)file.failWrite(out);throw e;}
            getSharedPreferences("typing",MODE_PRIVATE).edit().putBoolean("flowMode",true).apply();
            status.append("\nFlow prepared. Check the queue setup instructions above, then open spacedesk and press Start or Schedule start. Stop resets progress; Pause preserves it within this session.");
        }catch(Exception e){new AlertDialog.Builder(this).setMessage(e.getMessage()).setPositiveButton("OK",null).show();}
    }
}
