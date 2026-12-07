package com.gladbox.driftscroll;

import android.content.*;
import android.inputmethodservice.InputMethodService;
import android.graphics.Color;
import android.os.*;
import android.app.KeyguardManager;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.Locale;

/** A user-selected IME, sending only prepared text to spacedesk's input connection. */
public class CodeKeyboard extends InputMethodService {
    public static final String TARGET = "ph.spacedesk.beta";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final KeyCharacterMap keyMap = KeyCharacterMap.load(KeyCharacterMap.VIRTUAL_KEYBOARD);
    private TextView status;
    private LinearLayout keyboardPanel;
    private Button start, pause, scheduleButton;

    private SessionCountdown flowSession;
    private boolean workComplete, sleepEnabled;
    private long sleepAt;
    private int sleepStage;
    private Button cancelSleep;
    private SleepHotkey sleepHotkey;
    private boolean sleepTesting;
    private InputConnection sleepConnection;
    private final Runnable sleepTick=new Runnable(){public void run(){
        if(sleepAt==0)return;
        if(!connected()||getCurrentInputConnection()!=sleepConnection){stop("Sleep cancelled: connection changed");return;}
        if(SystemClock.elapsedRealtime()<sleepAt){updatePanel();handler.postDelayed(this,100);return;}
        sleepStage=1;message="Sending Ctrl+Alt+F9";updatePanel();
        sleepHotkey=new SleepHotkey(handler,()->connected()&&getCurrentInputConnection()==sleepConnection,ok->{
            sleepAt=0;sleepStage=0;message=ok?(sleepTesting?"Test hotkey sent. Check the PC test receipt before enabling sleep.":"Sleep hotkey sent - Windows sleep is not verified"):"Sleep hotkey interrupted; check the PC";updatePanel();
        });
        sleepHotkey.start(sleepConnection);
    }};
    private void finishWithSleep(String reason,boolean clockStop){
        boolean wasActive=active;
        boolean recovered=clockStop?!wrongPending:recoverPending();
        boolean request=wasActive&&sleepEnabled&&recovered&&connected();
        stop(reason);
        if(request){sleepConnection=getCurrentInputConnection();sleepTesting=false;sleepAt=SystemClock.elapsedRealtime()+10000;handler.post(sleepTick);updatePanel();}
    }
    private void timerFinished(){finishWithSleep("Session timer complete",false);}
    private void taskFinished(String reason){
        boolean hasTime=(flowMode?flowSession!=null&&flowSession.limited():deadline!=0)||ScheduledStop.deadline(this)>System.currentTimeMillis();
        if(hasTime&&sleepEnabled){
            workComplete=true;flowWaiting=false;flowRestEnd=0;flowReviewStep=-1;
            message=reason+" - waiting for the session timer";handler.removeCallbacks(typeNext);updatePanel();
        }else stop(reason);
    }

    private LinearLayout scheduleOptions;
    private long scheduledAt;
    private final Runnable scheduledTick=new Runnable(){
        public void run(){
            if(scheduledAt==0)return;
            if(ScheduledStop.expired(CodeKeyboard.this)){finishWithSleep("Scheduled stop time reached",true);return;}
            if(!connected()){stop("Scheduled start cancelled: input disconnected or device locked");return;}
            if(System.currentTimeMillis()>=scheduledAt){
                scheduledAt=0;begin(true);return;
            }
            updatePanel();handler.postDelayed(this,250);
        }
    };

