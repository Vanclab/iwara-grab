package com.eni.iwara;

import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Map;

/** 无登录版：收藏 / 关注只写本机，不涉及任何账号接口 */
class AccountProviderImpl implements AccountProvider {
    private MainActivity a;

    public void init(MainActivity activity) { a = activity; }

    public boolean logged() { return false; }

    public void authHeaders(Map<String, String> h) { }

    public String refreshAuth() { return null; }

    public void buildAccountPage(LinearLayout box) {
        TextView hint = new TextView(a);
        hint.setText("收藏和关注只保存在这台手机上，换设备或重装 App 后不会保留。\n"
                + "视频浏览、下载和播放不受影响。");
        hint.setTextSize(12);
        hint.setTextColor(a.cMuted());
        hint.setPadding(0, 0, 0, a.dp(12));
        box.addView(hint);

        a.accountBtn("我的收藏（本地 " + a.localFavs().size() + " 个）")
                .setOnClickListener(new View.OnClickListener() {
                    public void onClick(View x) { a.openLocalFavorites(); }
                });
        a.accountBtn("我的关注（本地 " + a.localFollows().size() + " 个）")
                .setOnClickListener(new View.OnClickListener() {
                    public void onClick(View x) { a.openLocalFollowing(); }
                });
        a.accountBtn("清除本地收藏与关注").setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { a.confirmClearLocal(); }
        });
    }

    public void initFav(final Button fav, final MainActivity.VideoItem v) {
        fav.setText(a.localIsFav(v.id) ? "已收藏（点击取消）" : "收藏");
        fav.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                boolean now = a.toggleLocalFav(v);
                fav.setText(now ? "已收藏（点击取消）" : "收藏");
                a.toast(now ? "已收藏（仅本地）" : "已取消收藏");
            }
        });
    }

    public void initFollow(final Button b, final boolean[] state,
                           final String uid, final String name,
                           final String username, final String avatar) {
        state[0] = a.localIsFollow(uid);
        a.updateFollowBtn(b, state[0]);
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                state[0] = a.toggleLocalFollow(uid, name, username, avatar);
                a.updateFollowBtn(b, state[0]);
                a.toast(state[0] ? "已关注（仅本地）" : "已取消关注");
            }
        });
    }

    public void openFavorites() { a.openLocalFavorites(); }

    public void openFollowing() { a.openLocalFollowing(); }
}
