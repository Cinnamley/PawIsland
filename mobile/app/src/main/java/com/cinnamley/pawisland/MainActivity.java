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
        int p = Ui.dp(this,20);
        page.setPadding(p,p,p,p); scroll.addView(page,new ScrollView.LayoutParams(-1,-2));
        if (Build.VERSION.SDK_INT >= 30) {
            scroll.setOnApplyWindowInsetsListener((v,insets) -> {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
                return WindowInsets.CONSUMED;
            });
        }
        page.addView(Ui.text(this,"PawIsland",34,Ui.INK,true));
        page.addView(Ui.text(this,"Không gian nhỏ của bạn",15,Ui.MUTED,false));
        Ui.gap(page,20);
        preview = new IslandView(this,true,null); page.addView(preview);
        Ui.gap(page,24);
        section(page,"Đảo nổi");
        overlayStatus = Ui.text(this,"",14,Ui.MUTED,false); page.addView(overlayStatus);
        Ui.gap(page,8);
        page.addView(Ui.button(this,"Cho phép hiển thị trên ứng dụng khác",() ->
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())))));
        Ui.gap(page,8);
        startButton = Ui.button(this,"Bật đảo nổi",this::toggleOverlay); page.addView(startButton);
        Ui.gap(page,24);
        section(page,"Nhạc đang phát");
        mediaStatus = Ui.text(this,"",14,Ui.MUTED,false); page.addView(mediaStatus);
        Ui.gap(page,8);
        page.addView(Ui.button(this,"Cấp quyền truy cập media",() -> new AlertDialog.Builder(this)
                .setTitle("Quyền truy cập thông báo")
                .setMessage("Android yêu cầu quyền này để PawIsland đọc phiên phát nhạc của ứng dụng khác. PawIsland không đọc nội dung thông báo cá nhân.")
                .setNegativeButton("Hủy",null)
                .setPositiveButton("Mở cài đặt",(d,w) -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))).show()));
        Ui.gap(page,8);
        page.addView(Ui.button(this,"Nạp lời .lrc cho bài hiện tại",this::pickLyrics));
        importStatus = Ui.text(this,"Lời được lưu trên máy cho bài hiện tại.",13,Ui.MUTED,false); page.addView(importStatus);
        Ui.gap(page,24);
        section(page,"Tập trung");
        focusStatus = Ui.text(this,"",28,Ui.ACCENT,true); page.addView(focusStatus); Ui.gap(page,8);
        LinearLayout minutes = Ui.row(this);
        for (int n : new int[]{15,25,45}) {
            if (minutes.getChildCount()>0) Ui.gap(minutes,8);
            Ui.fill(minutes,Ui.button(this,n+" phút",() -> { focus.start(n); refresh(); }));
        }
        page.addView(minutes); Ui.gap(page,8);
        page.addView(Ui.button(this,"Đặt lại",() -> {focus.reset(); refresh();}));
        Ui.gap(page,24);
        page.addView(Ui.text(this,"0.1.0 alpha · Android 8.0+",12,Ui.MUTED,false));
        setContentView(scroll);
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
    private void refresh() {
        overlayStatus.setText(Settings.canDrawOverlays(this) ? "Quyền hiển thị: Đã cấp" : "Quyền hiển thị: Chưa cấp");
        startButton.setText(IslandService.running ? "Tắt đảo nổi" : "Bật đảo nổi");
        mediaStatus.setText(mediaGranted() ? "Truy cập media: Đã cấp" : "Truy cập media: Chưa cấp");
        focusStatus.setText(focus.label());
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
        if (code == NOTIFICATIONS && !isFinishing()) startIsland();
    }
    private void pickLyrics() {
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
    @Override protected void onResume() { super.onResume(); resumed=true; handler.post(tick); }
    @Override protected void onPause() { resumed=false; handler.removeCallbacks(tick); super.onPause(); }
}
