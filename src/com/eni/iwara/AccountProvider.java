package com.eni.iwara;

import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;

import java.util.Map;

/**
 * 账号能力接口：无登录版与登录版各提供一份实现。
 * MainActivity 只通过这个接口调用账号相关功能，通用功能更新不会碰到具体实现。
 */
interface AccountProvider {
    /** 挂载到 MainActivity 时调用一次 */
    void init(MainActivity a);

    /** 是否处于已登录状态（无登录版恒为 false） */
    boolean logged();

    /** 给 api 请求补鉴权头（无登录版什么都不加） */
    void authHeaders(Map<String, String> h);

    /** 用 refresh token 换新的 access token；失败返回 null（无登录版恒为 null） */
    String refreshAuth();

    /** 构建“我的”页内容 */
    void buildAccountPage(LinearLayout box);

    /** 收藏按钮：初始化文案与点击行为 */
    void initFav(Button fav, MainActivity.VideoItem v);

    /** 关注按钮：初始化文案与点击行为 */
    void initFollow(Button b, boolean[] state, String uid, String name, String username, String avatar);

    /** 打开“我的收藏”列表 */
    void openFavorites();

    /** 打开“我的关注”列表 */
    void openFollowing();
}
