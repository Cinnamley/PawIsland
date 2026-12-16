package com.cinnamley.pawisland;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.session.MediaController;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

public final class MainActivity extends Activity {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private static final int PICK_LRC=20,NOTIFICATIONS=21,AUDIO=22;
    private static final String[] TABS={"Vị trí","Giao diện","Nhạc & lời"};
    private final TextView[] tabs=new TextView[3];
    private final View[] marks=new View[3];
    private final LinearLayout[] panels=new LinearLayout[3];
    private final java.util.Map<String,Switch> options=new java.util.HashMap<>();
    private final java.util.Map<String,TextView[]> choices=new java.util.HashMap<>();
    private TextView playerButton,updateButton;
    private TextView startButton,mediaStatus,timingStatus,audioStatus,importStatus;
    private IslandView preview;
    private SharedPreferences placement,island;
    private Switch spectrum;
    private Media media;
    private String importKey="";
    private boolean resumed;
    private int selected;
    private final Runnable hideGuide=()->IslandService.settingsVisible(true);
    private final Runnable tick=new Runnable(){
        @Override public void run(){
            if(!resumed)return;
            refresh();
            if(updateButton!=null){
                Updates.check(MainActivity.this,false);
                updateButton.setText(Updates.label());
            }
            handler.postDelayed(this,500);
        }
    };
    private int dp(int n){return Ui.dp(this,n);}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        if(state!=null)importKey=state.getString("importKey","");
        media=new Media(this);
        placement=getSharedPreferences("placement",MODE_PRIVATE);
        island=getSharedPreferences("island",MODE_PRIVATE);
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);scroll.setBackground(new android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{0xa0081019,0xd6080c13,0xe207090f}));
        scroll.setVerticalScrollBarEnabled(false);
        if(Build.VERSION.SDK_INT>=30){
            scroll.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        LinearLayout page=Ui.column(this);
        page.setPadding(0,dp(12),0,dp(28));
        int limit=Math.min(getResources().getDisplayMetrics().widthPixels,dp(560));
        scroll.addView(page,new FrameLayout.LayoutParams(limit<dp(560)?-1:limit,-2,Gravity.CENTER_HORIZONTAL));
        LinearLayout header=Ui.row(this);header.setPadding(dp(18),0,dp(20),0);
        ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.ic_paw);
        mark.setColorFilter(Ui.ACCENT);mark.setRotation(-13);header.addView(mark,dp(30),dp(30));
        Ui.gap(header,7);
        TextView brand=Ui.text(this,"PawIsland",24,Ui.INK,true);brand.setLetterSpacing(-.04f);
        brand.setSingleLine();brand.setAutoSizeTextTypeUniformWithConfiguration(14,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        brand.setMinHeight(dp(49));brand.setGravity(Gravity.CENTER_VERTICAL);Ui.fill(header,brand);
        startButton=Ui.button(this,"Bật đảo",this::toggleOverlay);
        startButton.setMinWidth(dp(106));startButton.setMaxWidth(limit/2);
        startButton.setCompoundDrawablePadding(dp(7));
        header.addView(startButton);page.addView(header);
        Ui.gap(page,17);
        preview=new IslandView(this,true,null);
        page.addView(preview,new LinearLayout.LayoutParams(-1,dp(194)));
        Ui.gap(page,12);
        LinearLayout tabRow=Ui.row(this);tabRow.setPadding(dp(14),0,dp(14),0);
        tabRow.setGravity(Gravity.BOTTOM);page.addView(tabRow);
        for(int i=0;i<tabs.length;i++){
            int n=i;
            LinearLayout item=Ui.column(this);
            TextView t=Ui.button(this,TABS[i],()->select(n));
            t.setTextSize(15);t.setPadding(0,dp(6),0,dp(6));tabs[i]=t;item.addView(t);
            marks[i]=new View(this);
            LinearLayout.LayoutParams line=new LinearLayout.LayoutParams(dp(26),dp(2));
            line.gravity=Gravity.CENTER_HORIZONTAL;item.addView(marks[i],line);Ui.fill(tabRow,item);
        }
        Ui.gap(page,6);
        for(int i=0;i<panels.length;i++){
            panels[i]=Ui.column(this);
            panels[i].setPadding(dp(22),dp(6),dp(22),0);page.addView(panels[i]);
        }
        positionPanel(panels[0]);appearancePanel(panels[1]);mediaPanel(panels[2]);
        if(Updates.enabled(this)){
            LinearLayout panel=panels[0];
            section(panel,"Cập nhật");
            Switch auto=option(panel,"Tự kiểm tra","Mỗi 30 phút khi ứng dụng đang chạy.",placement.getBoolean("updateCheck",true));
            auto.setOnCheckedChangeListener((v,on)->placement.edit().putBoolean("updateCheck",on).apply());
            Switch wifi=option(panel,"Tự tải qua Wi-Fi","Chỉ dùng Wi-Fi không tính phí dữ liệu.",placement.getBoolean("updateWifi",true));
            wifi.setOnCheckedChangeListener((v,on)->placement.edit().putBoolean("updateWifi",on).apply());
            updateButton=action(panel,Updates.label(),Glyph.Mark.RESET,()->Updates.check(this,true));
            if(state==null&&getIntent().getBooleanExtra("update",false))
                scroll.post(()->scroll.fullScroll(View.FOCUS_DOWN));
        }
        boolean pick=getIntent().getBooleanExtra("pickLrc",false);
        boolean correct=getIntent().getBooleanExtra("correctSong",false);
        select(state==null?pick||correct?2:0:state.getInt("tab",0));
        setContentView(scroll);
        if(state==null&&pick)scroll.post(this::pickLyrics);
        else if(state==null&&correct)scroll.post(this::correctSong);
    }
    private void select(int index){
        selected=index;
        for(int i=0;i<tabs.length;i++){
            boolean on=index==i;
            tabs[i].setSelected(on);tabs[i].setTextColor(on?Ui.ACCENT:Ui.MUTED);
            marks[i].setBackground(Ui.surface(this,on?Ui.ACCENT:0,1,0));
            panels[i].setVisibility(on?View.VISIBLE:View.GONE);
        }
    }
    private void positionPanel(LinearLayout panel){
        boolean available=Build.VERSION.SDK_INT>=28;
        Switch camera=option(panel,"Bám camera trước",IslandView.isA56()?"Galaxy A56 5G · Chạm để mở mini":"Chạm vạch dưới camera để mở mini",
            OverlayWindow.enabled(placement)&&available);
        if(!available)camera.setVisibility(View.GONE);
        LinearLayout lens=Ui.column(this),free=Ui.column(this);
        panel.addView(lens);panel.addView(free);
        Ui.gap(lens,2);
        Switch fold=option(lens,"Tự thu mini","Vuốt lên để thu ngay.",placement.getBoolean("autoFold",true));
        LinearLayout timeout=Ui.column(this);lens.addView(timeout);
        SeekBar delay=slider(timeout,"Thời gian chờ","foldSeconds",3,20,6);
        timeout.setVisibility(fold.isChecked()?View.VISIBLE:View.GONE);
        fold.setOnCheckedChangeListener((v,on)->{
            placement.edit().putBoolean("autoFold",on).apply();
            timeout.setVisibility(on?View.VISIBLE:View.GONE);
        });
        Ui.gap(lens,2);
        SeekBar trim=slider(lens,"Độ cao vòng sáng","lensTrim",-14,14,0);
        SeekBar radius=slider(lens,"Bán kính camera","lensSize",-4,5,0);
        SeekBar gap=slider(free,"Cách camera","cameraGap",0,40,0);
        SeekBar x=slider(free,"Vị trí ngang","x",0,100,50);
        SeekBar y=slider(free,"Vị trí dọc","y",0,100,0);
        SeekBar size=slider(panel,"Kích thước bảng","size",65,150,100);
        Runnable update=()->{
            lens.setVisibility(camera.isChecked()?View.VISIBLE:View.GONE);
            free.setVisibility(camera.isChecked()?View.GONE:View.VISIBLE);
        };
        update.run();
        camera.setOnCheckedChangeListener((v,on)->{
            placement.edit().putBoolean("cameraDock",on).putBoolean("a56",on).apply();
            update.run();preview.placementChanged();
        });
        action(panel,"Đặt lại vị trí và kích thước",Glyph.Mark.RESET,()->{
            camera.setChecked(available&&IslandView.isA56());gap.setProgress(0);size.setProgress(35);
            x.setProgress(50);y.setProgress(0);trim.setProgress(14);radius.setProgress(4);
            fold.setChecked(true);delay.setProgress(3);
            preview.placementChanged();
        });
    }
    private void appearancePanel(LinearLayout panel){
        slider(panel,"Độ trong suốt của nền","transparency",0,100,40);
        section(panel,"Skin nhân vật");
        choice(panel,"skin",new String[]{"Cá mập","Bông"},0);
        section(panel,"Màu đảo");
        choice(panel,"theme",Ui.THEMES,3);
        section(panel,"Bộ lọc ánh sáng");
        choice(panel,"filter",SoundScene.FILTERS,1);
        section(panel,"Wave 2D");
        choice(panel,"waveStyle",Wave2D.STYLES,0);
        hint(panel,"Bật Sóng nhạc trong Nhạc & lời. Ánh sáng bám theo từng nhịp bass.");
        Ui.rule(panel);
        preference(panel,"dance","Theo nhạc","Pet nhún theo bass khi bật Sóng nhạc.",true);
        preference(panel,"stars","Sao trên đảo","",true);
        Switch edge=option(panel,"Glow hai cạnh màn hình","Sáng ngay theo bass, kể cả khi pet đứng yên.",placement.getBoolean("edgeLight",false));
        edge.setOnCheckedChangeListener((v,on)->placement.edit().putBoolean("edgeLight",on).apply());
        slider(panel,"Độ sáng viền","glow",0,150,100);
        preference(panel,"reduced","Giảm chuyển động","Dừng hiệu ứng động, giữ lời đồng bộ.",false);
    }
    private void mediaPanel(LinearLayout panel){
        mediaStatus=action(panel,"Kết nối trình phát",Glyph.Mark.NOTE,this::mediaAccess);
        timingStatus=hint(panel,"");
        playerButton=action(panel,"",Glyph.Mark.MIX,this::choosePlayer);playerLabel();
        Ui.rule(panel);
        spectrum=option(panel,"Sóng nhạc","Wave 2D đọc sóng âm đầu ra trên máy. Android yêu cầu quyền micrô. Ứng dụng không lưu âm thanh.",
            placement.getBoolean("spectrum",false)&&hasAudio());
        spectrum.setOnCheckedChangeListener((button,on)->{
            if(on&&!hasAudio()){
                button.setChecked(false);
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},AUDIO);return;
            }
            placement.edit().putBoolean("spectrum",on).apply();
            preview.styleChanged();
        });
        audioStatus=hint(panel,"");Ui.rule(panel);
        preference(panel,"pill","Lời nổi","Chạm lời để mở toàn bài. Vuốt ngang bìa đĩa để chuyển bài.",true);
        Ui.rule(panel);
        section(panel,"Nguồn lời");
        hint(panel,"Ưu tiên tệp trên máy. Chỉ gửi thông tin bài hát đến nguồn bạn bật khi chưa có tệp.");
        Switch words=option(panel,"Lastwave","Tìm mốc từng từ. Gửi tên bài, nghệ sĩ và thời lượng đến clashgram.org.",placement.getBoolean("lastwave",false));
        words.setOnCheckedChangeListener((button,on)->placement.edit().putBoolean("lastwave",on).apply());
        Switch online=option(panel,"LRCLIB","Tìm lời theo dòng. Gửi tên bài và nghệ sĩ đến lrclib.net.",placement.getBoolean("lrclib",false));
        online.setOnCheckedChangeListener((button,on)->placement.edit().putBoolean("lrclib",on).apply());
        Ui.rule(panel);
        action(panel,"Sửa tên để tìm lời",Glyph.Mark.NOTE,this::correctSong);
        action(panel,"Nạp LRC cho bài hiện tại",Glyph.Mark.IMPORT,this::pickLyrics);
        importStatus=hint(panel,"Mỗi bài giữ một tệp UTF-8, tối đa 1,5 MB.");
        action(panel,"Thư viện LRC",Glyph.Mark.WORDS,this::library);
    }
    private void playerLabel(){
        String pkg=media.preferred();
        playerButton.setText("Ưu tiên  ·  "+(pkg.isEmpty()?"Tự động":media.label(pkg)));
    }
    private void choosePlayer(){
        java.util.List<String> packages=new java.util.ArrayList<>();
        java.util.List<String> names=new java.util.ArrayList<>();
        packages.add("");names.add("Tự động");
        String chosen=media.preferred();
        for(MediaController c:media.sessions()){
            String pkg=c.getPackageName();
            if(packages.contains(pkg))continue;
            packages.add(pkg);names.add(media.label(pkg));
        }
        if(!packages.contains(chosen)){
            packages.add(chosen);names.add(media.label(chosen)+" · Đã đóng");
        }
        new AlertDialog.Builder(this).setTitle("Ưu tiên trình phát")
            .setSingleChoiceItems(names.toArray(new String[0]),packages.indexOf(chosen),(dialog,n)->{
                island.edit().putString("player",packages.get(n)).apply();
                playerLabel();preview.refresh();dialog.dismiss();
            }).setNegativeButton("Đóng",null).show();
    }
    private EditText input(LinearLayout box,String hint,String text){
        EditText field=new EditText(this);
        field.setHint(hint);field.setSingleLine();field.setText(text);
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(240)});
        field.setContentDescription(hint);box.addView(field);return field;
    }
    void correctSong(){
        Media.Snapshot song=media.read();
        android.media.MediaMetadata info=song.info;
        String key=Media.key(song.player,info);
        if(key.isEmpty()){toast("Hãy phát một bài trước.");return;}
        if(!new LyricsStore(this).version(key).isEmpty()){
            toast("Bài này đang dùng tệp trong Thư viện LRC.");return;
        }
        SharedPreferences prefs=getSharedPreferences("lyrics",0);
        LinearLayout box=Ui.column(this);box.setPadding(dp(22),dp(8),dp(22),0);
        EditText title=input(box,"Tên bài",prefs.getString("title:"+key,Media.value(info,android.media.MediaMetadata.METADATA_KEY_TITLE)));
        EditText artist=input(box,"Nghệ sĩ",prefs.getString("artist:"+key,Media.value(info,android.media.MediaMetadata.METADATA_KEY_ARTIST)));
        AlertDialog prompt=new AlertDialog.Builder(this).setTitle("Sửa tên để tìm lời")
            .setMessage("Chỉ áp dụng cho bài này và nguồn lời bạn bật. Có thể để trống nghệ sĩ nếu chỉ biết tên kênh.")
            .setView(box).setNegativeButton("Hủy",null)
            .setNeutralButton("Tên gốc",(dialog,n)->{TrackLyrics.correct(this,key,null,null);preview.refresh();})
            .setPositiveButton("Lưu",null).show();
        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String name=title.getText().toString().trim();
            if(name.isEmpty()){title.setError("Nhập tên bài");return;}
            TrackLyrics.correct(this,key,name,artist.getText().toString().trim());
            preview.refresh();prompt.dismiss();
        });
    }
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    private void library(){
        LyricsStore store=new LyricsStore(this);
        java.util.List<String> keys=store.tracks();
        if(keys.isEmpty()){toast("Chưa có tệp LRC đã lưu.");return;}
        String[] labels=new String[keys.size()];
        for(int i=0;i<labels.length;i++)labels[i]=LyricsStore.label(keys.get(i));
        new AlertDialog.Builder(this).setTitle("Thư viện LRC · "+keys.size())
            .setItems(labels,(dialog,n)->{
                String key=keys.get(n),version=store.version(key);
                new AlertDialog.Builder(this).setTitle("Gỡ lời đã lưu?")
                    .setMessage(labels[n]+"\n\nTệp gốc trên máy vẫn được giữ. Nếu đã bật nguồn lời trực tuyến, PawIsland sẽ tìm lại khi phát bài này.")
                    .setNegativeButton("Hủy",null)
                    .setPositiveButton("Gỡ lời",(d,i)->new Thread(()->{
                        String status;
                        try{status=store.remove(key,version)?"Đã gỡ lời đã lưu.":"Tệp đã thay đổi.";}
                        catch(IOException e){status="Không thể cập nhật thư viện.";}
                        final String result=status;
                        runOnUiThread(()->{if(!isDestroyed()){toast(result);preview.refresh();}});
                    },"paw-remove").start()).show();
            }).setNegativeButton("Đóng",null).show();
    }
    private void mediaAccess(){
        new AlertDialog.Builder(this).setTitle("Kết nối trình phát")
            .setMessage("Bật quyền truy cập thông báo cho PawIsland để nhận tên bài, vị trí phát và điều khiển nhạc. Ứng dụng không đọc nội dung thông báo cá nhân.")
            .setNegativeButton("Hủy",null)
            .setPositiveButton("Mở cài đặt",(d,w)->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).show();
    }
    private TextView action(LinearLayout panel,String label,Glyph.Mark icon,Runnable callback){
        TextView t=Ui.button(this,label,callback);
        t.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        t.setPadding(0,dp(10),0,dp(10));t.setTextSize(15);
        t.setMinHeight(dp(56));
        t.setCompoundDrawables(new Glyph(icon,Ui.ACCENT,dp(20)),null,null,null);
        t.setCompoundDrawablePadding(dp(10));panel.addView(t);return t;
    }
    private TextView hint(LinearLayout panel,String message){
        TextView text=Ui.text(this,message,14,Ui.MUTED,false);
        text.setPadding(0,0,0,dp(14));text.setLineSpacing(dp(1),1);
        panel.addView(text);return text;
    }
    private void section(LinearLayout panel,String label){
        TextView t=Ui.text(this,label,16,Ui.INK,true);
        t.setPadding(0,dp(14),0,dp(9));panel.addView(t);
    }
    private void choice(LinearLayout panel,String key,String[] names,int initial){
        TextView[] group=new TextView[names.length];choices.put(key,group);
        LinearLayout row=Ui.row(this);panel.addView(row);
        for(int i=0;i<names.length;i++){
            int id=i;
            TextView item=Ui.button(this,names[i],()->{
                island.edit().putInt(key,id).apply();
                markChoice(key,id);preview.styleChanged();
            });
            item.setPadding(dp(2),dp(7),dp(2),dp(7));
            if(getResources().getConfiguration().screenWidthDp<355)item.setTextSize(13);
            if(key.equals("theme")){
                item.setCompoundDrawables(null,new ThemeSample(this,i),null,null);
                item.setCompoundDrawablePadding(dp(6));
            }
            group[i]=item;Ui.fill(row,item);
        }
        markChoice(key,island.getInt(key,initial));
    }
    private void markChoice(String key,int selected){
        TextView[] group=choices.get(key);
        for(int i=0;i<group.length;i++){
            TextView item=group[i];
            boolean on=i==selected;
            if(item.isSelected()==on&&item.getTag()!=null)continue;
            item.setSelected(on);item.setTag(key);
            item.setTextColor(on?Ui.ACCENT:Ui.MUTED);
            Ui.mark(item,on?Ui.ACCENT:0,dp(16),dp(2));
        }
    }
    private Switch option(LinearLayout panel,String label,String detail,boolean checked){
        Switch control=new Switch(this);control.setChecked(checked);
        control.setTextColor(Ui.INK);control.setTextSize(16);control.setMinHeight(dp(60));
        control.setSwitchPadding(dp(12));control.setPadding(0,dp(12),0,dp(12));
        if(detail.isEmpty())control.setText(label);
        else{
            android.text.SpannableString copy=new android.text.SpannableString(label+"\n"+detail);
            int start=label.length()+1;
            copy.setSpan(new android.text.style.RelativeSizeSpan(.86f),start,copy.length(),0);
            copy.setSpan(new android.text.style.ForegroundColorSpan(Ui.MUTED),start,copy.length(),0);
            control.setText(copy);control.setLineSpacing(dp(2),1);
        }
        panel.addView(control);return control;
    }
    private void preference(LinearLayout panel,String key,String label,String detail,boolean fallback){
        Switch control=option(panel,label,detail,island.getBoolean(key,fallback));
        options.put(key,control);
        control.setOnCheckedChangeListener((button,on)->{
            if(island.getBoolean(key,fallback)==on)return;
            island.edit().putBoolean(key,on).apply();preview.styleChanged();
        });
    }
    private SeekBar slider(LinearLayout panel,String name,String key,int min,int max,int fallback){
        boolean surface=key.equals("transparency"),delay=key.equals("foldSeconds");
        SharedPreferences prefs=key.equals("glow")||surface?island:placement;
        int value=prefs.getInt(key,fallback);
        boolean calibration=key.startsWith("lens");
        String unit=delay?" giây":key.equals("cameraGap")||calibration?" dp":"%";
        Ui.gap(panel,15);
        LinearLayout title=Ui.row(this);panel.addView(title);
        Ui.fill(title,Ui.text(this,name,16,Ui.INK,false));
        TextView label=Ui.text(this,value+unit,15,Ui.ACCENT,true);
        label.setFontFeatureSettings("tnum");title.addView(label);
        SeekBar bar=new SeekBar(this);
        bar.setTag("slider:"+key);
        bar.setContentDescription(name);bar.setMax(max-min);bar.setProgress(value-min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int progress,boolean user){
                label.setText((min+progress)+unit);
                prefs.edit().putInt(key,min+progress).apply();
                if(surface)preview.backgroundChanged();
                if(key.equals("glow"))preview.glowChanged();
                if(calibration&&preview.isShown())preview.placementChanged();
            }
            public void onStartTrackingTouch(SeekBar b){
                if(surface||delay)return;
                handler.removeCallbacks(hideGuide);
                if(IslandService.running){
                    preview.setVisibility(View.INVISIBLE);
                    if(calibration)IslandService.alignCamera();
                    IslandService.settingsVisible(false);
                }
            }
            public void onStopTrackingTouch(SeekBar b){
                if(surface||delay)return;
                IslandService.settingsVisible(true);preview.setVisibility(View.VISIBLE);preview.placementChanged();
            }
        });
        LinearLayout row=Ui.row(this);panel.addView(row);
        if(calibration)row.addView(step(bar,name,-1),dp(48),dp(48));
        row.addView(bar,new LinearLayout.LayoutParams(0,dp(48),1));
        if(calibration)row.addView(step(bar,name,1),dp(48),dp(48));
        return bar;
    }
    private TextView step(SeekBar bar,String name,int delta){
        TextView b=Ui.button(this,delta<0?"−":"+",()->{
            bar.incrementProgressBy(delta);
            if(IslandService.running&&OverlayWindow.camera(this,placement)!=null){
                handler.removeCallbacks(hideGuide);
                IslandService.alignCamera();IslandService.settingsVisible(false);
                handler.postDelayed(hideGuide,1400);
            }
        });
        b.setContentDescription((delta>0?"Tăng ":"Giảm ")+name);b.setTextSize(21);return b;
    }
    private boolean mediaGranted() {
        String enabled = Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
        ComponentName component = new ComponentName(this,MediaAccess.class);
        if (enabled == null) return false;
        for (String part : enabled.split(":")) if (component.equals(ComponentName.unflattenFromString(part))) return true;
        return false;
    }
    private boolean hasAudio(){
        return checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED;
    }
    private static void update(TextView v,String value){
        if(!android.text.TextUtils.equals(v.getText(),value))v.setText(value);
    }
    private void refresh(){
        if(!hasAudio())spectrum.setChecked(false);
        for(String key:options.keySet())options.get(key).setChecked(island.getBoolean(key,!key.equals("reduced")));
        markChoice("theme",island.getInt("theme",3));markChoice("filter",island.getInt("filter",1));
        markChoice("skin",island.getInt("skin",0));
        markChoice("waveStyle",island.getInt("waveStyle",0));
        String state=OutputSpectrum.status;
        audioStatus.setVisibility(spectrum.isChecked()?View.VISIBLE:View.GONE);
        update(audioStatus,!IslandService.running?"Bật đảo để nhận sóng nhạc.":state.isEmpty()?"Đang chờ phát nhạc":state);
        boolean running=IslandService.running;
        String command=running?"Tắt đảo":Settings.canDrawOverlays(this)?"Bật đảo":"Cấp quyền";
        if(!command.equals(startButton.getTag())){
            startButton.setTag(command);startButton.setText(command);
            startButton.setContentDescription(running?"Tắt đảo nổi":command.equals("Cấp quyền")?"Cấp quyền hiển thị trên ứng dụng khác":"Bật đảo nổi");
            int fg=running?Ui.INK:Ui.ACCENT;
            startButton.setTextColor(fg);
            startButton.setCompoundDrawables(new Glyph(Glyph.Mark.POWER,fg,dp(17)),null,null,null);
            startButton.setBackground(Ui.ripple(this,0,14));
        }
        boolean granted=mediaGranted();
        timingStatus.setVisibility(granted?View.VISIBLE:View.GONE);
        playerButton.setVisibility(granted?View.VISIBLE:View.GONE);
        if(granted)update(timingStatus,preview.timingStatus());
        update(mediaStatus,granted?"Quản lý kết nối trình phát":"Kết nối trình phát");
        preview.refresh();
    }
    private void toggleOverlay() {
        if (IslandService.running) { stopService(new Intent(this,IslandService.class)); return; }
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFICATIONS);
        } else startIsland();
    }
    private void startIsland() {
        if (!Settings.canDrawOverlays(this)) return;
        try { startForegroundService(new Intent(this,IslandService.class)); }
        catch (RuntimeException e) { Toast.makeText(this,"Không thể bật đảo nổi.",Toast.LENGTH_LONG).show(); }
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==AUDIO && hasAudio())spectrum.setChecked(true);
        if (code == NOTIFICATIONS && !isFinishing()) startIsland();
    }
    void pickLyrics() {
        Media.Snapshot song=media.read();importKey=Media.key(song.player,song.info);
        if (importKey.isEmpty()) { Toast.makeText(this,"Hãy phát một bài trước.",Toast.LENGTH_SHORT).show(); return; }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        startActivityForResult(intent,PICK_LRC);
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("tab",selected);out.putString("importKey",importKey); super.onSaveInstanceState(out);
    }
    @Override protected void onActivityResult(int code,int result,Intent data) {
        super.onActivityResult(code,result,data);
        if (code != PICK_LRC || result != RESULT_OK || data == null || data.getData() == null || importKey.isEmpty()) return;
        String key = importKey; importKey = "";
        Uri uri = data.getData();
        // Read only the explicitly selected file off the UI thread, with a size limit.
        new Thread(() -> {
            String message;
            try (InputStream in = getContentResolver().openInputStream(uri);
                    ByteArrayOutputStream out = new ByteArrayOutputStream()) {
                if (in == null) throw new IOException("Không mở được tệp");
                byte[] buffer = new byte[8192]; int count;
                while ((count=in.read(buffer)) != -1) {
                    if (out.size()+count > 1536000) throw new IOException("Tệp vượt 1,5 MB");
                    out.write(buffer,0,count);
                }
                String raw = out.toString(StandardCharsets.UTF_8.name());
                if (Lrc.parse(raw).isEmpty()) throw new IOException("Không tìm thấy mốc lời LRC hợp lệ");
                new LyricsStore(getApplicationContext()).save(key,raw); message = "Đã nạp lời đồng bộ cho bài đã chọn.";
            } catch (Exception e) { message = "Không nạp được lời. Hãy chọn tệp LRC UTF-8 hợp lệ, tối đa 1,5 MB."; }
            final String status = message;
            runOnUiThread(() -> { if (!isDestroyed()) {importStatus.setText(status);toast(status);preview.refresh();} });
        },"pawisland-lrc").start();
    }
    @Override protected void onDestroy() { preview.destroy(); super.onDestroy(); }
    @Override protected void onStart(){super.onStart();IslandService.settingsVisible(true);}
    @Override protected void onStop(){
        handler.removeCallbacks(hideGuide);
        IslandService.settingsVisible(false);
        if(!IslandService.running&&!isChangingConfigurations()){Ambient.endSession();SleepTimer.cancel();}
        super.onStop();
    }
    @Override protected void onResume() { super.onResume(); preview.onResume(); resumed=true; handler.post(tick); }
    @Override protected void onPause() { preview.onPause(); resumed=false; handler.removeCallbacks(tick); super.onPause(); }
}
