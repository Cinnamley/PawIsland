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
    private static final String[] TABS={"Vị trí","Giao diện","Nhạc & lời","Hiệu ứng","Thiết bị"};
    private final TextView[] tabs=new TextView[TABS.length];
    private final Glyph.Mark[] navIcons={Glyph.Mark.CAMERA,Glyph.Mark.PALETTE,Glyph.Mark.NOTE,Glyph.Mark.WAVE,Glyph.Mark.PHONE};
    private ScrollView scroll;
    private LinearLayout previewArea;
    private TextView bassButton;
    private final LinearLayout[] panels=new LinearLayout[TABS.length];
    private final java.util.Map<String,Switch> options=new java.util.HashMap<>();
    private final java.util.Map<String,TextView[]> choices=new java.util.HashMap<>();
    private TextView playerButton,updateButton,powerInfo,noticeAccess;
    private TextView startButton,mediaStatus,timingStatus,audioStatus,importStatus;
    private IslandView preview;
    private SharedPreferences placement,island;
    private Switch spectrum,edge;
    private boolean openingStereo;
    private TextView stereoStatus,stereoButton,slashButton;
    private static final int STEREO_AUDIO=23,STEREO_GRANT=24,SLASH_AUDIO=25,SLASH_GRANT=26;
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
        LinearLayout root=Ui.column(this);
        root.setBackgroundColor(0xff0d111b);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        if(Build.VERSION.SDK_INT>=30){
            root.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        int limit=getResources().getConfiguration().screenWidthDp>560?dp(560):-1;
        LinearLayout header=Ui.row(this);header.setPadding(dp(18),dp(6),dp(16),dp(6));
        ImageView mark=new ImageView(this);mark.setImageResource(R.drawable.ic_paw);
        mark.setColorFilter(Ui.ACCENT);mark.setRotation(-12);header.addView(mark,dp(26),dp(26));
        Ui.gap(header,8);
        TextView brand=Ui.text(this,"PawIsland",22,Ui.INK,true);brand.setLetterSpacing(-.035f);
        brand.setSingleLine();brand.setAutoSizeTextTypeUniformWithConfiguration(14,22,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        brand.setMinHeight(dp(48));brand.setGravity(Gravity.CENTER_VERTICAL);Ui.fill(header,brand);
        startButton=Ui.button(this,"Bật đảo",this::toggleOverlay);
        startButton.setMinWidth(dp(108));startButton.setMaxWidth(getResources().getDisplayMetrics().widthPixels/2);
        startButton.setSingleLine();startButton.setAutoSizeTextTypeUniformWithConfiguration(11,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        startButton.setCompoundDrawablePadding(dp(7));header.addView(startButton);root.addView(header,limit,-2);
        Ui.rule(root);
        scroll=new ScrollView(this);
        scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll,new LinearLayout.LayoutParams(limit,0,1));
        LinearLayout page=Ui.column(this);
        page.setPadding(0,dp(4),0,dp(24));scroll.addView(page,new FrameLayout.LayoutParams(-1,-2));
        previewArea=Ui.column(this);page.addView(previewArea);
        Ui.gap(previewArea,12);
        preview=new IslandView(this,true,null);
        previewArea.addView(preview,new LinearLayout.LayoutParams(-1,dp(194)));
        Ui.gap(previewArea,4);
        Ui.rule(root);
        LinearLayout tabRow=Ui.row(this);tabRow.setPadding(dp(3),dp(4),dp(3),dp(4));
        root.addView(tabRow,limit,-2);
        for(int i=0;i<tabs.length;i++){
            int n=i;
            TextView t=Ui.button(this,TABS[i],()->select(n));
            t.setPadding(dp(1),dp(7),dp(1),dp(7));t.setSingleLine();
            t.setMinHeight(dp(60));t.setCompoundDrawablePadding(dp(5));
            t.setAutoSizeTextTypeUniformWithConfiguration(10,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            tabs[i]=t;Ui.fill(tabRow,t);
            panels[i]=Ui.column(this);
            panels[i].setPadding(dp(16),0,dp(16),0);page.addView(panels[i]);
        }
        positionPanel(panels[0]);appearancePanel(panels[1]);mediaPanel(panels[2]);effectsPanel(panels[3]);devicePanel(panels[4]);
        if(Updates.enabled(this)){
            LinearLayout panel=group(panels[4],"Cập nhật");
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
        select(state==null?pick||correct?2:getIntent().getBooleanExtra("update",false)?4:0:state.getInt("tab",0));
        setContentView(root);
        if(state==null&&pick)scroll.post(this::pickLyrics);
        else if(state==null&&correct)scroll.post(this::correctSong);
    }
    private void select(int index){
        selected=index;
        scroll.scrollTo(0,0);
        previewArea.setVisibility(index<2?View.VISIBLE:View.GONE);
        if(index<2)preview.post(preview::resize);
        for(int i=0;i<tabs.length;i++){
            boolean on=index==i;
            tabs[i].setSelected(on);tabs[i].setTextColor(on?Ui.ACCENT:Ui.MUTED);
            tabs[i].setCompoundDrawables(null,new Glyph(navIcons[i],on?Ui.ACCENT:Ui.MUTED,dp(22)),null,null);
            tabs[i].setBackground(Ui.ripple(this,on?0x173cd7b5:0,12));
            panels[i].setVisibility(on?View.VISIBLE:View.GONE);
        }
    }
    private LinearLayout group(LinearLayout root,String name){
        section(root,name);
        LinearLayout box=Ui.column(this);
        box.setPadding(dp(15),dp(4),dp(15),dp(6));
        box.setBackground(Ui.surface(this,0xff191f2d,16,0));
        root.addView(box,-1,-2);
        return box;
    }
    private void devicePanel(LinearLayout root){
        LinearLayout panel=group(root,"Always On Display");
        action(panel,"Mở AOD",Glyph.Mark.CLOCK,()->startActivity(new Intent(this,AodActivity.class)));
        hint(panel,"Giữ màn hình sáng mờ khi máy đang mở khóa. Chạm để thoát. Audio 3D sẽ dừng.");
        Ui.rule(panel);
        action(panel,"Tùy chỉnh AOD",Glyph.Mark.MIX,this::aodOptions);
        action(panel,"AOD khi sạc",Glyph.Mark.POWER,this::screenSaver);
        panel=group(root,"Pin điện thoại");
        powerInfo=hint(panel,"Đang đọc pin");
        powerInfo.setTextColor(Ui.ACCENT);powerInfo.setTextSize(19);powerInfo.setPadding(0,dp(10),0,dp(6));
        preference(panel,"showBattery","Phần trăm pin","Hiện trên đảo cả khi thu gọn.",true);
        preference(panel,"powerBanner","Báo trạng thái pin","Cắm hoặc rút sạc, pin đầy và pin yếu ở 15%.",true);
        Ui.rule(panel);
        preference(panel,"chargeRing","Vòng pin quanh camera","Điểm sáng di chuyển khi sạc.",true);
        panel=group(root,"Thông báo");
        Switch notices=option(panel,"Thông báo ứng dụng","Chỉ hiện biểu tượng và tên ứng dụng trong 4 giây. Ẩn khi khóa máy hoặc bật Không làm phiền.",island.getBoolean("notices",false));
        notices.setOnCheckedChangeListener((button,on)->{
            island.edit().putBoolean("notices",on).apply();
            if(!on)IslandService.hideNotice();
            else if(!mediaGranted())mediaAccess();
        });
        noticeAccess=action(panel,"Quyền thông báo",Glyph.Mark.MORE,this::mediaAccess);
        FrameLayout sample=new FrameLayout(this);
        Runnable demo=()->{
            sample.removeAllViews();
            DeviceCard card=new DeviceCard(this,getResources().getDisplayMetrics().density,
                !island.getBoolean("reduced",false)&&android.animation.ValueAnimator.areAnimatorsEnabled());
            sample.addView(card,new FrameLayout.LayoutParams(-1,dp(46)));
            card.bind("PawIsland","Thông báo mẫu",getDrawable(R.drawable.ic_paw),Ui.ACCENT,SystemClock.uptimeMillis(),4000);
            card.setOnClickListener(v->sample.removeView(card));
            card.postDelayed(()->sample.removeView(card),4000);
        };
        action(panel,"Xem thử thông báo",Glyph.Mark.CLOCK,demo);
        panel.addView(sample);
    }
    private void screenSaver(){
        try{startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS));}
        catch(ActivityNotFoundException|SecurityException e){
            toast("Máy không mở được cài đặt trình bảo vệ màn hình. Hãy dùng Mở AOD.");
        }
    }
    private void aodOptions(){
        ScrollView scroll=new ScrollView(this);
        LinearLayout box=Ui.column(this);
        box.setPadding(dp(20),0,dp(20),dp(6));
        scroll.addView(box);
        section(box,"Độ sáng khi mở thủ công");
        choice(box,"aodLight",new String[]{"Rất mờ","Mờ","Vừa"},1);
        section(box,"Tự thoát khi mở thủ công");
        choice(box,"aodTimer",new String[]{"5 phút","30 phút","Không hẹn"},1);
        Ui.gap(box,8);
        Switch pet=option(box,"Nhân vật","Dùng skin và màu đang chọn.",island.getBoolean("aodPet",true));
        pet.setOnCheckedChangeListener((button,on)->island.edit().putBoolean("aodPet",on).apply());
        Switch music=option(box,"Bài đang phát","Hiện tên bài và nghệ sĩ, kể cả khi chạy trình bảo vệ màn hình.",island.getBoolean("aodSong",false));
        music.setOnCheckedChangeListener((button,on)->{
            island.edit().putBoolean("aodSong",on).apply();
            if(on&&!mediaGranted())mediaAccess();
        });
        hint(box,"Khi sạc, chọn PawIsland AOD trong trình bảo vệ màn hình của máy. Android điều khiển thời gian và độ sáng ở chế độ này.");
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
            .setTitle("Tùy chỉnh AOD").setView(scroll).setPositiveButton("Xong",null)
            .setOnDismissListener(d->{choices.remove("aodLight");choices.remove("aodTimer");}).show();
    }
    private void positionPanel(LinearLayout root){
        LinearLayout panel=group(root,"Vị trí đảo");
        boolean available=Build.VERSION.SDK_INT>=28;
        Switch camera=option(panel,"Bám camera trước",IslandView.isA56()?"Galaxy A56 5G · Chạm để mở mini":"Chạm bên dưới camera để mở mini",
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
        panel=group(root,"Kích thước");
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
        action(root,"Đặt lại vị trí và kích thước",Glyph.Mark.RESET,()->{
            camera.setChecked(available&&IslandView.isA56());gap.setProgress(0);size.setProgress(35);
            x.setProgress(50);y.setProgress(0);trim.setProgress(14);radius.setProgress(4);
            fold.setChecked(true);delay.setProgress(3);
            preview.placementChanged();
        });
    }
    private void appearancePanel(LinearLayout root){
        LinearLayout panel=group(root,"Nhân vật");
        choice(panel,"skin",new String[]{"Cá mập","Bông"},0);
        Ui.rule(panel);
        preference(panel,"dance","Nhún theo nhạc","Phản ứng với bass khi bật Sóng nhạc.",true);
        panel=group(root,"Màu đảo");
        choice(panel,"theme",Ui.THEMES,3);
        Ui.rule(panel);
        slider(panel,"Độ trong suốt của nền","transparency",0,100,40);
        preference(panel,"stars","Sao trên đảo","",true);
        panel=group(root,"Bộ lọc ánh sáng");
        choice(panel,"filter",SoundScene.FILTERS,1);
        Ui.rule(panel);
        action(panel,"Tùy chỉnh Bloom",Glyph.Mark.MIX,()->tuneEffect(Vfx.BLOOM));
        panel=group(root,"Wave 2D");
        preference(panel,"water","Nhịp bass trên đảo","Dùng kiểu đã chọn trong Hiệu ứng. Tắt để dùng Wave 2D.",true);
        choice(panel,"waveStyle",Wave2D.STYLES,0);
        hint(panel,"Bật Sóng nhạc trong Hiệu ứng để xem dạng sóng.");
    }
    private void mediaPanel(LinearLayout root){
        LinearLayout panel=group(root,"Trình phát");
        mediaStatus=action(panel,"Kết nối trình phát",Glyph.Mark.NOTE,this::mediaAccess);
        timingStatus=hint(panel,"");
        playerButton=action(panel,"",Glyph.Mark.MIX,this::choosePlayer);playerLabel();
        panel=group(root,"Lời bài hát");
        preference(panel,"pill","Lời nổi","Chạm lời để mở toàn bài. Vuốt ngang bìa đĩa để chuyển bài.",true);
        Ui.rule(panel);
        Ui.gap(panel,12);
        hint(panel,"Ưu tiên tệp trên máy. Chỉ gửi thông tin bài hát đến nguồn bạn bật khi chưa có tệp.");
        Switch words=option(panel,"Lastwave","Tìm mốc từng từ. Gửi tên bài, nghệ sĩ và thời lượng đến clashgram.org.",placement.getBoolean("lastwave",false));
        words.setOnCheckedChangeListener((button,on)->placement.edit().putBoolean("lastwave",on).apply());
        Switch online=option(panel,"LRCLIB","Tìm lời theo dòng. Gửi tên bài và nghệ sĩ đến lrclib.net.",placement.getBoolean("lrclib",false));
        online.setOnCheckedChangeListener((button,on)->placement.edit().putBoolean("lrclib",on).apply());
        panel=group(root,"Thư viện");
        action(panel,"Sửa tên để tìm lời",Glyph.Mark.NOTE,this::correctSong);
        action(panel,"Nạp LRC cho bài hiện tại",Glyph.Mark.IMPORT,this::pickLyrics);
        importStatus=hint(panel,"Mỗi bài giữ một tệp UTF-8, tối đa 1,5 MB.");
        action(panel,"Thư viện LRC",Glyph.Mark.WORDS,this::library);
    }
    private VfxDemo demo;
    private final Switch[] layers=new Switch[Vfx.NAMES.length];
    private final TextView[] styles=new TextView[Vfx.PRESETS.length];
    private boolean changingStyle;
    private void updateStyle(){
        int index=island.getInt("vfxStyle",-1);
        for(int i=0;i<styles.length;i++)modeState(styles[i],index==i);
        demo.update();
        preview.styleChanged();
        IslandService.syncEffects();
    }
    private void vfxPanel(LinearLayout root){
        LinearLayout panel=group(root,"Phối hiệu ứng");
        Ui.gap(panel,10);
        demo=new VfxDemo(this,preview,-1);panel.addView(demo,-1,dp(268));
        Ui.gap(panel,6);
        LinearLayout row=Ui.row(this);panel.addView(row);
        for(int i=0;i<styles.length;i++){
            int n=i;
            TextView button=Ui.button(this,Vfx.PRESETS[i],()->{
                Vfx.preset(island,n);changingStyle=true;
                for(int j=0;j<layers.length;j++)layers[j].setChecked(Vfx.enabled(island,j));
                changingStyle=false;
                updateStyle();
            });
            button.setSingleLine();button.setPadding(dp(2),0,dp(2),0);
            button.setAutoSizeTextTypeUniformWithConfiguration(10,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            if(i>0)Ui.gap(row,3);
            row.addView(styles[i]=button,new LinearLayout.LayoutParams(0,dp(48),1));
        }
        Ui.gap(panel,6);
        hint(panel,"Chạm màn hình mẫu để phóng to hoặc thu nhỏ. Viền sáng theo stereo, âm cao ở trên, bass ở dưới.");
        updateStyle();
    }
    private void layersPanel(LinearLayout root){
        LinearLayout panel=group(root,"Từng hiệu ứng");
        for(int i=0;i<layers.length;i++){
            int n=i;
            if(i!=0)Ui.rule(panel);
            if(Vfx.tunable(i)){
                LinearLayout row=Ui.row(this);panel.addView(row);
                TextView name=Ui.button(this,Vfx.NAMES[i],()->tuneEffect(n));
                name.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                name.setPadding(0,0,dp(6),0);
                name.setCompoundDrawables(null,null,new Glyph(Glyph.Mark.MIX,Ui.ACCENT,dp(18)),null);
                name.setContentDescription("Chỉnh "+Vfx.NAMES[i]);
                Ui.fill(row,name);Ui.gap(row,8);
                Switch toggle=option(row,"","",Vfx.enabled(island,i));toggle.setContentDescription(Vfx.NAMES[i]);
                toggle.setMinWidth(dp(48));toggle.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
                layers[i]=toggle;
            }else layers[i]=option(panel,Vfx.NAMES[i],Vfx.INFO[i],Vfx.enabled(island,i));
            layers[i].setOnCheckedChangeListener((v,on)->{
                if(changingStyle)return;
                island.edit().putBoolean(Vfx.key(n),on).remove("vfxStyle").apply();
                updateStyle();
            });
        }
        hint(panel,"Chạm tên để tinh chỉnh. Stereo Flow theo hướng trái và phải của Audio 3D.");
    }
    private void tuneEffect(int n){
        ScrollView scroll=new ScrollView(this);
        LinearLayout box=Ui.column(this);scroll.addView(box);
        box.setPadding(dp(20),0,dp(20),dp(8));
        hint(box,Vfx.INFO[n]);
        VfxDemo sample=new VfxDemo(this,preview,n);
        box.addView(sample,-1,dp(224));
        if(n==Vfx.BLOOM){
            Switch enabled=option(box,"Bật Bloom","",layers[n].isChecked());
            enabled.setOnCheckedChangeListener((v,on)->{layers[n].setChecked(on);sample.update();});
        }else hint(box,layers[n].isChecked()?"Hiệu ứng đang bật.":"Hiệu ứng đang tắt. Bật trong danh sách để dùng.");
        for(int j=0;j<Vfx.PARAMS.length;j++){
            if(n==Vfx.BLOOM&&j==1)continue; // Bloom follows the source without its own clock.
            String key=Vfx.key(n,j);
            SeekBar bar=slider(box,Vfx.PARAMS[j],key,25,175,100);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar view,int value,boolean user){
                    island.edit().putInt(key,value+25).remove("vfxStyle").apply();
                    ((TextView)box.findViewWithTag("value:"+key)).setText((value+25)+"%");
                    sample.update();
                }
                public void onStartTrackingTouch(SeekBar b){}
                public void onStopTrackingTouch(SeekBar b){}
            });
        }
        new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(Vfx.NAMES[n]).setView(scroll).setPositiveButton("Xong",null)
            .setOnDismissListener(d->updateStyle()).show();
    }
    private void effectsPanel(LinearLayout root){
        vfxPanel(root);
        LinearLayout panel=group(root,"Dưới màn hình");
        choice(panel,"dockMode",new String[]{"Sát mép","Giữ lời","Trên phím"},DockPlacement.EDGE);
        hint(panel,"Sát mép đưa cả lời và nhịp xuống đáy. Giữ lời chỉ nâng chữ và tiến độ. Chọn Trên phím nếu thanh điều hướng che hiệu ứng.");
        Ui.rule(panel);
        preference(panel,"bottomLyrics","Lời ở đáy","Theo từng từ nếu có mốc thời gian. Hiện bìa và tên bài khi chưa có lời.",true);
        preference(panel,"dockNext","Câu tiếp theo","Khi chưa có lời, hiện tên nghệ sĩ.",true);
        preference(panel,"dockProgress","Tiến độ bài hát","",true);
        slider(panel,"Cỡ chữ lời hát","dockFont",14,22,18);
        slider(panel,"Nâng lời lên","dockLift",0,88,0);
        section(panel,"Kiểu chuyển động theo bass");
        choice(panel,"bassShape",new String[]{">>>  Lướt","Sóng nước"},0);
        preference(panel,"bottomWater","Nhịp ở đáy","Bật Sóng nhạc hoặc Audio 3D để nhận nhịp.",true);
        preference(panel,"refraction","Khúc xạ ánh sáng","Mô phỏng ánh sáng trên bề mặt Sóng nước.",true);
        preference(panel,"bottomAuto","Ẩn khi toàn màn hình","Tự ẩn khi Android báo cả hai thanh hệ thống đã ẩn.",true);
        panel=group(root,"Âm thanh");
        spectrum=option(panel,"Sóng nhạc","Wave 2D cần quyền micrô để đọc âm thanh đầu ra. Không lưu bản ghi.",
            placement.getBoolean("spectrum",false)&&hasAudio());
        spectrum.setOnCheckedChangeListener((button,on)->{
            if(on&&!hasAudio()){
                button.setChecked(false);
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},AUDIO);return;
            }
            placement.edit().putBoolean("spectrum",on).apply();
            preview.styleChanged();
        });
        audioStatus=hint(panel,"");
        panel=group(root,"Viền bốn cạnh");
        edge=option(panel,"Hiệu ứng màn hình","Chọn Bass hoặc Audio 3D để bật.",placement.getBoolean("edgeLight",false));
        edge.setOnCheckedChangeListener((v,on)->{
            placement.edit().putBoolean("edgeLight",on).apply();
            if(!on)stopStereo();
            else if(!spectrum.isChecked()&&(Build.VERSION.SDK_INT<29||!StereoService.active)&&!openingStereo)spectrum.setChecked(true);
        });
        LinearLayout modes=Ui.row(this);panel.addView(modes);
        Ui.fill(modes,bassButton=Ui.button(this,"Bass",()->{
            stopStereo();if(edge.isChecked())spectrum.setChecked(true);else edge.setChecked(true);
        }));
        Ui.gap(modes,6);
        Ui.fill(modes,stereoButton=Ui.button(this,"Audio 3D",()->startStereo(false)));
        Ui.gap(panel,8);
        slashButton=Ui.button(this,"Slash · Đảo màu nền",()->startStereo(true));
        panel.addView(slashButton,-1,-2);
        hint(panel,"Slash chém ngang theo nhịp nhạc stereo. Không cần tiếng bass.");
        preference(panel,"centerInvert","Lời giữa màn hình","Mọi câu có mốc thời gian đều hiện trong Slash. Dấu ★ nhấn mạnh câu hát.",true);
        preference(panel,"autoTempo","Tự dò BPM","Theo nhịp nhạc từ 60 đến 500 BPM. Dùng nhịp dự phòng khi chưa bắt được nhịp.",true);
        slider(panel,"BPM thủ công / dự phòng","slashBpm",60,500,140);
        preference(panel,"embers","Hạt lửa","Lửa trong Slash đổi màu theo bìa bài hát. Nếu thiếu bìa, lửa dùng màu giao diện.",true);
        preference(panel,"slashV2","Slash V2","Xen kẽ vệt ngang và chéo, đổi hướng theo stereo.",true);
        preference(panel,"stage3D","Chữ 3D","Camera xoay và tiến gần từ đang hát.",true);
        preference(panel,"stageExit","Tàn lửa cuối câu","Chữ mờ dần nguyên nét. Hạt sáng bay ra khi hết câu hoặc Slash đi ngang lúc drop.",true);
        preference(panel,"stageDrop","Nhận diện drop","Tăng ánh sáng và lực hạt sau đoạn nhạc lắng.",true);
        preference(panel,"stageHud","FPS và nhịp","FPS lớp phủ, BPM, độ trễ xử lý ảnh gần nhất và mức L/R.",false);
        stereoStatus=hint(panel,"");
        slider(panel,"Độ nhạy nhịp bass","waterGain",50,300,160);
        slider(panel,"Cường độ glow","glow",0,150,100);
        preference(panel,"trails","Vệt sáng theo bass","Dọc hai cạnh bên và quanh camera.",true);
        slider(panel,"Độ rộng mép Audio 3D","edgeWidth",Vfx.BASS_DP,Vfx.MAX_EDGE_DP,Vfx.DEFAULT_EDGE_DP);
        layersPanel(root);
        panel=group(root,"Chuyển động");
        preference(panel,"reduced","Giảm chuyển động","Dừng hiệu ứng động, giữ lời đồng bộ.",false);
    }
    private void stopStereo(){
        if(Build.VERSION.SDK_INT<29)return;
        StereoService.status="";
        stopService(new Intent(this,StereoService.class));
    }
    private void startStereo(boolean slash){
        if(Build.VERSION.SDK_INT<29){toast("Audio 3D cần Android 10 trở lên.");return;}
        if(StereoService.active&&slash==(StereoService.slash!=null)){
            stopStereo();edge.setChecked(false);showStereo();return;
        }
        if(island.getBoolean("reduced",false)||!android.animation.ValueAnimator.areAnimatorsEnabled()){
            toast("Tắt Giảm chuyển động và bật hoạt ảnh hệ thống trước.");return;
        }
        if(island.getInt("glow",100)==0){toast("Tăng cường độ hiệu ứng trước.");return;}
        if(!IslandService.running){toast("Bật đảo trước khi dùng Audio 3D.");return;}
        if(!hasAudio()){
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},slash?SLASH_AUDIO:STEREO_AUDIO);return;
        }
        new AlertDialog.Builder(this).setTitle(slash?"Slash · Màn hình và âm thanh":"Audio 3D · Chỉ âm thanh")
            .setMessage(slash?
                "PawIsland phân tích nhạc stereo và cập nhật ảnh thu nhỏ toàn màn hình khi đang hiện chữ hoặc vệt chém, kể cả khi im lặng. Ảnh có thể chứa thông tin riêng tư. Chỉ giữ tạm dải ngang và vùng chữ để đảo màu. Không lưu tệp hay gửi ảnh, âm thanh. Chọn toàn màn hình nếu Android hỏi. Chạm thông báo để dừng.":
                "PawIsland phân tích hai kênh trái và phải của nhạc đang phát. Android sẽ hỏi quyền chia sẻ. PawIsland không thu hình, không dùng micrô và không lưu âm thanh. Một số trình phát có thể chặn thu âm. Chạm thông báo để dừng.")
            .setPositiveButton("Tiếp tục",(d,which)->{
                if(StereoService.active)stopStereo();
                requestPlayback(slash);
            }).setNegativeButton("Hủy",null).show();
    }
    private void requestPlayback(boolean slash){
        try{
            android.media.projection.MediaProjectionManager manager=
                getSystemService(android.media.projection.MediaProjectionManager.class);
            Intent request=slash&&Build.VERSION.SDK_INT>=34?
                manager.createScreenCaptureIntent(android.media.projection.MediaProjectionConfig.createConfigForDefaultDisplay()):
                manager.createScreenCaptureIntent();
            startActivityForResult(request,slash?SLASH_GRANT:STEREO_GRANT);
        }catch(RuntimeException e){toast("Máy không hỗ trợ thu âm thanh phát lại.");}
    }
    private void showStereo(){
        if(Build.VERSION.SDK_INT<29){update(stereoStatus,"Audio 3D cần Android 10 trở lên.");return;}
        boolean slash=StereoService.slash!=null;
        update(slashButton,slash?"Dừng Slash":"Slash · Đảo màu nền");
        update(stereoButton,StereoService.active&&!slash?"Dừng Audio 3D":"Audio 3D");
        if(!StereoService.active){
            update(stereoStatus,StereoService.status.isEmpty()?
                (edge.isChecked()&&spectrum.isChecked()?"Bass · ":"")+"Audio 3D chỉ lấy âm thanh trái và phải.":StereoService.status);
            return;
        }
        StereoBass.Levels f=StereoService.latest;
        long now=SystemClock.elapsedRealtime();
        float gain=island.getInt("strength",100)*island.getInt("glow",100)/10000f;
        int l=f==null?0:Math.round(100*Math.min(1,f.light(now,false)*gain));
        int r=f==null?0:Math.round(100*Math.min(1,f.light(now,true)*gain));
        TempoTracker.Pulse beat=StereoService.tempo;
        boolean auto=island.getBoolean("autoTempo",true),locked=auto&&beat!=null&&beat.fresh(now);
        String mode=locked?"Tự động":auto?"Dự phòng":"Thủ công";
        int rate=locked?beat.bpm():island.getInt("slashBpm",140);
        update(stereoStatus,(slash?"Slash · "+mode+" · "+rate+" BPM\n":"")+(l+r==0?"Audio 3D · Chưa có tín hiệu. Trình phát có thể chặn thu âm.":
            "Glow · Trái "+l+"%  ·  Phải "+r+"%"));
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
        new AlertDialog.Builder(this).setTitle("Quyền truy cập thông báo")
            .setMessage("PawIsland dùng quyền này để điều khiển nhạc và hiện tên ứng dụng khi bạn bật thông báo trên đảo. Không đọc nội dung tin nhắn. Chọn mục Media của bản PawIsland đang dùng.")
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
        text.setPadding(0,0,0,dp(9));text.setLineSpacing(dp(1),1);
        panel.addView(text);return text;
    }
    private void section(LinearLayout panel,String label){
        TextView t=Ui.text(this,label,16,Ui.INK,true);
        t.setPadding(dp(3),dp(18),0,dp(9));
        t.setTextColor(0xffd4ddec);t.setTextSize(15);
        if(Build.VERSION.SDK_INT>=28)t.setAccessibilityHeading(true);
        panel.addView(t);
    }
    private void choice(LinearLayout panel,String key,String[] names,int initial){
        TextView[] group=new TextView[names.length];choices.put(key,group);
        LinearLayout row=Ui.row(this);panel.addView(row);
        for(int i=0;i<names.length;i++){
            int id=i;
            TextView item=Ui.button(this,names[i],()->{
                island.edit().putInt(key,id).apply();
                markChoice(key,id);if(!key.startsWith("aod"))preview.styleChanged();
                if(key.equals("bassShape")||key.equals("dockMode")){
                    if(demo!=null)demo.update();
                    IslandService.syncEffects();
                }
            });
            item.setPadding(dp(2),dp(7),dp(2),dp(7));item.setSingleLine();
            item.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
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
            item.setBackground(Ui.ripple(this,on?0x204edbc3:0,10));
        }
    }
    private Switch option(LinearLayout panel,String label,String detail,boolean checked){
        Switch control=new Switch(this);control.setChecked(checked);
        control.setTextColor(Ui.INK);control.setTextSize(15);control.setMinHeight(dp(60));
        control.setShowText(false);
        int[][] states={{android.R.attr.state_checked},{}};
        control.setThumbTintList(new android.content.res.ColorStateList(states,new int[]{Ui.ACCENT,0xffaab4c8}));
        control.setTrackTintList(new android.content.res.ColorStateList(states,new int[]{0xff337e75,0xff3c4559}));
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
            if(demo!=null)demo.update();
        });
    }
    private SeekBar slider(LinearLayout panel,String name,String key,int min,int max,int fallback){
        boolean surface=key.equals("transparency"),delay=key.equals("foldSeconds");
        SharedPreferences prefs=key.startsWith("dock")||key.equals("waterGain")||key.equals("glow")||key.equals("edgeWidth")||key.equals("slashBpm")||key.startsWith("fx.")||surface?island:placement;
        int value=prefs.getInt(key,fallback);
        boolean calibration=key.startsWith("lens");
        String unit=key.equals("slashBpm")?" BPM":key.startsWith("dock")?" dp":delay?" giây":key.equals("cameraGap")||key.equals("edgeWidth")||calibration?" dp":"%";
        Ui.gap(panel,10);
        LinearLayout title=Ui.row(this);panel.addView(title);
        Ui.fill(title,Ui.text(this,name,15,Ui.INK,false));
        TextView label=Ui.text(this,value+unit,15,Ui.ACCENT,true);
        label.setFontFeatureSettings("tnum");label.setTag("value:"+key);title.addView(label);
        SeekBar bar=new SeekBar(this);
        bar.setTag("slider:"+key);
        bar.setContentDescription(name);bar.setMax(max-min);bar.setProgress(value-min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int progress,boolean user){
                label.setText((min+progress)+unit);
                prefs.edit().putInt(key,min+progress).apply();
                if(demo!=null&&prefs==island)demo.update();
                if(key.equals("edgeWidth")||key.equals("waterGain"))IslandService.syncEffects();
                if(surface)preview.backgroundChanged();
                if(key.equals("glow"))preview.glowChanged();
                if(calibration&&preview.isShown())preview.placementChanged();
            }
            public void onStartTrackingTouch(SeekBar b){
                if(surface||delay||key.startsWith("dock"))return;
                handler.removeCallbacks(hideGuide);
                if(IslandService.running){
                    preview.setVisibility(View.INVISIBLE);
                    if(calibration)IslandService.alignCamera();
                    IslandService.settingsVisible(false);
                }
            }
            public void onStopTrackingTouch(SeekBar b){
                if(surface||delay||key.startsWith("dock"))return;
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
    private void modeState(TextView view,boolean on){
        if(view.getTag()!=null&&view.isSelected()==on)return;
        view.setTag("mode");view.setSelected(on);
        view.setBackground(Ui.ripple(this,on?Ui.ACCENT:0xff2b3447,10));
        view.setTextColor(on?0xff08251f:Ui.INK);
    }
    private void refresh(){
        showStereo();
        boolean stereo=Build.VERSION.SDK_INT>=29&&StereoService.active;
        modeState(bassButton,edge.isChecked()&&spectrum.isChecked()&&!stereo);
        modeState(stereoButton,stereo&&StereoService.slash==null);
        modeState(slashButton,stereo&&StereoService.slash!=null);
        if(!hasAudio())spectrum.setChecked(false);
        for(String key:options.keySet())options.get(key).setChecked(island.getBoolean(key,!key.equals("reduced")&&!key.equals("stageHud")));
        markChoice("theme",island.getInt("theme",3));markChoice("filter",island.getInt("filter",1));
        markChoice("skin",island.getInt("skin",0));
        markChoice("bassShape",island.getInt("bassShape",0));
        markChoice("waveStyle",island.getInt("waveStyle",0));
        String state=OutputSpectrum.status;
        audioStatus.setVisibility(spectrum.isChecked()?View.VISIBLE:View.GONE);
        update(audioStatus,!IslandService.running?"Bật đảo để nhận sóng nhạc.":state.isEmpty()?"Đang chờ phát nhạc":state);
        boolean running=IslandService.running;
        String command=running?"Tắt đảo":Settings.canDrawOverlays(this)?"Bật đảo":"Cấp quyền";
        if(!command.equals(startButton.getTag())){
            startButton.setTag(command);startButton.setText(command);
            startButton.setContentDescription(running?"Tắt đảo nổi":command.equals("Cấp quyền")?"Cấp quyền hiển thị trên ứng dụng khác":"Bật đảo nổi");
            int fg=running?Ui.INK:0xff072720;
            startButton.setTextColor(fg);
            startButton.setCompoundDrawables(new Glyph(Glyph.Mark.POWER,fg,dp(17)),null,null,null);
            startButton.setBackground(Ui.ripple(this,running?0xff283143:Ui.ACCENT,12));
        }
        boolean granted=mediaGranted();
        update(powerInfo,preview.batteryInfo());
        update(noticeAccess,granted?"Quản lý quyền thông báo":"Cấp quyền truy cập thông báo");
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
        if((code==STEREO_AUDIO||code==SLASH_AUDIO)&&hasAudio())startStereo(code==SLASH_AUDIO);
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
        if(code==STEREO_GRANT||code==SLASH_GRANT){
            if(result==RESULT_OK&&data!=null&&IslandService.running&&Build.VERSION.SDK_INT>=29){
                try{
                    startForegroundService(new Intent(this,StereoService.class).putExtra("grant",data)
                        .putExtra("slash",code==SLASH_GRANT));
                    openingStereo=true;edge.setChecked(true);openingStereo=false;
                    toast(code==SLASH_GRANT?"Mở ứng dụng khác và phát nhạc để xem Slash.":"Phát nhạc để xem Audio 3D.");
                }catch(RuntimeException e){toast("Không bật được Audio 3D.");}
            }
            return;
        }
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
