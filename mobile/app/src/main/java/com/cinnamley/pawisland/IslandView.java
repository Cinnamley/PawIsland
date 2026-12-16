package com.cinnamley.pawisland;

import android.content.Context;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.*;

final class IslandView extends LinearLayout {
    private final Media media;
    private final LyricsStore lyrics;
    private final Focus focus;
    private final PetView pet;
    private final TextView title, artist, lyric, play, previous, next, focusLabel, expand;
    private final LinearLayout detail;
    private boolean expanded;
    private MediaController controller;

    IslandView(Context c, boolean open, Runnable close) {
        super(c);
        media = new Media(c); lyrics = new LyricsStore(c); focus = new Focus(c);
        setOrientation(VERTICAL); setPadding(Ui.dp(c,12), Ui.dp(c,8), Ui.dp(c,12), Ui.dp(c,8));
        setBackground(Ui.surface(c, Ui.PANEL, 26, 0xff364460));
        LinearLayout top = Ui.row(c);
        pet = new PetView(c);
        top.addView(pet, new LayoutParams(Ui.dp(c,50),Ui.dp(c,50)));
        Ui.gap(top, 8);
        LinearLayout info = Ui.column(c);
        title = Ui.text(c,"PawIsland",15,Ui.INK,true); title.setSingleLine(true); title.setEllipsize(TextUtils.TruncateAt.END);
        artist = Ui.text(c,"Chưa có nhạc",12,Ui.MUTED,false); artist.setSingleLine(true); artist.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(title); info.addView(artist); top.addView(info,new LayoutParams(0,-2,1));
        expand = Ui.button(c,"⌄",() -> setExpanded(!expanded)); expand.setContentDescription("Mở rộng hoặc thu gọn đảo");
        top.addView(expand,new LayoutParams(Ui.dp(c,48),Ui.dp(c,48)));
        addView(top,new LayoutParams(-1,-2));

        lyric = Ui.text(c,"",14,Ui.ACCENT,true); lyric.setGravity(Gravity.CENTER); lyric.setMaxLines(2);
        lyric.setEllipsize(TextUtils.TruncateAt.END); lyric.setPadding(0,Ui.dp(c,5),0,Ui.dp(c,5)); addView(lyric);
        detail = Ui.column(c);
        LinearLayout controls = Ui.row(c);
        previous = Ui.button(c,"‹‹",() -> { if (Media.supports(controller,PlaybackState.ACTION_SKIP_TO_PREVIOUS)) controller.getTransportControls().skipToPrevious(); });
        previous.setContentDescription("Bài trước");
        play = Ui.button(c,"Phát",() -> Media.toggle(controller)); play.setContentDescription("Phát hoặc tạm dừng");
        next = Ui.button(c,"››",() -> { if (Media.supports(controller,PlaybackState.ACTION_SKIP_TO_NEXT)) controller.getTransportControls().skipToNext(); });
        next.setContentDescription("Bài tiếp theo");
        Ui.fill(controls,previous); Ui.gap(controls,6); Ui.fill(controls,play); Ui.gap(controls,6); Ui.fill(controls,next);
        detail.addView(controls); Ui.gap(detail,8);
        focusLabel = Ui.text(c,"",13,Ui.MUTED,false); detail.addView(focusLabel);
        LinearLayout actions = Ui.row(c);
        Ui.fill(actions,Ui.button(c,"Tập trung 25′",() -> focus.start(25)));
        Ui.gap(actions,6);
        Ui.fill(actions,Ui.button(c,"Đặt lại",focus::reset));
        detail.addView(actions);
        if (close != null) {
            Ui.gap(detail,6); detail.addView(Ui.button(c,"Tắt đảo nổi",close));
        }
        addView(detail); setExpanded(open); refresh();
    }
    private void setExpanded(boolean value) {
        expanded = value; detail.setVisibility(value ? VISIBLE : GONE); expand.setText(value ? "⌃" : "⌄");
    }
    private void availability(TextView b, boolean available) {
        b.setEnabled(available); b.setAlpha(available ? 1f : .45f);
    }
    void refresh() {
        controller = media.active();
        boolean playing = Media.playing(controller);
        String song = Media.title(controller), person = Media.artist(controller);
        title.setText(song.isEmpty() ? "PawIsland" : song);
        artist.setText(song.isEmpty() ? "Chưa có nhạc" : (person.isEmpty() ? controller.getPackageName() : person));
        pet.setDancing(playing);
        play.setText(playing ? "Dừng" : "Phát");
        availability(play, Media.supports(controller, (playing ? PlaybackState.ACTION_PAUSE : PlaybackState.ACTION_PLAY) | PlaybackState.ACTION_PLAY_PAUSE));
        availability(previous,Media.supports(controller,PlaybackState.ACTION_SKIP_TO_PREVIOUS));
        availability(next,Media.supports(controller,PlaybackState.ACTION_SKIP_TO_NEXT));
        String line = playing ? lyrics.current(Media.key(controller),Media.position(controller)) : "";
        lyric.setVisibility(line.isEmpty() ? GONE : VISIBLE); lyric.setText(line);
        focusLabel.setText("Tập trung · " + focus.label());
    }
}
