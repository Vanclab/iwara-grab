package com.eni.iwara;

import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 登录版实现。整份文件只在登录构建里使用：
 * 把本文件复制成 src/com/eni/iwara/AccountProviderImpl.java 再编译即可。
 */
class AccountProviderImpl implements AccountProvider {
    private MainActivity a;
    private String authRefresh, authAccess, meId, meName, meRole;

    public void init(MainActivity activity) {
        a = activity;
        authRefresh = a.prefs.getString("auth_refresh", null);
        authAccess = a.prefs.getString("auth_access", null);
        meId = a.prefs.getString("me_id", null);
        meName = a.prefs.getString("me_name", null);
        meRole = a.prefs.getString("me_role", null);
    }

    public boolean logged() {
        return authAccess != null && authAccess.length() > 0 && meId != null;
    }

    public void authHeaders(Map<String, String> h) {
        if (logged()) h.put("Authorization", "Bearer " + authAccess);
    }

    /** access token 会过期（私人视频就是靠它拿 fileUrl），过期后用 refresh token 换新的 */
    public String refreshAuth() {
        if (authRefresh == null || authRefresh.length() == 0) return null;
        String old = authAccess;
        try {
            authAccess = authRefresh;
            String r = a.apiJson("POST", "/user/token", "{}");
            String acc = new JSONObject(r).optString("accessToken", "");
            if (acc.length() == 0) {
                authAccess = old;
                return null;
            }
            authAccess = acc;
            a.prefs.edit().putString("auth_access", acc).apply();
            return acc;
        } catch (Throwable e) {
            authAccess = old;
            return null;
        }
    }