    private int pendingFlowSwitch=-1;
    private ReadingPace readingPace;
    private boolean pacePending;
    private int liveSpeed=100;
    private int preparedLinePosition=-1;
    private boolean documentMode,flowDocumentUsed;
    private boolean flowMode, flowBoundary, flowWaiting, flowSwitching, flowCodeUsed, flowExcelUsed;
    private FlowClock flowClock;
    private FlowStyle flowStyle;
    private long switchGraceUsed;
    private boolean finishSection;
    private long flowLastTick, flowRestEnd;
    private int flowIndex, flowReviewStep=-1, flowReviewCount, flowCompletedRow;
    private Button flowAction, switchNow;
    private AltTabOrder altTabOrder;
    private int switchTabsRemaining;
    private int switchPhase, heldSwitchModifier, heldSwitchKey;
    private InputConnection switchConnection;
    private java.util.ArrayList<FlowTask> flowTasks;
    private static final class FlowTask {
        String name; boolean excel, document, done, initialized;
        int mode(){return excel?1:document?2:0;}
        ReadingPace readingPace=new ReadingPace(new java.util.Random());
        int preparedLinePosition=-1;
        Config config; TypingRhythm rhythm; TypingMistakes mistakes;
        org.json.JSONArray cells;
        int position, line=1, cell, completedRow;
        boolean cleanIndent;
        ExcelNavigation navigation;
        ExcelPacing pacing;
        String previousRow="1";
    }
    private void startFlow() throws Exception {
        SharedPreferences fp=getSharedPreferences("flow",MODE_PRIVATE);
        flowClock=FlowActivity.clock(fp);
        flowStyle=new FlowStyle(fp.getInt("mood",1),new java.util.Random());
        finishSection=fp.getBoolean("finishSection",true);switchGraceUsed=0;
        flowClock.reviewLeft=flowStyle.reviewInterval();
        flowSession=new SessionCountdown(Integer.parseInt(fp.getString("minutes","0")));
        byte[] bytes=new android.util.AtomicFile(new java.io.File(getFilesDir(),"flow-queue.json")).readFully();
        org.json.JSONArray queue=new org.json.JSONArray(new String(bytes,java.nio.charset.StandardCharsets.UTF_8));
        if(queue.length()==0)throw new IllegalArgumentException("Prepare a Flow folder first.");
        flowTasks=new java.util.ArrayList<>();
        SharedPreferences cp=getSharedPreferences("typing",MODE_PRIVATE), ep=getSharedPreferences("excel",MODE_PRIVATE);
        ExcelActivity.applyRelaxedDefaults(ep);
        for(int i=0;i<queue.length();i++){
            org.json.JSONObject item=queue.getJSONObject(i);
            FlowTask t=new FlowTask();t.name=item.getString("name");t.excel=item.getBoolean("excel");t.document=item.optBoolean("document",false);
            SharedPreferences prefs=t.excel?ep:cp;
            int speed=Integer.parseInt(prefs.getString("charMillis",t.excel?"160":"80"));
            int delay=Integer.parseInt(prefs.getString("lineSeconds","2"));
            if(speed<20||delay<0)throw new IllegalArgumentException("Check code/Excel typing timing settings.");
            String code=t.excel?"Excel":SourceText.normalize(item.getString("code"));
            boolean commit=t.document||(!t.excel&&(cp.getBoolean("commit",false)||ImportCompatibility.needsDirectText(code)));
            t.config=new Config(code,0,delay,speed,false,!t.excel&&!t.document&&cp.getBoolean("indent",true),commit,t.excel||cp.getBoolean("varied",true),prefs.getBoolean("mistakes",false),1);
            t.rhythm=new TypingRhythm(code,speed,delay,t.config.varied,new java.util.Random());
            t.mistakes=new TypingMistakes(new java.util.Random());
            if(t.excel){
                t.cells=item.getJSONArray("cells");if(t.cells.length()==0)continue;
                t.navigation=new ExcelNavigation();
                t.pacing=new ExcelPacing(Integer.parseInt(ep.getString("navigationMillis","450")),delay,Integer.parseInt(ep.getString("rowSeconds","3")),ep.getBoolean("readingBreaks",true),new java.util.Random());
            }
            flowTasks.add(t);
        }
        if(flowTasks.isEmpty())throw new IllegalArgumentException("Flow has no supported tasks.");
        flowDocumentUsed=false;
        flowIndex=0;
        for(int i=0;i<flowTasks.size();i++)if(flowTasks.get(i).document){flowIndex=i;break;}
        for(int i=0;i<flowTasks.size();i++)if(!flowTasks.get(i).excel&&!flowTasks.get(i).document){flowIndex=i;break;}
        flowTasks.sort((a,b)->Integer.compare(a.mode(),b.mode()));
        flowIndex=0;
        pendingFlowSwitch=-1;flowCodeUsed=false;flowExcelUsed=false;flowWaiting=false;flowSwitching=false;flowRestEnd=0;flowReviewStep=-1;
        altTabOrder=new AltTabOrder(flowTasks.get(flowIndex).mode());
        loadFlowTask(flowIndex);
        flowLastTick=SystemClock.elapsedRealtime();flowBoundary=true;
    }
    private void saveFlowTask(){
        FlowTask t=flowTasks.get(flowIndex);
        t.readingPace=readingPace;t.preparedLinePosition=preparedLinePosition;
        t.position=position;t.line=line;t.cell=excelCell;t.cleanIndent=cleanIndent;
        t.rhythm=rhythm;t.mistakes=mistakes;t.previousRow=previousExcelRow;t.completedRow=flowCompletedRow;
    }
    private void loadFlowTask(int index){
        flowIndex=index;FlowTask t=flowTasks.get(index);
        readingPace=t.readingPace;preparedLinePosition=t.preparedLinePosition;
        excelMode=t.excel;documentMode=t.document;config=t.config;rhythm=t.rhythm;mistakes=t.mistakes;
        position=t.position;line=t.line;excelCell=t.cell;cleanIndent=t.cleanIndent;
        excelCells=t.cells;excelNavigation=t.navigation;excelPacing=t.pacing;previousExcelRow=t.previousRow;
        excelStage=0;excelChar=0;flowCompletedRow=t.completedRow;
        wrongPending=false;correctNext=false;correctionConnection=null;cycle=1;deadline=0;
        flowWaiting=!t.initialized&&(t.excel?flowExcelUsed:t.document?flowDocumentUsed:flowCodeUsed);
        if(!flowWaiting){t.initialized=true;if(t.excel)flowExcelUsed=true;else if(t.document)flowDocumentUsed=true;else flowCodeUsed=true;}
        flowBoundary=true;
    }
    private boolean modifiedKey(InputConnection c,int modifier,int code,int meta){
        boolean down=keyDown(c,modifier,meta),sent=false,released;
        try{sent=down&&key(c,code,meta);}finally{released=keyUp(c,modifier);}
        return sent&&released;
    }
    private void flowNextTask(boolean completed){
        saveFlowTask();FlowTask current=flowTasks.get(flowIndex);if(completed)current.done=true;
        int[] modes=new int[flowTasks.size()];boolean[] done=new boolean[flowTasks.size()];
        for(int i=0;i<flowTasks.size();i++){modes[i]=flowTasks.get(i).mode();done[i]=flowTasks.get(i).done;}
        int next=FlowOrder.next(modes,done,flowIndex,completed);
        if(next==flowIndex&&!completed){flowClock.switched();switchGraceUsed=0;return;}
        if(next<0){taskFinished("Flow complete - review and save your PC files");return;}
        pendingFlowSwitch=next;
        schedule(readingPace.beforeSwitch());updatePanel();
    }
    private void performFlowSwitch(){
        int next=pendingFlowSwitch;pendingFlowSwitch=-1;
        boolean change=flowTasks.get(next).mode()!=flowTasks.get(flowIndex).mode();
        if(change){
            InputConnection c=getCurrentInputConnection();
            int meta=KeyEvent.META_ALT_ON|KeyEvent.META_ALT_LEFT_ON;
            if(switchPhase==0){
                switchTabsRemaining=altTabOrder.tabs(flowTasks.get(next).mode());
                switchConnection=c;heldSwitchModifier=KeyEvent.KEYCODE_ALT_LEFT;
                if(!keyDown(c,heldSwitchModifier,meta)){stop("Alt rejected; check PC focus");return;}
                switchPhase=1;pendingFlowSwitch=next;schedule(180);return;
            }
            if(c!=switchConnection){stop("App switch interrupted: connection changed");return;}
            if(switchPhase==1){
                heldSwitchKey=KeyEvent.KEYCODE_TAB;
                if(!keyDown(c,heldSwitchKey,meta)){stop("Tab rejected");return;}
                switchPhase=2;pendingFlowSwitch=next;schedule(120);return;
            }
            if(!keyUp(c,heldSwitchKey)){stop("Tab release rejected");return;}
            heldSwitchKey=0;switchTabsRemaining--;
            if(switchTabsRemaining>0){switchPhase=1;pendingFlowSwitch=next;schedule(180);return;}
            if(!releaseSwitchKeys()){stop("Alt release rejected; check PC focus");return;}
            altTabOrder.selected(flowTasks.get(next).mode());
        }
        completeFlowSwitch(next,change);
    }
    private void completeFlowSwitch(int next,boolean change){
        loadFlowTask(next);
        flowClock.switched();switchGraceUsed=0;flowClock.reviewLeft=flowStyle.reviewInterval();
        flowSwitching=true;schedule(readingPace.afterSwitch()+flowStyle.reorient(flowUpcoming()));updatePanel();
    }
    private boolean releaseSwitchKeys(){
        boolean ok=true;
        try{
            if(switchConnection!=null && switchConnection==getCurrentInputConnection()){
                if(heldSwitchKey!=0)ok=keyUp(switchConnection,heldSwitchKey);
                if(heldSwitchModifier!=0)ok=keyUp(switchConnection,heldSwitchModifier)&&ok;
            }else if(heldSwitchModifier!=0)ok=false;
        }catch(RuntimeException e){ok=false;}
        finally{heldSwitchKey=0;heldSwitchModifier=0;switchPhase=0;switchConnection=null;}
        return ok;
    }
    private void finishFlowTask(){flowBoundary=true;flowNextTask(true);}
    private void flowAdvanceClock(){
        if(!active||!flowMode)return;
        long now=SystemClock.elapsedRealtime();
        if(!paused&&!flowWaiting&&flowRestEnd==0){long elapsed=Math.max(0,now-flowLastTick);long overdue=Math.max(0,elapsed-flowClock.switchLeft);
            flowClock.advance(elapsed);switchGraceUsed=Math.min(90000,switchGraceUsed+Math.min(90000,overdue));flowSession.advance(elapsed);}
        flowLastTick=now;
    }
    private void warmAfterBreak(){
        if(flowMode&&flowTasks!=null){for(FlowTask t:flowTasks)t.readingPace.afterBreak();}
        else if(readingPace!=null)readingPace.afterBreak();
    }
    private void flowContinue(){
        if(!active||!flowMode||paused)return;
        if(flowWaiting){
            FlowTask t=flowTasks.get(flowIndex);t.initialized=true;
            if(t.excel)flowExcelUsed=true;else if(t.document)flowDocumentUsed=true;else flowCodeUsed=true;
            flowWaiting=false;flowLastTick=SystemClock.elapsedRealtime();
        }else if(flowRestEnd!=0){flowRestEnd=0;flowClock.rested();warmAfterBreak();flowLastTick=SystemClock.elapsedRealtime();}
        handler.removeCallbacks(typeNext);schedule(1200);updatePanel();
    }
    private String flowUpcoming(){
        if(excelMode){org.json.JSONObject cell=excelCells.optJSONObject(excelCell);return cell==null?"":cell.optString("value","");}
        int end=config.code.indexOf('\n',position);
        return config.code.substring(position,end<0?config.code.length():end);
    }
    private boolean flowSectionEnd(){
        if(documentMode)return true;
        if(!excelMode)return FlowStyle.codeBoundary(config.code,position);
        if(excelCell==0||excelCell>=excelCells.length())return true;
        String previous=excelCells.optJSONObject(excelCell-1).optString("address","").replaceAll("[A-Z]","");
        String next=excelCells.optJSONObject(excelCell).optString("address","").replaceAll("[A-Z]","");
        return !previous.equals(next);
    }
    private boolean flowBeforeInput(InputConnection c){
        if(!flowMode)return false;
        flowAdvanceClock();
        if(pendingFlowSwitch>=0){performFlowSwitch();return true;}
        if(flowSwitching)flowSwitching=false;
        if(flowWaiting){updatePanel();return true;}
        if(flowRestEnd!=0){
            if(SystemClock.elapsedRealtime()<flowRestEnd){schedule(250);return true;}
            flowRestEnd=0;flowClock.rested();warmAfterBreak();flowLastTick=SystemClock.elapsedRealtime();
        }
        if(flowReviewStep>=0){
            boolean up=flowReviewStep<flowReviewCount;
            boolean ok;
            if(excelMode){
                // Each arrow is bracketed by Scroll Lock so no lock is left on while waiting.
                boolean locked=key(c,KeyEvent.KEYCODE_SCROLL_LOCK,0),unlocked;
                try{ok=locked&&key(c,up?KeyEvent.KEYCODE_DPAD_UP:KeyEvent.KEYCODE_DPAD_DOWN,0);}
                finally{unlocked=key(c,KeyEvent.KEYCODE_SCROLL_LOCK,0);}
                ok=ok&&unlocked;
            }else ok=modifiedKey(c,KeyEvent.KEYCODE_CTRL_LEFT,up?KeyEvent.KEYCODE_DPAD_UP:KeyEvent.KEYCODE_DPAD_DOWN,KeyEvent.META_CTRL_ON);
            if(!ok){stop("Review interrupted - check PC position before restarting");return true;}
            flowReviewStep++;
            if(flowReviewStep>=flowReviewCount*2){flowReviewStep=-1;flowClock.reviewLeft=flowStyle.reviewInterval();schedule(1000);}
            else schedule(flowReviewStep==flowReviewCount?readingPace.reviewPause():readingPace.reviewStep());
            return true;
        }
        if(!flowBoundary||wrongPending||correctNext)return false;
        if(flowClock.breakLeft==0){
            flowRestEnd=SystemClock.elapsedRealtime()+flowClock.restLength();schedule(250);updatePanel();return true;
        }
        if(flowClock.switchLeft==0&&(!finishSection||FlowStyle.switchAllowed(flowSectionEnd(),switchGraceUsed,90000))){
            int before=flowIndex;flowNextTask(false);if(!active||pendingFlowSwitch>=0||before!=flowIndex)return true;
        }
        if(flowClock.reviewLeft==0){
            boolean review=getSharedPreferences("flow",MODE_PRIVATE).getBoolean("review",true);
            if(review&&!documentMode&&FlowClock.reviewAllowed(excelMode,flowCompletedRow,line-1)){
                flowReviewStep=0;flowReviewCount=flowStyle.reviewDistance();schedule(readingPace.reviewStep());return true;
            }
            flowClock.reviewLeft=flowStyle.reviewInterval();
        }
        flowBoundary=false;
        long thinking=flowStyle.boundary(flowSectionEnd());
        if(thinking>0){schedule(thinking);return true;}
        return false;
    }

