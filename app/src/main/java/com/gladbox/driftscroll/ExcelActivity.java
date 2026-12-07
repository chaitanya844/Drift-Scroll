package com.gladbox.driftscroll;
import android.app.*;
import android.os.*;
import android.content.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;

public class ExcelActivity extends Activity {
    @Override protected void onResume(){super.onResume();DriftTheme.refresh(this);}
    private LinearLayout root;
    private Spinner sheets;
    private TextView preview;
    private ExcelBook book;
    private int importGeneration;
    private final Map<String,EditText> timingFields=new HashMap<>();
    private android.content.SharedPreferences prefs;
    public void onCreate(Bundle state) {
        super.onCreate(state); getSharedPreferences("typing",MODE_PRIVATE).edit().putBoolean("flowMode",false).apply(); prefs=getSharedPreferences("excel",MODE_PRIVATE);
        applyRelaxedDefaults(prefs);
        ScrollView scroll=new ScrollView(this); root=new LinearLayout(this); root.setOrientation(1); root.setPadding(24,24,24,24); scroll.addView(root); setContentView(scroll); DriftTheme.header(this,root);
        label("Excel values through spacedesk");
        label("Use a blank destination sheet and select only A1 (not editing a cell) before Start. Navigation uses arrow keys; do not move the selection during typing or Pause. Source cell addresses are preserved (A1 maps to A1). Formula, blank and error cells are skipped. Dates use their stored numbers; formatting is not copied. Existing destination values at populated addresses will be replaced.");
        button("Open .xlsx workbook",()->startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),51));
        sheets=new Spinner(this); root.addView(sheets);
        preview=new TextView(this); root.addView(preview);
        sheets.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onNothingSelected(android.widget.AdapterView<?> p){}
            public void onItemSelected(android.widget.AdapterView<?> p,android.view.View v,int n,long id){showSheet();}
        });
        field("Session minutes · 0 = unlimited","minutes","0");
        CheckBox sleep=new CheckBox(this);sleep.setText("Sleep hotkey after timer / scheduled stop (PC shortcut required)");sleep.setChecked(prefs.getBoolean("sleepHotkeyEnabled",false));root.addView(sleep);
        sleep.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean("sleepHotkeyEnabled",on).apply());
        label("Requires verified Ctrl+Alt+F9 Windows shortcut. Includes a 10-second Cancel countdown; the final hotkey is permitted after scheduled stop. Test only while the PC shortcut is in Test mode.");
        field("Base milliseconds per character","charMillis","160");
        field("Base pause between cells (seconds)","lineSeconds","2");
        field("Base milliseconds per arrow movement","navigationMillis","450");
        field("Base extra pause for a new row (seconds)","rowSeconds","3");
        CheckBox breaks=new CheckBox(this);breaks.setText("Occasional 3-7 second breaks after 5-9 cells");breaks.setChecked(prefs.getBoolean("readingBreaks",true));root.addView(breaks);
        breaks.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean("readingBreaks",b).apply());
        button("Apply Relaxed preset",()->{
            timingFields.get("charMillis").setText("160");
            timingFields.get("lineSeconds").setText("2");
            timingFields.get("navigationMillis").setText("450");
            timingFields.get("rowSeconds").setText("3");
            breaks.setChecked(true);
        });
        label("Relaxed: arrows 250-650 ms, cell pauses 1-3 seconds, extra row pauses 2-5 seconds. Long text gets more reading time than short numbers. Character bursts vary around your speed, with gradual pacing and occasional checking pauses.");
        CheckBox typo=new CheckBox(this); typo.setText("Occasional letter typos with Backspace recovery"); typo.setChecked(prefs.getBoolean("mistakes",false)); root.addView(typo); typo.setOnCheckedChangeListener((v,b)->prefs.edit().putBoolean("mistakes",b).apply());
        button("Use this sheet for typing",()->{
            try {
                if(book==null) throw new Exception("Select a workbook first.");
                List<ExcelBook.Cell> cells=book.sheets.get(sheets.getSelectedItem().toString());
                if(cells.isEmpty()) throw new Exception("This sheet has no supported values.");
                JSONArray data=new JSONArray();
                for(ExcelBook.Cell c:cells) data.put(new JSONObject().put("address",c.address()).put("value",c.value()).put("text",c.text()));
                prefs.edit().putString("cells",data.toString()).apply();
                getSharedPreferences("typing",MODE_PRIVATE).edit().putBoolean("excelMode",true).apply();
                new AlertDialog.Builder(this).setMessage("Excel mode selected. Open a blank sheet in desktop Excel and select only A1 (not editing), activate spacedesk keyboard input, select Drift Code Typing, and press Start. Excel must use the English keyboard layout.").setPositiveButton("OK",null).show();
            }catch(Exception e){error(e);}
        });
        button("Choose keyboard",()->((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker());
    }
    public static void applyRelaxedDefaults(android.content.SharedPreferences p){
        if(!p.getBoolean("relaxedDefaultsApplied",false))
            p.edit().putString("charMillis","160").putString("lineSeconds","2").putString("navigationMillis","450")
                .putString("rowSeconds","3").putBoolean("readingBreaks",true).putBoolean("relaxedDefaultsApplied",true).apply();
    }
    private void label(String s){TextView t=new TextView(this);t.setText(s);root.addView(t);}
    private void button(String s,Runnable r){Button b=new Button(this);b.setText(s);root.addView(b);b.setOnClickListener(v->r.run());}
    private void field(String title,String key,String fallback){
        label(title);EditText e=new EditText(this);e.setInputType(2);e.setText(prefs.getString(key,fallback));root.addView(e);timingFields.put(key,e);
        e.addTextChangedListener(new android.text.TextWatcher(){
            public void beforeTextChanged(CharSequence s,int a,int c,int f){}
            public void onTextChanged(CharSequence s,int a,int b,int c){prefs.edit().putString(key,s.toString()).apply();}
            public void afterTextChanged(android.text.Editable e){}
        });
    }
    private void showSheet(){
        if(book==null||sheets.getSelectedItem()==null)return;List<ExcelBook.Cell> cells=book.sheets.get(sheets.getSelectedItem().toString());
        StringBuilder s=new StringBuilder(cells.size()+" values\n");
        for(int i=0;i<Math.min(20,cells.size());i++)s.append(cells.get(i).address()).append(": ").append(cells.get(i).value()).append("\n");
        preview.setText(s);
    }
    private void error(Exception e){new AlertDialog.Builder(this).setMessage(e.getMessage()==null?"Could not load workbook":e.getMessage()).setPositiveButton("OK",null).show();}
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=51||result!=RESULT_OK||data==null)return;
        int token=++importGeneration;
        book=null;sheets.setAdapter(null);
        preview.setText("Checking workbook…");
        new Thread(()->{
            File file=null;
            try{
                file=File.createTempFile("workbook",".xlsx",getCacheDir());
                try(InputStream in=getContentResolver().openInputStream(data.getData());OutputStream out=new FileOutputStream(file)){
                    byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);
                }
                ExcelBook loaded=ExcelBook.read(file);
                runOnUiThread(()->{if(isDestroyed()||token!=importGeneration)return;book=loaded;sheets.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new ArrayList<>(book.sheets.keySet())));});
            }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&token==importGeneration){preview.setText("Workbook not imported. Choose a valid .xlsx file.");error(e);}});}
            finally{if(file!=null)file.delete();}
        }).start();
    }
}
