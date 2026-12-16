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
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView overlayStatus, mediaStatus, startButton, focusStatus, importStatus;
    private IslandView preview;
    private TextView audioStatus,timingStatus;
    private Switch spectrum,reduced;
    private static final int AUDIO=22;
    private Focus focus;
    private Media media;
    private String importKey = "";
    private boolean resumed;
    private static final int PICK_LRC = 20, NOTIFICATIONS = 21;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!resumed) return;
            refresh(); handler.postDelayed(this,500);
        }
    };

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        if (state != null) importKey = state.getString("importKey", "");
        media = new Media(this); focus = new Focus(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true); scroll.setBackgroundColor(Ui.BG);
        LinearLayout page = Ui.column(this);
        int p = Ui.dp(this,14);
        page.setPadding(p,p,p,p); scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        if (Build.VERSION.SDK_INT >= 30) {
            scroll.setOnApplyWindowInsetsListener((v,insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        page.addView(Ui.text(this,"PawIsland",34,Ui.INK,true));

        Ui.gap(page,20);
        preview = new IslandView(this,true,null); page.addView(preview,new LinearLayout.LayoutParams(-1,Ui.dp(this,250)));
        Ui.gap(page,24);
        LinearLayout controls=card(page);
        section(controls,"Đảo nổi");
        overlayStatus = Ui.text(this,"",14,Ui.MUTED,false); controls.addView(overlayStatus);
        Ui.gap(controls,8);
        controls.addView(Ui.button(this,"Cho phép hiển thị trên ứng dụng khác",() ->
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())))));
        Ui.gap(controls,8);
        startButton = Ui.button(this,"Bật đảo nổi",this::toggleOverlay); controls.addView(startButton);
        Ui.gap(page,14);
        LinearLayout position=card(page);
        section(position,"Vị trí và kích thước");
        SharedPreferences placement=getSharedPreferences("placement",MODE_PRIVATE);
        Switch camera=option(position,"Bám camera Galaxy A56 5G",OverlayWindow.enabled(placement));
        LinearLayout lens=Ui.column(this),free=Ui.column(this);
        position.addView(lens);
        lens.addView(Ui.text(this,"Chạm vòng sáng hoặc vạch ngay dưới camera để mở mini. Vuốt lên để thu, vuốt xuống để mở bảng lớn.",13,Ui.MUTED,false));
        Switch fold=option(lens,"Tự thu mini sau 6 giây",placement.getBoolean("autoFold",true));
        fold.setOnCheckedChangeListener((v,on)->placement.edit().putBoolean("autoFold",on).apply());
        SeekBar trim=slider(lens,"Căn dọc vòng sáng","lensTrim",-14,14,0);
        SeekBar radius=slider(lens,"Chỉnh bán kính camera","lensSize",-4,5,0);
        position.addView(free);
        SeekBar gap=slider(free,"Khoảng cách camera","cameraGap",0,40,0);
        SeekBar x=slider(free,"Ngang · trái → phải","x",0,100,50);
        SeekBar y=slider(free,"Dọc · trên → dưới","y",0,100,0);
        SeekBar size=slider(position,"Kích thước bảng","size",65,150,100);
        Runnable cameraControls=()->{
            lens.setVisibility(camera.isChecked()?View.VISIBLE:View.GONE);
            free.setVisibility(camera.isChecked()?View.GONE:View.VISIBLE);
        };
        cameraControls.run();
        camera.setOnCheckedChangeListener((v,on)->{
            placement.edit().putBoolean("cameraDock",on).putBoolean("a56",on).apply();
            cameraControls.run();preview.placementChanged();
        });
        position.addView(Ui.button(this,"Đặt lại vị trí và kích thước",()->{
            camera.setChecked(IslandView.isA56());gap.setProgress(0);size.setProgress(35);
            x.setProgress(50);y.setProgress(0);trim.setProgress(14);radius.setProgress(4);
        }));
        Ui.gap(page,14);
        LinearLayout light=card(page);
        section(light,"Ánh sáng và chuyển động");
        SharedPreferences island=getSharedPreferences("island",MODE_PRIVATE);
        Switch edge=option(light,"Glow hai cạnh màn hình",placement.getBoolean("edgeLight",false));
        edge.setOnCheckedChangeListener((v,on)->placement.edit().putBoolean("edgeLight",on).apply());
        light.addView(Ui.text(this,"Bật Sóng nhạc và Theo nhạc để sáng theo bass. Giảm chuyển động sẽ dừng hiệu ứng động ở hai cạnh.",13,Ui.MUTED,false));
        slider(light,"Độ sáng viền","glow",0,150,100);
        reduced=option(light,"Giảm chuyển động",island.getBoolean("reduced",false));
        reduced.setOnCheckedChangeListener((v,on)->island.edit().putBoolean("reduced",on).apply());
        Ui.gap(page,14);
        LinearLayout music=card(page);
        section(music,"Nhạc đang phát");
        mediaStatus = Ui.text(this,"",14,Ui.MUTED,false); music.addView(mediaStatus);
        timingStatus=Ui.text(this,"",14,Ui.ACCENT,false);
        music.addView(timingStatus);
        Ui.gap(music,8);
        music.addView(Ui.button(this,"Cấp quyền truy cập media",() -> new AlertDialog.Builder(this)
                .setTitle("Quyền truy cập thông báo")
                .setMessage("Android yêu cầu quyền này để PawIsland đọc phiên phát nhạc của ứng dụng khác. PawIsland không đọc nội dung thông báo cá nhân.")
                .setNegativeButton("Hủy",null)
                .setPositiveButton("Mở cài đặt",(d,w) -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).show()));
        Ui.gap(music,8);
        Switch online=new Switch(this);
        online.setText("Tự tìm lời trên LRCLIB");
        online.setTextColor(Ui.INK);
        online.setMinHeight(Ui.dp(this,48));
        online.setChecked(placement.getBoolean("lrclib",false));
        online.setOnCheckedChangeListener((button,on)->placement.edit().putBoolean("lrclib",on).apply());
        music.addView(online);
        music.addView(Ui.text(this,"Gửi tên bài và nghệ sĩ đến LRCLIB khi chưa có tệp LRC trên máy.",13,Ui.MUTED,false));
        Switch words=new Switch(this);
        words.setText("Tìm mốc từng từ trên Lastwave");
        words.setTextColor(Ui.INK);
        words.setMinHeight(Ui.dp(this,48));
        words.setChecked(placement.getBoolean("lastwave",false));
        words.setOnCheckedChangeListener((button,on)->placement.edit().putBoolean("lastwave",on).apply());
        music.addView(words);
        music.addView(Ui.text(this,"Khi chưa có LRC trên máy, gửi tên bài, nghệ sĩ và thời lượng đến Lastwave (clashgram.org). Tùy bài có mốc từng từ hoặc từng dòng.",13,Ui.MUTED,false));
        Ui.gap(music,8);
        spectrum=new Switch(this);
        spectrum.setText("Sóng nhạc theo âm thanh hệ thống");
        spectrum.setTextColor(Ui.INK);
        spectrum.setMinHeight(Ui.dp(this,48));
        spectrum.setChecked(placement.getBoolean("spectrum",false)&&hasAudio());
        spectrum.setOnCheckedChangeListener((button,enabled)->{
            if(enabled&&!hasAudio()){
                button.setChecked(false);
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},AUDIO);
                return;
            }
            placement.edit().putBoolean("spectrum",enabled).apply();
        });
        music.addView(spectrum);
        music.addView(Ui.text(this,"Android yêu cầu quyền micrô để hiển thị phổ âm thanh đầu ra. PawIsland không thu từ micrô hay lưu âm thanh.",13,Ui.MUTED,false));
        audioStatus=Ui.text(this,"",14,Ui.ACCENT,false);
        music.addView(audioStatus);
        Ui.gap(music,8);
        music.addView(Ui.text(this,"Trong Giao diện, bật Theo nhạc để pet nhún theo bass và chọn bộ lọc ánh sáng. Khi xem video, giữ một dòng lời đúng lúc nghe câu đó để căn lại.",13,Ui.MUTED,false));
        Ui.gap(music,10);
        music.addView(Ui.button(this,"Nạp lời .lrc cho bài hiện tại",this::pickLyrics));
        importStatus = Ui.text(this,"Lời được lưu trên máy cho bài hiện tại.",13,Ui.MUTED,false); music.addView(importStatus);
        Ui.gap(page,14);
        page.addView(Ui.text(this,"0.5.0 alpha · Android 8.0+",12,Ui.MUTED,false));
        setContentView(scroll);
        if(state==null&&getIntent().getBooleanExtra("pickLrc",false))scroll.post(this::pickLyrics);
    }
    private LinearLayout card(LinearLayout page){
        LinearLayout box=Ui.column(this);
        int pad=Ui.dp(this,16);
        box.setPadding(pad,pad,pad,pad);
        box.setBackground(Ui.surface(this,Ui.PANEL,22,0xff2b3750));
        page.addView(box,new LinearLayout.LayoutParams(-1,-2));
        return box;
    }
    private Switch option(LinearLayout page,String label,boolean checked){
        Switch control=new Switch(this);
        control.setText(label);control.setTextColor(Ui.INK);control.setMinHeight(Ui.dp(this,48));
        control.setChecked(checked);page.addView(control);
        return control;
    }
    private SeekBar slider(LinearLayout page,String name,String key,int min,int max,int fallback){
        SharedPreferences prefs=getSharedPreferences(key.equals("glow")?"island":"placement",MODE_PRIVATE);
        int value=prefs.getInt(key,fallback);
        String unit=key.equals("cameraGap")||key.startsWith("lens")?" dp":"%";
        Ui.gap(page,12);
        TextView label=Ui.text(this,name+"   "+value+unit,15,Ui.ACCENT,true);
        page.addView(label);
        SeekBar bar=new SeekBar(this);
        bar.setContentDescription(name);bar.setMax(max-min);bar.setProgress(value-min);
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int progress,boolean user){
                label.setText(name+"   "+(min+progress)+unit);
                prefs.edit().putInt(key,min+progress).apply();
            }
            public void onStartTrackingTouch(SeekBar b){
                if(IslandService.running){
                    preview.setVisibility(View.INVISIBLE);
                    if(key.startsWith("lens"))IslandService.alignCamera();
                    IslandService.settingsVisible(false);
                }
            }
            public void onStopTrackingTouch(SeekBar b){IslandService.settingsVisible(true);preview.setVisibility(View.VISIBLE);preview.placementChanged();}
        });
        page.addView(bar,new LinearLayout.LayoutParams(-1,Ui.dp(this,48)));
        return bar;
    }
    private void section(LinearLayout parent,String s) {
        parent.addView(Ui.text(this,s,20,Ui.INK,true)); Ui.gap(parent,6);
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
    private void refresh() {
        if(!hasAudio())spectrum.setChecked(false);
        reduced.setChecked(getSharedPreferences("island",MODE_PRIVATE).getBoolean("reduced",false));
        String state=OutputSpectrum.status;
        audioStatus.setText(!spectrum.isChecked()?"Sóng nhạc đang tắt":!IslandService.running?"Hãy bật đảo nổi":state.isEmpty()?"Đang chờ phát nhạc":state);
        overlayStatus.setText(Settings.canDrawOverlays(this) ? "Quyền hiển thị: Đã cấp" : "Quyền hiển thị: Chưa cấp");
        startButton.setText(IslandService.running ? "Tắt đảo nổi" : "Bật đảo nổi");
        boolean granted=mediaGranted();
        timingStatus.setVisibility(granted?View.VISIBLE:View.GONE);
        if(granted)timingStatus.setText(preview.timingStatus());
        mediaStatus.setText(granted ? "Truy cập media: Đã cấp" : "Truy cập media: Chưa cấp");
        preview.refresh();
    }
    private void toggleOverlay() {
        if (IslandService.running) { stopService(new Intent(this,IslandService.class)); return; }
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this,"Hãy cấp quyền hiển thị trước.",Toast.LENGTH_SHORT).show(); return;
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
        MediaController c = media.active(); importKey = Media.key(c);
        if (importKey.isEmpty()) { Toast.makeText(this,"Hãy phát một bài trước.",Toast.LENGTH_SHORT).show(); return; }
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        startActivityForResult(intent,PICK_LRC);
    }
    @Override protected void onSaveInstanceState(Bundle out) {
        out.putString("importKey",importKey); super.onSaveInstanceState(out);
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
            runOnUiThread(() -> { if (!isDestroyed()) importStatus.setText(status); });
        },"pawisland-lrc").start();
    }
    @Override protected void onDestroy() { preview.destroy(); super.onDestroy(); }
    @Override protected void onStart(){super.onStart();IslandService.settingsVisible(true);}
    @Override protected void onStop(){IslandService.settingsVisible(false);super.onStop();}
    @Override protected void onResume() { super.onResume(); preview.onResume(); resumed=true; handler.post(tick); }
    @Override protected void onPause() { preview.onPause(); resumed=false; handler.removeCallbacks(tick); super.onPause(); }
}