    private boolean active, paused, inputReady;
    private long deadline, pausedAt, dueAt;
    private int position, line, cycle;
    private String message = "Open spacedesk and activate its keyboard input.";
    private Config config;
    private TypingRhythm rhythm;
    private TypingMistakes mistakes;
    private boolean wrongPending, correctNext;
    private InputConnection correctionConnection;
    private boolean cleanIndent;
    private boolean excelMode;
    private org.json.JSONArray excelCells;
    private int excelCell, excelStage, excelChar;
    private String excelValue;
    private boolean excelText;
    private ExcelNavigation excelNavigation;
    private ExcelPacing excelPacing;
    private String previousExcelRow="1";
    private void excelNext(InputConnection connection) throws Exception {
        if (wrongPending) {
            if (!recoverPending()) { stop("Correction interrupted; inspect Excel."); return; }
            schedule(mistakes.retypeDelay()); return;
        }
        org.json.JSONObject cell = excelCells.getJSONObject(excelCell);
        if (excelStage == 0) {
            ExcelNavigation.Move move=excelNavigation.toward(cell.getString("address"));
            if(move!=ExcelNavigation.Move.NONE) {
                int code=switch(move) {
                    case UP -> KeyEvent.KEYCODE_DPAD_UP;
                    case DOWN -> KeyEvent.KEYCODE_DPAD_DOWN;
                    case LEFT -> KeyEvent.KEYCODE_DPAD_LEFT;
                    case RIGHT -> KeyEvent.KEYCODE_DPAD_RIGHT;
                    default -> throw new IllegalStateException();
                };
                if(!key(connection,code,0)) throw new Exception();
                excelNavigation.accepted(move);
                schedule(excelPacing.arrowDelay()); return;
            }
            excelStage=2;
            String row=cell.getString("address").replaceAll("[A-Z]","");
            boolean changed=!row.equals(previousExcelRow);
            previousExcelRow=row;
            schedulePaced(excelPacing.beforeCell(changed)+readingPace.beforeCell(cell.getString("value"),!cell.getBoolean("text"))); return;
        }
        if (excelStage == 2) {
            excelText=cell.getBoolean("text");
            excelValue=(excelText ? "'" : "")+cell.getString("value");
            excelChar=0;
            rhythm=new TypingRhythm(excelValue,config.charMillis,config.lineSeconds,true,new java.util.Random());
            excelStage=3;
        }
        if (excelChar < excelValue.length()) {
            char c=excelValue.charAt(excelChar);
            if (excelText && excelChar>1 && c < 128 && config.mistakes && !correctNext) {
                char wrong=mistakes.replacement(c);
                if(wrong!=0) {
                    if(!sendCharacter(connection,String.valueOf(wrong))) throw new Exception();
                    wrongPending=true; correctionConnection=connection; schedule(mistakes.noticeDelay()); return;
                }
            }
            int width=Character.charCount(excelValue.codePointAt(excelChar));
            boolean sent;
            if(c=='\n') {
                boolean down=keyDown(connection,KeyEvent.KEYCODE_ALT_LEFT,KeyEvent.META_ALT_ON);
                try { sent=down && key(connection,KeyEvent.KEYCODE_ENTER,KeyEvent.META_ALT_ON); }
                finally { keyUp(connection,KeyEvent.KEYCODE_ALT_LEFT); }
            } else if(c=='\t' || c>126) {
                sent=connection.commitText(excelValue.substring(excelChar,excelChar+width),1);
            } else sent=sendCharacter(connection,String.valueOf(c));
            if(!sent) throw new Exception();
            long delay=readingPace.characterDelay(rhythm.delayAfter(excelChar),!excelText,flowMode&&flowClock.breakLeft<300000);
            if(excelText)delay+=readingPace.punctuationPause(c,false);
            excelChar+=width;
            correctNext=false; schedulePaced(delay); return;
        }
        // Tab commits and moves right without relying on Ctrl being forwarded.
        // At the worksheet's final column, Shift+Tab moves left instead.
        ExcelNavigation.Move committedMove=excelNavigation.commitMove();
        boolean committed=committedMove==ExcelNavigation.Move.RIGHT
                ? key(connection,KeyEvent.KEYCODE_TAB,0)
                : chord(connection,KeyEvent.KEYCODE_TAB,KeyEvent.META_SHIFT_ON);
        if(!committed) throw new Exception();
        excelNavigation.accepted(committedMove);
        if(flowMode){
            flowCompletedRow=Math.max(flowCompletedRow,Integer.parseInt(cell.getString("address").replaceAll("[A-Z]","")));
            flowBoundary=true;
        }
        excelCell++; excelStage=0;
        if(excelCell==excelCells.length()){if(flowMode)finishFlowTask();else taskFinished("Values sent - review the destination sheet");return;}
        line=excelCell+1;
        schedule(Math.max(400,excelPacing.arrowDelay())+readingPace.checkingPause());
    }