    private void needLogin() {
        new android.app.AlertDialog.Builder(a)
                .setTitle("请先登录")
                .setMessage("登录后才能收藏、关注和点赞。账号密码只用于换取 token，不会存在本地。")
                .setNegativeButton("取消", null)
                .setPositiveButton("去登录", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { a.showTab(3); }
                })
                .show();
    }

    public void buildAccountPage(LinearLayout box) {
        if (logged()) {
            TextView who = new TextView(a);
            who.setText("已登录：" + (meName == null ? "" : meName)
                    + (meRole != null && meRole.length() > 0 ? "  ·  " + meRole : ""));
            who.setTextSize(13);
            who.setTextColor(a.cText2());
            who.setPadding(0, 0, 0, a.dp(12));
            box.addView(who);

            a.accountBtn("我的收藏").setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) { openFavorites(); }
            });
            a.accountBtn("我的关注").setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) { openFollowing(); }
            });
            a.accountBtn("刷新账号信息").setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) { fetchMe(); }
            });
            a.accountBtn("退出登录").setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) { logout(); }
            });
            return;
        }

        TextView hint = new TextView(a);
        hint.setText("登录后可查看收藏、关注作者与点赞，私有视频也能直接看。\n"
                + "账号密码只用来换 token，不会存在本地。");
        hint.setTextSize(12);
        hint.setTextColor(a.cMuted());
        hint.setPadding(0, 0, 0, a.dp(10));
        box.addView(hint);

        final EditText email = new EditText(a);
        email.setHint("邮箱");
        email.setTextSize(14);
        email.setSingleLine(true);
        email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        email.setBackgroundColor(a.cCard());
        email.setTextColor(a.cText());
        email.setPadding(a.dp(12), a.dp(8), a.dp(12), a.dp(8));
        LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, a.dp(44));
        elp.bottomMargin = a.dp(8);
        box.addView(email, elp);

        final EditText pw = new EditText(a);
        pw.setHint("密码");
        pw.setTextSize(14);
        pw.setSingleLine(true);
        pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pw.setBackgroundColor(a.cCard());
        pw.setTextColor(a.cText());
        pw.setPadding(a.dp(12), a.dp(8), a.dp(12), a.dp(8));
        box.addView(pw, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, a.dp(44)));

        Button login = new Button(a);
        a.styleFlat(login, "登录", 14);
        login.setTextColor(0xFFFFFFFF);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(a.cAccent());
        bg.setCornerRadius(a.dp(10));
        login.setBackground(bg);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, a.dp(44));
        llp.topMargin = a.dp(10);
        box.addView(login, llp);
        login.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                if (login.getTag() != null) return;
                login.setTag("busy");
                login.setEnabled(false);
                login.setText("登录中…");
                final Button lb = login;
                doLogin(email.getText().toString().trim(), pw.getText().toString(),
                        new Runnable() {
                            public void run() {
                                lb.setTag(null);
                                lb.setEnabled(true);
                                lb.setText("登录");
                            }
                        });
            }
        });
    }

    private void doLogin(final String email, final String pw, final Runnable onFail) {
        if (email.length() == 0 || pw.length() == 0) {
            a.toast("邮箱和密码都要填");
            if (onFail != null) onFail.run();
            return;
        }
        new Thread(new Runnable() {
            public void run() {
                long t0 = System.currentTimeMillis();
                try {
                    String r = a.apiJson("POST", "/user/login",
                            "{\"email\":" + JSONObject.quote(email) + ",\"password\":" + JSONObject.quote(pw) + "}");
                    JSONObject j = new JSONObject(r);
                    String tok = j.optString("token", "");
                    if (tok.length() == 0) tok = j.optString("accessToken", "");
                    if (tok.length() == 0) throw new Exception("没有拿到 token");
                    String ar = a.apiJson("POST", "/user/token", "{}");
                    String access = new JSONObject(ar).optString("accessToken", "");
                    if (access.length() == 0) access = tok;
                    String me = a.apiJson("GET", "/user", null);
                    JSONObject u = new JSONObject(me).optJSONObject("user");
                    String id = u == null ? null : u.optString("id", null);
                    String nm = u == null ? "" : u.optString("name", "");
                    String role = u == null ? "" : u.optString("role", "");
                    if (id == null) throw new Exception("没有取到账号信息");
                    authRefresh = tok;
                    authAccess = access;
                    meId = id;
                    meName = nm;
                    meRole = role;
                    a.prefs.edit().putString("auth_refresh", tok).putString("auth_access", access)
                            .putString("me_id", id).putString("me_name", nm).putString("me_role", role).apply();
                    a.ui.post(new Runnable() {
                        public void run() {
                            a.refreshAccount();
                            a.toast("登录成功：" + meName);
                            if (onFail != null) onFail.run();
                        }
                    });
                } catch (final Throwable e) {
                    final String m = String.valueOf(e.getMessage());
                    final long sec = (System.currentTimeMillis() - t0) / 1000;
                    a.ui.post(new Runnable() {
                        public void run() {
                            String s2 = m.length() > 40 ? m.substring(0, 40) : m;
                            if (s2.contains("连不上") || s2.contains("重置") || s2.contains("Socket")
                                    || s2.contains("timeout") || s2.contains("超时")) {
                                s2 = "网络连不上 Iwara（" + sec + "s），换个网络或开代理再试";
                            } else if (s2.toLowerCase().contains("forbidden")
                                    || s2.toLowerCase().contains("toomany")
                                    || s2.contains("频繁")) {
                                s2 = "试太多次被 Iwara 临时限制，等 10 分钟或换 4G 再登";
                            } else {
                                s2 = s2 + "（" + sec + "s）";
                            }
                            a.toast("登录失败：" + s2);
                            if (onFail != null) onFail.run();
                        }
                    });
                }
            }
        }).start();
    }

    private void logout() {
        authRefresh = null;
        authAccess = null;
        meId = null;
        meName = null;
        meRole = null;
        a.prefs.edit().remove("auth_refresh").remove("auth_access")
                .remove("me_id").remove("me_name").remove("me_role").apply();
        a.refreshAccount();
        a.toast("已退出登录");
    }

    private void fetchMe() {
        new Thread(new Runnable() {
            public void run() {
                try {
                    String me = a.apiJson("GET", "/user", null);
                    JSONObject u = new JSONObject(me).optJSONObject("user");
                    if (u != null) {
                        meName = u.optString("name", meName);
                        meRole = u.optString("role", meRole);
                        a.prefs.edit().putString("me_name", meName).putString("me_role", meRole).apply();
                    }
                    a.ui.post(new Runnable() {
                        public void run() { a.refreshAccount(); a.toast("账号信息已更新"); }
                    });
                } catch (final Throwable e) {
                    a.ui.post(new Runnable() {
                        public void run() { a.toast("刷新失败：" + String.valueOf(e.getMessage())); }
                    });
                }
            }
        }).start();
    }

    public void initFav(final Button fav, final MainActivity.VideoItem v) {
        if (!logged()) {
            fav.setText("收藏");
            fav.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) { needLogin(); }
            });
            return;
        }
        new Thread(new Runnable() {
            public void run() {
                try {
                    String r = a.apiJson("GET", "/video/" + v.id, null);
                    final boolean liked = new JSONObject(r).optBoolean("liked", false);
                    a.ui.post(new Runnable() {
                        public void run() {
                            fav.setText(liked ? "已收藏（点击取消）" : "收藏");
                            bindFav(fav, v.id, liked);
                        }
                    });
                } catch (Throwable e) {
                    a.ui.post(new Runnable() {
                        public void run() { bindFav(fav, v.id, false); }
                    });
                }
            }
        }).start();
    }

    private void bindFav(final Button fav, final String id, final boolean knownLiked) {
        fav.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                if (!logged()) { needLogin(); return; }
                new Thread(new Runnable() {
                    public void run() {
                        try {
                            a.apiJson(knownLiked ? "DELETE" : "POST", "/video/" + id + "/like",
                                    knownLiked ? null : "{}");
                            a.ui.post(new Runnable() {
                                public void run() {
                                    fav.setText(knownLiked ? "收藏" : "已收藏（点击取消）");
                                    a.toast(knownLiked ? "已取消收藏" : "已收藏");
                                    bindFav(fav, id, !knownLiked);
                                }
                            });
                        } catch (final Throwable e) {
                            a.ui.post(new Runnable() {
                                public void run() { a.toast("操作失败：" + String.valueOf(e.getMessage())); }
                            });
                        }
                    }
                }).start();
            }
        });
    }

    public void initFollow(final Button b, final boolean[] state,
                           final String uid, final String name,
                           final String username, final String avatar) {
        if (!logged()) {
            b.setText("关注");
            a.updateFollowBtn(b, false);
            b.setOnClickListener(new View.OnClickListener() {
                public void onClick(View x) { needLogin(); }
            });
            return;
        }
        b.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                final boolean now = state[0];
                new Thread(new Runnable() {
                    public void run() {
                        try {
                            a.apiJson(now ? "DELETE" : "POST", "/user/" + uid + "/followers",
                                    now ? null : "{}");
                            state[0] = !now;
                            a.ui.post(new Runnable() {
                                public void run() {
                                    a.updateFollowBtn(b, state[0]);
                                    a.toast(state[0] ? "已关注" : "已取关");
                                }
                            });
                        } catch (final Throwable e) {
                            a.ui.post(new Runnable() {
                                public void run() { a.toast("操作失败：" + String.valueOf(e.getMessage())); }
                            });
                        }
                    }
                }).start();
            }
        });
        new Thread(new Runnable() {
            public void run() {
                try {
                    final boolean fol = a.apiJson("GET", "/profile/" + username, null)
                            .contains("\"following\":true");
                    state[0] = fol;
                    a.ui.post(new Runnable() { public void run() { a.updateFollowBtn(b, fol); } });
                } catch (Throwable e) { }
            }
        }).start();
    }

    public void openFavorites() {
        if (!logged()) { needLogin(); return; }
        a.subKind = "fav";
        final List<MainActivity.VideoItem> items = new ArrayList<MainActivity.VideoItem>();
        final int[] page = { 0 };
        final boolean[] busy = { false };
        final boolean[] done = { false };

        final MainActivity.SubPage sp = a.newSubPage("我的收藏");
        final MainActivity.SearchAdapter ad = a.new SearchAdapter(items);
        sp.list.setAdapter(ad);
        a.showSubPage(sp.root, new String[] { "fav" });

        final Runnable loadMore = new Runnable() {
            public void run() {
                if (busy[0] || done[0]) return;
                busy[0] = true;
                new Thread(new Runnable() {
                    public void run() {
                        try {
                            String r = a.apiJson("GET", "/favorites/videos?page=" + page[0] + "&limit=36", null);
                            JSONArray arr = new JSONObject(r).optJSONArray("results");
                            final List<MainActivity.VideoItem> got = a.parseItems(arr == null ? new JSONArray() : arr);
                            if (got.isEmpty()) done[0] = true;
                            page[0]++;
                            a.ui.post(new Runnable() {
                                public void run() {
                                    for (int i = 0; i < got.size(); i++) {
                                        MainActivity.VideoItem v = got.get(i);
                                        items.add(v);
                                        final MainActivity.VideoItem fv = v;
                                        new Thread(new Runnable() {
                                            public void run() {
                                                if (fv.thumb == null) return;
                                                try {
                                                    Bitmap bm = a.fetchBitmap(fv.thumb);
                                                    if (bm != null) {
                                                        synchronized (a.searchThumbs) { a.searchThumbs.put(fv.id, bm); }
                                                        a.ui.post(new Runnable() {
                                                            public void run() { ad.notifyDataSetChanged(); }
                                                        });
                                                    }
                                                } catch (Throwable e) { }
                                            }
                                        }).start();
                                    }
                                    ad.notifyDataSetChanged();
                                    sp.tip.setText(done[0] ? "没有更多了，共 " + items.size() + " 条"
                                            : "共 " + items.size() + " 条，滚到底继续加载");
                                }
                            });
                        } catch (final Throwable e) {
                            a.ui.post(new Runnable() {
                                public void run() { sp.tip.setText("加载失败：" + String.valueOf(e.getMessage())); }
                            });
                        } finally {
                            busy[0] = false;
                        }
                    }
                }).start();
            }
        };
        loadMore.run();

        sp.list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            public void onScrollStateChanged(android.widget.AbsListView v, int st) { }
            public void onScroll(android.widget.AbsListView v, int first, int visible, int total) {
                if (first + visible >= total - 3) loadMore.run();
            }
        });
        sp.list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                if (pos < 0 || pos >= items.size()) return;
                a.showVideoDetail(items.get(pos));
            }
        });
    }

    public void openFollowing() {
        if (!logged()) { needLogin(); return; }
        a.subKind = "follow";
        final List<String[]> users = new ArrayList<String[]>();
        final int[] page = { 0 };
        final boolean[] done = { false };
        final boolean[] busy = { false };

        final MainActivity.SubPage sp = a.newSubPage("我的关注");
        final MainActivity.FollowAdapter uad = a.new FollowAdapter(users);
        sp.list.setAdapter(uad);
        a.showSubPage(sp.root, new String[] { "follow" });

        final Runnable loadMore = new Runnable() {
            public void run() {
                if (busy[0] || done[0]) return;
                busy[0] = true;
                new Thread(new Runnable() {
                    public void run() {
                        try {
                            String r = a.apiJson("GET", "/user/" + meId + "/following?page=" + page[0] + "&limit=36", null);
                            JSONArray arr = new JSONObject(r).optJSONArray("results");
                            final int n = arr == null ? 0 : arr.length();
                            final List<String[]> fresh = new ArrayList<String[]>();
                            for (int i = 0; i < n; i++) {
                                JSONObject o = arr.getJSONObject(i);
                                JSONObject u = o.optJSONObject("user");
                                if (u == null) u = o;
                                String uid = u.optString("id", "");
                                if (uid.length() == 0) continue;
                                String avu = null;
                                JSONObject avo = u.optJSONObject("avatar");
                                if (avo != null) {
                                    String avid = avo.optString("id", "");
                                    if (avid.length() > 0) {
                                        avu = "https://files.iwara.tv/image/thumbnail/" + avid + "/thumbnail-00.jpg";
                                    }
                                }
                                fresh.add(new String[] { uid, u.optString("name", ""),
                                        u.optString("username", ""), avu });
                            }
                            if (n == 0) done[0] = true;
                            page[0]++;
                            a.ui.post(new Runnable() {
                                public void run() {
                                    users.addAll(fresh);
                                    uad.notifyDataSetChanged();
                                    sp.tip.setText("共 " + users.size() + " 个，点一下可查看作品或取关");
                                }
                            });
                        } catch (final Throwable e) {
                            a.ui.post(new Runnable() {
                                public void run() { sp.tip.setText("加载失败：" + String.valueOf(e.getMessage())); }
                            });
                        } finally {
                            busy[0] = false;
                        }
                    }
                }).start();
            }
        };
        loadMore.run();

        sp.list.setOnScrollListener(new android.widget.AbsListView.OnScrollListener() {
            public void onScrollStateChanged(android.widget.AbsListView v, int st) { }
            public void onScroll(android.widget.AbsListView v, int first, int visible, int total) {
                if (first + visible >= total - 3) loadMore.run();
            }
        });
        sp.list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            public void onItemClick(AdapterView<?> p, View v, int pos, long id) {
                if (pos < 0 || pos >= users.size()) return;
                final String[] u = users.get(pos);
                new android.app.AlertDialog.Builder(a)
                        .setTitle(u[1] + " (@" + u[2] + ")")
                        .setItems(new String[] { "查看作品", "取关" },
                                new DialogInterface.OnClickListener() {
                                    public void onClick(DialogInterface d, int w) {
                                        if (w == 0) {
                                            a.openAuthor(u[0], u[1], u.length > 3 ? u[3] : null, u[2]);
                                        } else {
                                            unfollow(u[0]);
                                        }
                                    }
                                })
                        .show();
            }
        });
    }

    private void unfollow(final String uid) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    a.apiJson("DELETE", "/user/" + uid + "/followers", null);
                    a.toast("已取关");
                } catch (final Throwable e) {
                    a.ui.post(new Runnable() {
                        public void run() { a.toast("取关失败：" + String.valueOf(e.getMessage())); }
                    });
                }
            }
        }).start();
    }
}