    private final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { stop("Stopped: screen locked"); }
    };

    public record Config(String code, int minutes, int lineSeconds, int charMillis, boolean repeat, boolean indent, boolean commit, boolean varied, boolean mistakes, int startLine) { }
    public static Config readSettings(SharedPreferences prefs) {
        try {
            int minutes = Integer.parseInt(prefs.getString("minutes", "10"));
            int lineSeconds = Integer.parseInt(prefs.getString("lineSeconds", "2"));
            int charMillis = Integer.parseInt(prefs.getString("charMillis", "80"));
            if (minutes < 0 || lineSeconds < 0 || charMillis < 20)
                throw new IllegalArgumentException("Use 0 or more minutes/line seconds, and at least 20 milliseconds per character.");
            int startLine = Integer.parseInt(prefs.getString("startLine", "1"));
            boolean commit = prefs.getBoolean("commit", false) || ImportCompatibility.needsDirectText(prefs.getString("code", CodeSamples.CODE[0]));
            String code = SourceText.fromLine(SourceText.normalize(prefs.getString("code", CodeSamples.CODE[0])), startLine);
            return new Config(code, minutes, lineSeconds, charMillis,
                    prefs.getBoolean("repeat", false), prefs.getBoolean("indent", true), commit, prefs.getBoolean("varied", true), prefs.getBoolean("mistakes", false), startLine);
        } catch (NumberFormatException e) { throw new IllegalArgumentException("Enter whole numbers for all timing fields."); }
    }
    @Override public void onCreate() {
        super.onCreate();
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF), Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
    }
    @Override public boolean onEvaluateFullscreenMode() { return false; }
    @Override public View onCreateInputView() {
        LinearLayout panel = new LinearLayout(this); keyboardPanel=panel; panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(12), dp(8), dp(12), dp(12)); panel.setBackgroundColor(Color.rgb(235, 243, 237));
        status = new TextView(this); status.setTextColor(Color.rgb(30, 49, 42)); status.setTextSize(15); panel.addView(status);
        liveSpeed=PaceControls.saved(this);
        LinearLayout controls = new LinearLayout(this); panel.addView(controls);
        start = button(controls, "Start", this::begin);
        pause = button(controls, "Pause", this::togglePause);
        button(controls, "Stop", () -> stop("Stopped by you"));
        button(controls, "Keyboard", () -> { stop("Stopped: keyboard switch"); ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showInputMethodPicker(); });
        PaceControls.add(this,panel,this::changePace);
        scheduleButton=new Button(this);scheduleButton.setText("Schedule start");scheduleButton.setAllCaps(false);panel.addView(scheduleButton);
        scheduleOptions=new LinearLayout(this);scheduleOptions.setOrientation(LinearLayout.VERTICAL);scheduleOptions.setVisibility(View.GONE);panel.addView(scheduleOptions);
        TimePicker picker=new TimePicker(this);picker.setIs24HourView(android.text.format.DateFormat.is24HourFormat(this));
        SharedPreferences schedulePrefs=getSharedPreferences("typingSchedule",MODE_PRIVATE);
        java.util.Calendar now=java.util.Calendar.getInstance();now.add(java.util.Calendar.MINUTE,5);
        picker.setHour(schedulePrefs.getInt("hour",now.get(java.util.Calendar.HOUR_OF_DAY)));
        picker.setMinute(schedulePrefs.getInt("minute",now.get(java.util.Calendar.MINUTE)));
        scheduleOptions.addView(picker);
        TextView hint=new TextView(this);hint.setText("Device local time. A past time means tomorrow. Keep spacedesk open, device unlocked and destination focused. Stop cancels; locking or closing the keyboard cancels. The schedule is one-time.");
        scheduleOptions.addView(hint);
        Button arm=new Button(this);arm.setText("Arm scheduled start");scheduleOptions.addView(arm);
        scheduleButton.setOnClickListener(v->scheduleOptions.setVisibility(scheduleOptions.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE));
        arm.setOnClickListener(v->{
            if(active||!connected())return;
            schedulePrefs.edit().putInt("hour",picker.getHour()).putInt("minute",picker.getMinute()).apply();
            scheduledAt=TypingSchedule.next(System.currentTimeMillis(),picker.getHour(),picker.getMinute(),java.util.TimeZone.getDefault());
            scheduleOptions.setVisibility(View.GONE);
            handler.removeCallbacks(scheduledTick);handler.post(scheduledTick);updatePanel();
        });
        Button testSleep=button(controls,"Send sleep hotkey",()->{
            if(active||sleepAt!=0||scheduledAt!=0||!connected())return;
            sleepTesting=true;sleepConnection=getCurrentInputConnection();sleepAt=SystemClock.elapsedRealtime()+10000;sleepStage=0;handler.post(sleepTick);updatePanel();
        });
        cancelSleep=new Button(this);cancelSleep.setText("Cancel sleep");cancelSleep.setVisibility(View.GONE);
        cancelSleep.setOnClickListener(v->stop("Sleep cancelled - session remains stopped"));panel.addView(cancelSleep);
        switchNow=button(controls,"Switch next",()->{
            if(active&&flowMode&&!paused&&!flowWaiting&&flowRestEnd==0&&pendingFlowSwitch<0){
                flowClock.switchLeft=0;switchGraceUsed=90000;updatePanel();
            }
        });
        flowAction=new Button(this);flowAction.setAllCaps(false);flowAction.setVisibility(View.INVISIBLE);
        flowAction.setOnClickListener(v->flowContinue());panel.addView(flowAction);
        Button settings = new Button(this); settings.setText("Code & timing settings"); settings.setAllCaps(false);
        settings.setOnClickListener(view -> { stop("Stopped: settings opened"); startActivity(new Intent(this, TypingActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); });
        panel.addView(settings); DriftTheme.apply(this,panel); updatePanel(); return panel;
    }
    private Button button(LinearLayout row, String label, Runnable action) {
        Button b = new Button(this); b.setText(label); b.setTextSize(13); b.setAllCaps(false); b.setOnClickListener(v -> action.run());
        row.addView(b, new LinearLayout.LayoutParams(0, dp(52), 1)); return b;
    }
    @Override public void onStartInput(EditorInfo info, boolean restarting) {
        inputReady = false; // Never send a pending correction into a newly focused input.
        super.onStartInput(info, restarting);
        stop("Input changed. Press Start only when the PC editor is focused.");
        inputReady = info != null && TARGET.equals(info.packageName);
        updatePanel();
    }
    @Override public void onStartInputView(EditorInfo info,boolean restarting){super.onStartInputView(info,restarting);if(keyboardPanel!=null)DriftTheme.apply(this,keyboardPanel);}
    @Override public void onFinishInput() { inputReady = false; stop("Input closed"); super.onFinishInput(); }
    @Override public void onFinishInputView(boolean finishingInput) { stop("Stopped: typing panel closed"); super.onFinishInputView(finishingInput); }
    @Override public void onDestroy() { stop("Keyboard disconnected"); unregisterReceiver(screenOff); super.onDestroy(); }

    private boolean connected() {
        EditorInfo editor = getCurrentInputEditorInfo();
        return inputReady && editor != null && TARGET.equals(editor.packageName) && getCurrentInputConnection() != null
                && ((PowerManager) getSystemService(POWER_SERVICE)).isInteractive()
                && !((KeyguardManager) getSystemService(KEYGUARD_SERVICE)).isKeyguardLocked();
    }
    private void begin() { begin(false); }
    private void begin(boolean scheduled) {
        if(ScheduledStop.expired(this)){stop("Scheduled stop time reached. Clear or change it in settings.");return;}
        if (active || sleepAt!=0) return;
        documentMode=false;workComplete=false;liveSpeed=PaceControls.saved(this);pacePending=false;
        scheduledAt=0;handler.removeCallbacks(scheduledTick);
        if(scheduleOptions!=null)scheduleOptions.setVisibility(View.GONE);
        if (!connected()) { stop("Activate spacedesk's keyboard input first."); return; }
        flowMode=getSharedPreferences("typing",MODE_PRIVATE).getBoolean("flowMode",false);
        String sleepPrefs=flowMode?"flow":getSharedPreferences("typing",MODE_PRIVATE).getBoolean("excelMode",false)?"excel":"typing";
        sleepEnabled=getSharedPreferences(sleepPrefs,MODE_PRIVATE).getBoolean("sleepHotkeyEnabled",false);
        if(flowMode){
            try{startFlow();}catch(Exception e){stop("Cannot start Flow: "+e.getMessage());return;}
            if(ScrollService.instance!=null)ScrollService.instance.stopSession("Flow typing started");
            active=true;paused=false;long initial=scheduled?0:1500;
            handler.post(heartbeat);schedule(initial);updatePanel();return;
        }
        try {
            excelMode=getSharedPreferences("typing",MODE_PRIVATE).getBoolean("excelMode",false);
            if(excelMode){
                SharedPreferences p=getSharedPreferences("excel",MODE_PRIVATE);
                ExcelActivity.applyRelaxedDefaults(p);
                excelCells=new org.json.JSONArray(p.getString("cells","[]"));
                if(excelCells.length()==0) throw new IllegalArgumentException("Choose an Excel sheet first.");
                int speed=Integer.parseInt(p.getString("charMillis","80")), delay=Integer.parseInt(p.getString("lineSeconds","2"));
                if(speed<20 || delay<0) throw new IllegalArgumentException("Use at least 20 ms per character and nonnegative cell pauses.");
                int minutes=Integer.parseInt(p.getString("minutes","0"));
                if(minutes<0)throw new IllegalArgumentException("Session minutes must be 0 or greater.");
                config=new Config("Excel",minutes,delay,speed,false,false,false,true,p.getBoolean("mistakes",false),1);
                excelCell=0;excelStage=0;excelNavigation=new ExcelNavigation();previousExcelRow="1";
                excelPacing=new ExcelPacing(Integer.parseInt(p.getString("navigationMillis","450")),delay,Integer.parseInt(p.getString("rowSeconds","3")),p.getBoolean("readingBreaks",true),new java.util.Random());
            } else config = readSettings(getSharedPreferences("typing", MODE_PRIVATE));
        } catch(org.json.JSONException e){stop("Reload the Excel workbook.");return;}

        catch (IllegalArgumentException e) { stop(e.getMessage()); return; }
        if (ScrollService.instance != null) ScrollService.instance.stopSession("Switched to code typing");
        readingPace=new ReadingPace(new java.util.Random());preparedLinePosition=-1;
        active = true; paused = false; cleanIndent = false; position = 0; line = config.startLine; cycle = 1;
        wrongPending = false; correctNext = false; correctionConnection = null;
        mistakes = new TypingMistakes(new java.util.Random());
        rhythm = new TypingRhythm(config.code, config.charMillis, config.lineSeconds, config.varied, new java.util.Random());
        deadline = config.minutes == 0 ? 0 : SystemClock.elapsedRealtime() + config.minutes * 60000L;
        long initialDelay=scheduled?0:1500;
        dueAt = SystemClock.elapsedRealtime() + initialDelay;
        message = "Starting in 1.5 seconds • keep the PC editor focused";
        handler.post(heartbeat); handler.postDelayed(typeNext, initialDelay); updatePanel();
    }
    private void togglePause() {
        if(switchPhase!=0){stop("Stopped during app switch; check PC focus before restarting");return;}
        if (!active) return;
        long now = SystemClock.elapsedRealtime();
        if (paused) {
            if (!connected()) { stop("Input disconnected. Check the editor before restarting."); return; }
            long duration = now - pausedAt;
            if(duration>=30000)warmAfterBreak();
            if (deadline != 0) deadline += duration;
            dueAt += duration;
            if(flowMode){flowLastTick=now;if(flowRestEnd!=0)flowRestEnd+=duration;}
            paused = false;
            handler.postDelayed(typeNext, Math.max(1, dueAt - now));
        } else {
            if (!recoverPending()) { stop("Correction interrupted; check the final character in your editor."); return; }
            flowAdvanceClock();pausedAt = now; paused = true; handler.removeCallbacks(typeNext);
        }
        updatePanel();
    }
    private final Runnable heartbeat = new Runnable() {
        @Override public void run() {
            if(ScheduledStop.expired(CodeKeyboard.this)){finishWithSleep("Scheduled stop time reached",true);return;}
            if (!active) return;
            if (!connected()) { stop("Stopped: spacedesk input disconnected"); return; }
            if (expired()) { timerFinished(); return; }
            flowAdvanceClock(); updatePanel(); handler.postDelayed(this, 200);
        }
    };
    private boolean expired() { flowAdvanceClock();return flowMode?flowSession!=null&&flowSession.expired():deadline != 0 && (paused ? pausedAt : SystemClock.elapsedRealtime()) >= deadline; }
    private final Runnable typeNext = new Runnable() {
        @Override public void run() {
            if(ScheduledStop.expired(CodeKeyboard.this)){finishWithSleep("Scheduled stop time reached",true);return;}
            if (!active || paused) return;
            if (!connected()) { stop("Stopped: spacedesk input disconnected"); return; }
            if (expired()) { timerFinished(); return; }
            if(workComplete)return;
            pacePending=false;
            try {
                InputConnection connection = getCurrentInputConnection();
                if(flowBeforeInput(connection))return;
                if(excelMode){try{excelNext(connection);}catch(Exception e){stop("Excel input failed; inspect the current cell before restarting.");}return;}
                if (wrongPending) {
                    if (!recoverPending()) { stop("Correction interrupted; check the final character in your editor."); return; }
                    schedule(mistakes.retypeDelay());
                    return;
                }
                if (cleanIndent) {
                    // Only after our own Enter: clear the fresh line's automatically inserted indentation.
                    if (!chord(connection, KeyEvent.KEYCODE_MOVE_HOME, KeyEvent.META_SHIFT_ON) || !key(connection, KeyEvent.KEYCODE_FORWARD_DEL, 0)) {
                        stop("Input rejected; inspect the last line before restarting."); return;
                    }
                    cleanIndent = false;
                }
                if(config.varied && preparedLinePosition!=position && (position==0||config.code.charAt(position-1)=='\n')){
                    int end=config.code.indexOf('\n',position);
                    preparedLinePosition=position;
                    schedulePaced(readingPace.beforeLine(config.code.substring(position,end<0?config.code.length():end)));return;
                }
                char c = config.code.charAt(position);
                if (config.mistakes && !correctNext) {
                    char wrong = mistakes.replacement(c);
                    if (wrong != 0) {
                        if (!sendCharacter(connection, String.valueOf(wrong))) { stop("Input rejected; inspect the last character."); return; }
                        wrongPending = true; correctionConnection = connection;
                        schedule(mistakes.noticeDelay());
                        return;
                    }
                }
                boolean sent;
                int width = Character.charCount(config.code.codePointAt(position));
                if (c == '\n') {
                    sent = (documentMode || key(connection, KeyEvent.KEYCODE_ESCAPE, 0)) && key(connection, KeyEvent.KEYCODE_ENTER, 0);
                } else if (c == '\t') {
                    sent = config.commit ? connection.commitText("\t", 1) : key(connection, KeyEvent.KEYCODE_TAB, 0);
                } else {
                    sent = sendCharacter(connection, config.code.substring(position, position + width));
                }
                if (!sent) { stop("spacedesk rejected input. Try the compatibility option in settings."); return; }
                long wait = rhythm.delayAfter(position);
                if(config.varied){
                    wait=readingPace.characterDelay(wait,false,flowMode&&flowClock.breakLeft<300000)+readingPace.punctuationPause(c,!documentMode);
                    if(c=='\n')wait+=readingPace.checkingPause();
                }
                correctNext = false;
                position += width;
                if (c == '\n') { line++; cleanIndent = config.indent; if(flowMode)flowBoundary=true; }
                if (position == config.code.length()) {
                    if (!config.repeat) { if(flowMode)finishFlowTask();else taskFinished("Code sent • check the result in PyCharm"); return; }
                    // Separate copies even when the selected file has no trailing newline.
                    if (c != '\n' && !(key(connection, KeyEvent.KEYCODE_ESCAPE, 0) && key(connection, KeyEvent.KEYCODE_ENTER, 0))) {
                        stop("Input rejected at repeat boundary"); return;
                    }
                    cleanIndent = config.indent;
                    position = 0; preparedLinePosition=-1;line = config.startLine; cycle++;
                }
                message = "Typing";
                schedulePaced(wait);
            } catch (RuntimeException e) { stop("Input failed. Check the editor before restarting."); }
        }
    };
    private void schedulePaced(long wait){schedule(PaceControls.scale(flowMode?flowStyle.pace(wait):wait,liveSpeed));pacePending=true;}
    private void changePace(int oldSpeed,int speed){
        oldSpeed=liveSpeed;liveSpeed=speed;
        if(active&&pacePending){
            long now=paused?pausedAt:SystemClock.elapsedRealtime();
            dueAt=now+Math.max(1,Math.round(Math.max(0,dueAt-now)*(double)oldSpeed/speed));
            handler.removeCallbacks(typeNext);
            if(!paused)handler.postDelayed(typeNext,Math.max(1,dueAt-now));
        }
    }
    private void schedule(long wait) {
        pacePending=false;
        dueAt = SystemClock.elapsedRealtime() + wait;
        handler.postDelayed(typeNext, wait);
    }
    private boolean sendCharacter(InputConnection connection, String text) {
        if(ScheduledStop.expired(this))return false;
        if (config.commit) return connection.commitText(text, 1);
        KeyEvent[] events = keyMap.getEvents(text.toCharArray());
        if (events == null) return false;
        for (KeyEvent event : events) if (!connection.sendKeyEvent(event)) return false;
        return true;
    }
    private boolean recoverPending() {
        if (!wrongPending) return true;
        if(ScheduledStop.expired(this)){wrongPending=false;correctionConnection=null;return false;}
        boolean recovered = false;
        try {
            if (connected() && getCurrentInputConnection() == correctionConnection)
                recovered = key(correctionConnection, KeyEvent.KEYCODE_DEL, 0);
        } catch (RuntimeException ignored) { }
        // Do not retry a failed deletion: its delivery may be uncertain.
        wrongPending = false; correctionConnection = null; correctNext = true;
        return recovered;
    }
    private boolean key(InputConnection connection, int code, int meta) {
        if(ScheduledStop.expired(this))return false;
        long now = SystemClock.uptimeMillis();
        boolean down = connection.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0, meta, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD, android.view.InputDevice.SOURCE_KEYBOARD));
        boolean up = connection.sendKeyEvent(new KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, code, 0, meta, KeyCharacterMap.VIRTUAL_KEYBOARD, 0, KeyEvent.FLAG_SOFT_KEYBOARD, android.view.InputDevice.SOURCE_KEYBOARD));
        return down && up;
    }
    private boolean keyDown(InputConnection connection,int code,int meta) {
        if(ScheduledStop.expired(this))return false;
        long now=SystemClock.uptimeMillis();
        return connection.sendKeyEvent(new KeyEvent(now,now,KeyEvent.ACTION_DOWN,code,0,meta,KeyCharacterMap.VIRTUAL_KEYBOARD,0,KeyEvent.FLAG_SOFT_KEYBOARD,android.view.InputDevice.SOURCE_KEYBOARD));
    }
    private boolean keyUp(InputConnection connection,int code) {
        long now=SystemClock.uptimeMillis();
        return connection.sendKeyEvent(new KeyEvent(now,now,KeyEvent.ACTION_UP,code,0,0,KeyCharacterMap.VIRTUAL_KEYBOARD,0,KeyEvent.FLAG_SOFT_KEYBOARD,android.view.InputDevice.SOURCE_KEYBOARD));
    }
    private boolean chord(InputConnection c, int code, int meta) {
        long now = SystemClock.uptimeMillis();
        boolean down = c.sendKeyEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT, 0, meta));
        boolean body = down && key(c, code, meta);
        boolean up = c.sendKeyEvent(new KeyEvent(now, SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, KeyEvent.KEYCODE_SHIFT_LEFT, 0, 0));
        return body && up;
    }
    private void stop(String reason) {
        if(sleepHotkey!=null)sleepHotkey.cancel();
        if(!releaseSwitchKeys())reason+=" - check released modifier keys on PC";
        if (!recoverPending()) reason += " • correction interrupted; check the final character";
        sleepAt=0;sleepStage=0;scheduledAt=0;active = false; paused = false; handler.removeCallbacksAndMessages(null); message = reason; updatePanel();
    }
    private void updatePanel() {
        if (status == null) return;
        String text = message;
        if (active) {
            long left = deadline == 0 ? -1 : Math.max(0, (deadline - (paused ? pausedAt : SystemClock.elapsedRealtime()) + 999) / 1000);
            text = (paused ? "Paused" : wrongPending || correctNext ? "Correcting" : "Typing") + " • line " + line + " • copy " + cycle + " • "
                    + (left < 0 ? "no time limit" : String.format(Locale.getDefault(), "%d:%02d left", left / 60, left % 60));
        } else if (!inputReady) text = message + " • activate keyboard input inside spacedesk. Use Keyboard for normal typing.";
        if(active && excelMode) text=(paused?"Paused":"Excel")+" - cell "+Math.min(excelCell+1,excelCells.length())+" / "+excelCells.length()
                +" · "+(deadline==0?"No time limit":SessionCountdown.display(Math.max(0,deadline-(paused?pausedAt:SystemClock.elapsedRealtime())))+" left");
        if(active&&flowMode){
            text="Flow · "+flowTasks.get(flowIndex).name+" · "+(excelMode?"cell "+(excelCell+1)+"/"+excelCells.length():"line "+line);
            text+="\nSession: "+(flowSession.limited()?SessionCountdown.display(flowSession.remaining())+" active time left":"unlimited");
            if(flowWaiting)text+=flowTasks.get(flowIndex).initialized
                ? "\nCheck the PC is in "+(excelMode?"Excel":documentMode?"Word":"PyCharm")+" with this task's existing destination and caret preserved, then tap Destination ready. Switch manually if the shortcut was not forwarded."
                : "\nPrepare a NEW blank "+(excelMode?"Excel sheet with only A1 selected":documentMode?"Word document":"PyCharm file")+", then tap Destination ready.";
            else if(flowRestEnd!=0)text+="\nOn break · "+Math.max(0,(flowRestEnd-(paused?pausedAt:SystemClock.elapsedRealtime()))/1000)+" seconds left";
            else if(pendingFlowSwitch>=0||flowSwitching)text+="\nSwitching applications · brief settling pause";
            else if(flowReviewStep>=0)text+="\nReviewing · typing position retained";
            else if(finishSection&&flowClock.switchLeft==0)text+="\nFinishing section · switch grace "+SessionCountdown.display(Math.max(0,90000-switchGraceUsed));
            else text+="\nSwitch in "+SessionCountdown.display(flowClock.switchLeft)+" · break in "+SessionCountdown.display(flowClock.breakLeft);
            if(paused)text="Paused · "+text;
        }
        if(switchNow!=null){switchNow.setVisibility(active&&flowMode?View.VISIBLE:View.GONE);switchNow.setEnabled(!paused&&!flowWaiting&&flowRestEnd==0&&pendingFlowSwitch<0&&!workComplete);}
        if(flowAction!=null){
            flowAction.setVisibility(active&&flowMode&&(flowWaiting||flowRestEnd!=0)?View.VISIBLE:View.INVISIBLE);
            flowAction.setText(flowWaiting?"Destination ready":"Resume now");flowAction.setEnabled(!paused);
        }
        if(active&&workComplete)text+="\nAll tasks finished - waiting for timer; Stop cancels pending sleep.";
        if(sleepAt!=0)text=sleepStage==0?(sleepTesting?"Ctrl+Alt+F9 in (may sleep PC) ":"Session ended\nSleep hotkey in ")+Math.max(0,(sleepAt-SystemClock.elapsedRealtime()+999)/1000)+" seconds":message;
        if(cancelSleep!=null)cancelSleep.setVisibility(sleepAt!=0?View.VISIBLE:View.GONE);
        if(scheduledAt!=0){
            long seconds=Math.max(0,(scheduledAt-System.currentTimeMillis()+999)/1000);
            text="Scheduled "+android.text.format.DateFormat.format("EEE HH:mm",scheduledAt)+" - starts in "+seconds+" seconds. Stop cancels.";
        }
        if(scheduleButton!=null)scheduleButton.setEnabled(!active && sleepAt==0 && inputReady);
        if(ScheduledStop.deadline(this)>0)text+="\n"+ScheduledStop.label(this);
        status.setText(text); start.setEnabled(!active && sleepAt==0 && scheduledAt==0 && inputReady); pause.setEnabled(active); pause.setText(paused ? "Resume" : "Pause");
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
