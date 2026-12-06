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
            java.util.Map<String, String> h = new java.util.HashMap<String, String>();
            h.put("Authorization", "Bearer " + authRefresh);
            String r = a.apiJsonRaw("POST", "/user/token", h, "{}");
            JSONObject j = new JSONObject(r);
            String acc = j.optString("accessToken", "");
            if (acc.length() == 0) acc = j.optString("token", "");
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
        Button webLogin = new Button(a);
        a.styleFlat(webLogin, "网页登录（可过验证码）", 13);
        webLogin.setTextColor(a.cText());
        android.graphics.drawable.GradientDrawable wbg = new android.graphics.drawable.GradientDrawable();
        wbg.setColor(a.cCard());
        wbg.setCornerRadius(a.dp(10));
        webLogin.setBackground(wbg);
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, a.dp(42));
        wlp.topMargin = a.dp(8);
        box.addView(webLogin, wlp);
        webLogin.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                try {
                    openWebLogin(email.getText().toString().trim(), pw.getText().toString());
                } catch (Throwable e) {
                    a.toast("打不开网页登录：" + String.valueOf(e.getMessage()));
                }
            }
        });

        TextView tip2 = new TextView(a);
        tip2.setText("密码登录被 Iwara 限制时，用「网页登录」：在网页里过 Cloudflare 验证并登录，App 会自动取回登录状态。");
        tip2.setTextSize(11);
        tip2.setTextColor(a.cMuted());
        tip2.setPadding(0, a.dp(8), 0, 0);
        box.addView(tip2);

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

    private LoginProxy webProxy;
    private int webProxyPort;
    private boolean webProxyOn;

    /** 起本地代理并让 WebView 走它，这样 *.iwara.tv 不用系统 DNS 也能打开 */
    private boolean setupWebProxy() {
        try {
            if (!androidx.webkit.WebViewFeature.isFeatureSupported(
                    androidx.webkit.WebViewFeature.PROXY_OVERRIDE)) {
                return false;
            }
            if (webProxy == null) {
                webProxy = new LoginProxy(MainActivity.CF_IPS);
                webProxyPort = webProxy.start();
            }
            androidx.webkit.ProxyConfig cfg = new androidx.webkit.ProxyConfig.Builder()
                    .addProxyRule("127.0.0.1:" + webProxyPort)
                    .build();
            androidx.webkit.ProxyController.getInstance().setProxyOverride(
                    cfg, new java.util.concurrent.Executor() {
                        public void execute(Runnable r) { r.run(); }
                    }, new Runnable() { public void run() { } });
            webProxyOn = true;
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    private void teardownWebProxy() {
        try {
            if (webProxyOn) {
                androidx.webkit.ProxyController.getInstance().clearProxyOverride(
                        new java.util.concurrent.Executor() {
                            public void execute(Runnable r) { r.run(); }
                        }, new Runnable() { public void run() { } });
            }
        } catch (Throwable e) { }
        webProxyOn = false;
        if (webProxy != null) {
            try { webProxy.stop(); } catch (Throwable e) { }
            webProxy = null;
        }
    }

    /** 用 WebView 打开 iwara 登录页：能过 Cloudflare 验证码，登录后从页面里取回 token */
    private void openWebLogin(final String email, final String pw) {
        final android.app.Dialog dlg = new android.app.Dialog(a);
        dlg.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout wrap = new LinearLayout(a);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setBackgroundColor(a.cBg());
        wrap.setPadding(a.dp(8), a.dp(8), a.dp(8), a.dp(8));

        TextView bar = new TextView(a);
        bar.setText("网页登录 · 登录成功后会自动返回");
        bar.setTextSize(13);
        bar.setTextColor(a.cText());
        bar.setPadding(a.dp(6), a.dp(4), a.dp(6), a.dp(8));
        wrap.addView(bar);

        final android.webkit.WebView wv = new android.webkit.WebView(a);
        android.webkit.WebSettings ws = wv.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setUserAgentString("Mozilla/5.0 (Linux; Android 14; SM-S918B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36");
        wrap.addView(wv, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        final TextView netLog = new TextView(a);
        netLog.setTextSize(9);
        netLog.setTextColor(0xFF444444);
        netLog.setBackgroundColor(0xFFFFFFFF);
        netLog.setPadding(a.dp(6), a.dp(4), a.dp(6), a.dp(4));
        netLog.setMaxLines(8);
        netLog.setText("（网络记录会显示在这里）");
        wrap.addView(netLog, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, a.dp(110)));

        final boolean[] done = new boolean[] { false };
        final boolean[] exchanging = new boolean[] { false };
        lastToken = null;
        final boolean[] apiTried = new boolean[] { false };

        class Bridge {
            @android.webkit.JavascriptInterface
            public void onResult(final int status, final String body) {
                a.ui.post(new Runnable() {
                    public void run() {
                        if (done[0]) return;
                        try {
                            JSONObject j = new JSONObject(body);
                            String tok = j.optString("token", "");
                            if (tok.length() == 0) tok = j.optString("accessToken", "");
                            if (tok.length() > 0) {
                                if (!exchanging[0]) {
                                    exchanging[0] = true;
                                    lastToken = tok;
                                    bar.setText("正在换取登录令牌…");
                                    exchangeInWeb(wv, tok);
                                }
                            } else if (status == 429 || status == 403) {
                                bar.setText("接口仍被限制（" + status + "），请直接在这个网页里手动登录");
                            } else {
                                bar.setText("接口返回：" + (status == 0 ? "网络错误" : String.valueOf(status))
                                        + "，可在网页里手动登录");
                            }
                        } catch (Throwable e) {
                            bar.setText("请在网页里手动登录，登录后会自动返回");
                        }
                    }
                });
            }

            private final StringBuilder net = new StringBuilder();

            @android.webkit.JavascriptInterface
            public void onNet(final String line) {
                a.ui.post(new Runnable() {
                    public void run() {
                        try {
                            JSONObject o = new JSONObject(line);
                            String u = o.optString("u", "");
                            int q = u.indexOf("api.iwara.tv");
                            if (q >= 0) u = u.substring(q);
                            net.append(o.optInt("s", 0)).append(' ').append(u).append('\n');
                            if (o.optString("a", "").length() > 0) {
                                net.append("  auth=").append(o.optString("a")).append('\n');
                            }
                            String b = o.optString("b", "");
                            if (b.length() > 0) {
                                net.append("  body=").append(b.replace("\n", " ")).append('\n');
                            }
                            if (net.length() > 3000) net.delete(0, net.length() - 2000);
                            netLog.setText(net.toString());
                        } catch (Throwable e) {
                            net.append(line).append('\n');
                            netLog.setText(net.toString());
                        }
                    }
                });
            }

            @android.webkit.JavascriptInterface
            public void onExchange(final int status, final String access, final String userJson) {
                a.ui.post(new Runnable() {
                    public void run() {
                        if (done[0]) return;
                        if (status == 200 && access != null && access.length() > 0) {
                            done[0] = true;
                            applyWebSession(access, userJson, dlg);
                        } else {
                            // 网页里也换不到，退回原生再试一次
                            exchanging[0] = false;
                            bar.setText("网页内换取失败（" + status + "），改用接口直连重试…");
                            nativeExchange(lastToken, dlg);
                        }
                    }
                });
            }

            @android.webkit.JavascriptInterface
            public void onStore(final String json) {
                a.ui.post(new Runnable() {
                    public void run() {
                        if (done[0]) return;
                        String tok = null;
                        try {
                            JSONObject o = new JSONObject(json);
                            String t = o.optString("token", "");
                            if (t.length() > 8 && !"null".equals(t)) tok = t;
                            if (tok == null) tok = findJwt(json);
                        } catch (Throwable e) {
                            tok = findJwt(json);
                        }
                        if (tok != null) {
                            if (!exchanging[0]) {
                                exchanging[0] = true;
                                lastToken = tok;
                                bar.setText("正在换取登录令牌…");
                                exchangeInWeb(wv, tok);
                            }
                        } else {
                            bar.setText("已登录但还没拿到令牌，请稍等或重新打开此页面");
                        }
                    }
                });
            }
        }

        wv.addJavascriptInterface(new Bridge(), "ENI");

        final String jsHook =
                "(function(){if(window.__eniNet)return;window.__eniNet=1;" +
                "var of=window.fetch;window.fetch=function(input,init){" +
                "var url=(typeof input==='string')?input:((input&&input.url)||'');var auth='';" +
                "try{var h=init&&init.headers;if(h){if(h.get){auth=h.get('Authorization')||'';}else{auth=h.Authorization||h.authorization||'';}}}catch(e){}" +
                "var p=of.apply(this,arguments);" +
                "try{if(url.indexOf('api.iwara.tv')>=0){p.then(function(r){try{var c=r.clone();c.text().then(function(t){ENI.onNet(JSON.stringify({u:url,s:r.status,a:String(auth).slice(0,25),b:String(t).slice(0,240)}));}).catch(function(){});}catch(e){}}).catch(function(){});}}catch(e){}" +
                "return p;};" +
                "var ox=XMLHttpRequest.prototype.open,os=XMLHttpRequest.prototype.send;" +
                "XMLHttpRequest.prototype.open=function(m,u){this.__eniU=u;return ox.apply(this,arguments);};" +
                "XMLHttpRequest.prototype.send=function(){var x=this;try{x.addEventListener('load',function(){" +
                "if(x.__eniU&&String(x.__eniU).indexOf('api.iwara.tv')>=0){" +
                "ENI.onNet(JSON.stringify({u:String(x.__eniU),s:x.status,a:'',b:String(x.responseText||'').slice(0,240)}));}});}catch(e){}return os.apply(this,arguments);};})();";

        final String jsDeep =
                "(function(){var o={token:null,ls:{},ck:document.cookie,idb:{}};" +
                "try{o.token=localStorage.getItem('token');}catch(e){}" +
                "try{for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);o.ls[k]=String(localStorage.getItem(k)).slice(0,300);}}catch(e){}" +
                "try{if(window.indexedDB&&indexedDB.databases){indexedDB.databases().then(function(dbs){" +
                "var ps=dbs.map(function(db){return new Promise(function(res){" +
                "var rq=indexedDB.open(db.name);rq.onsuccess=function(){var db2=rq.result;var names=db2.objectStoreNames;" +
                "var vals={};var left=names.length;if(left===0){db2.close();res(vals);return;}" +
                "for(var j=0;j<names.length;j++){(function(nm){var tx=db2.transaction(nm,'readonly');var st=tx.objectStore(nm);" +
                "var cur=st.openCursor();cur.onsuccess=function(){var c=cur.result;if(c){vals[nm+':'+c.key]=JSON.stringify(c.value).slice(0,300);c.continue();}else{left--;if(left===0){db2.close();res(vals);}}};})(names[j]);}};" +
                "rq.onerror=function(){res({});};});});" +
                "Promise.all(ps).then(function(arr){for(var i=0;i<arr.length;i++){for(var k in arr[i]){o.idb[k]=arr[i][k];}}" +
                "ENI.onStore(JSON.stringify(o));});}else{ENI.onStore(JSON.stringify(o));}}catch(e){ENI.onStore(JSON.stringify(o));}})();";

        final String jsLogin =
                "(function(){if(window.__eniTried)return;window.__eniTried=true;" +
                "fetch('https://api.iwara.tv/user/login',{method:'POST',credentials:'include'," +
                "headers:{'Content-Type':'application/json'}," +
                "body:JSON.stringify({email:" + JSONObject.quote(email) + ",password:" + JSONObject.quote(pw) + "})})" +
                ".then(function(r){return r.text().then(function(t){ENI.onResult(r.status,t);});})" +
                ".catch(function(e){ENI.onResult(0,String(e));});})();";

        final String jsStore =
                "(function(){var o={token:null,ls:{},ck:document.cookie};" +
                "try{o.token=localStorage.getItem('token');" +
                "for(var i=0;i<localStorage.length;i++){var k=localStorage.key(i);" +
                "o.ls[k]=String(localStorage.getItem(k)).slice(0,200);}}catch(e){}" +
                "ENI.onStore(JSON.stringify(o));})();";

        wv.setWebViewClient(new android.webkit.WebViewClient() {
            public void onPageStarted(android.webkit.WebView view, String url, android.graphics.Bitmap fav) {
                super.onPageStarted(view, url, fav);
                try { view.evaluateJavascript(jsHook, null); } catch (Throwable e) { }
            }

            public void onPageFinished(android.webkit.WebView view, String url) {
                super.onPageFinished(view, url);
                if (done[0]) return;
                view.evaluateJavascript(jsStore, null);
                if (!apiTried[0] && url != null && url.contains("iwara.tv")
                        && email.length() > 0 && pw.length() > 0) {
                    apiTried[0] = true;
                    view.evaluateJavascript(jsLogin, null);
                }
            }
        });

        LinearLayout btnRow = new LinearLayout(a);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        Button fetch = new Button(a);
        a.styleFlat(fetch, "取回登录状态", 13);
        fetch.setTextColor(a.cAccent());
        fetch.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                bar.setText("正在读取登录状态…");
                try {
                    wv.evaluateJavascript(jsStore, null);
                    wv.evaluateJavascript(jsDeep, null);
                } catch (Throwable e) {
                    bar.setText("读取失败：" + String.valueOf(e.getMessage()));
                }
            }
        });
        btnRow.addView(fetch, new LinearLayout.LayoutParams(0, a.dp(42), 1f));
        Button relogin = new Button(a);
        a.styleFlat(relogin, "清除并重登", 13);
        relogin.setTextColor(a.cAccent());
        relogin.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) {
                try {
                    android.webkit.CookieManager.getInstance().removeAllCookies(null);
                    android.webkit.CookieManager.getInstance().flush();
                    android.webkit.WebStorage.getInstance().deleteAllData();
                    wv.clearCache(true);
                    wv.clearHistory();
                    wv.loadUrl("https://www.iwara.tv/login");
                    bar.setText("已清除网页登录状态，请重新登录");
                } catch (Throwable e) {
                    bar.setText("清除失败：" + e);
                }
            }
        });
        btnRow.addView(relogin, new LinearLayout.LayoutParams(0, a.dp(42), 1f));
        Button cancel = new Button(a);
        a.styleFlat(cancel, "取消", 13);
        cancel.setOnClickListener(new View.OnClickListener() {
            public void onClick(View x) { dlg.dismiss(); }
        });
        btnRow.addView(cancel, new LinearLayout.LayoutParams(0, a.dp(42), 1f));
        wrap.addView(btnRow);

        // 定时检查 localStorage 里的 token（SPA 登录后不一定跳转页面，靠这个兜底）
        final android.os.Handler poll = new android.os.Handler(android.os.Looper.getMainLooper());
        final Runnable check = new Runnable() {
            public void run() {
                if (done[0]) return;
                try { wv.evaluateJavascript(jsStore, null); } catch (Throwable e) { }
                poll.postDelayed(this, 1500);
            }
        };
        dlg.setContentView(wrap);
        dlg.setOnDismissListener(new DialogInterface.OnDismissListener() {
            public void onDismiss(DialogInterface d) {
                try { poll.removeCallbacksAndMessages(null); } catch (Throwable e) { }
                try { wv.destroy(); } catch (Throwable e) { }
                teardownWebProxy();
            }
        });
        dlg.show();
        android.view.Window win = dlg.getWindow();
        if (win != null) {
            win.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT);
        }
        boolean proxied = setupWebProxy();
        if (!proxied) {
            a.toast("当前 WebView 不支持内置代理，需要开梯子才能打开网页登录");
        }
        wv.loadUrl("https://www.iwara.tv/login");
        poll.postDelayed(check, 2000);
    }

    /** 从 localStorage/cookie 的 JSON 里找出 JWT */
    private String findJwt(String json) {
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                    "eyJ[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}\\.[A-Za-z0-9_-]{10,}")
                    .matcher(json);
            if (m.find()) return m.group();
        } catch (Throwable e) { }
        return null;
    }

    private volatile String lastToken;

    /** 在网页里用 fetch 换 accessToken（带 Cloudflare cookie，成功率高） */
    private void exchangeInWeb(final android.webkit.WebView wv, final String token) {
        String js = "(function(tok){" +
                "fetch('https://api.iwara.tv/user/token',{method:'POST',credentials:'include'," +
                "headers:{'Content-Type':'application/json','Authorization':'Bearer '+tok},body:'{}'})" +
                ".then(function(r){return r.text().then(function(t){return {s:r.status,b:t};});})" +
                ".then(function(x){if(x.s!==200||!x.b){ENI.onExchange(x.s,'','');return;}" +
                "var at='';try{at=JSON.parse(x.b).accessToken||'';}catch(e){}" +
                "if(!at){ENI.onExchange(x.s,'','');return;}" +
                "fetch('https://api.iwara.tv/user',{credentials:'include',headers:{'Authorization':'Bearer '+at}})" +
                ".then(function(r2){return r2.text().then(function(t2){ENI.onExchange(200,at,t2);});})" +
                ".catch(function(e){ENI.onExchange(200,at,'');});})" +
                ".catch(function(e){ENI.onExchange(0,'','');});})(tok);";
        js = js.replace("tok);", JSONObject.quote(token) + ");");
        try { wv.evaluateJavascript(js, null); } catch (Throwable e) { }
    }

    /** 网页里拿到 accessToken 后落库 */
    private void applyWebSession(final String access, final String userJson, final android.app.Dialog dlg) {
        new Thread(new Runnable() {
            public void run() {
                try {
                    JSONObject u = null;
                    if (userJson != null && userJson.length() > 0) {
                        u = new JSONObject(userJson).optJSONObject("user");
                    }
                    if (u == null || u.optString("id", "").length() == 0) {
                        authAccess = access;
                        String me = a.apiJsonRaw("GET", "/user", authHeader(access), null);
                        u = new JSONObject(me).optJSONObject("user");
                    }
                    String id = u == null ? "" : u.optString("id", "");
                    if (id.length() == 0) {
                        fail(dlg, "网页登录换到令牌但取不到账号");
                        return;
                    }
                    meId = id;
                    meName = u.optString("name", "");
                    meRole = u.optString("role", "");
                    authAccess = access;
                    a.prefs.edit()
                            .putString("auth_refresh", lastToken)
                            .putString("auth_access", access)
                            .putString("me_id", meId)
                            .putString("me_name", meName)
                            .putString("me_role", meRole)
                            .apply();
                    a.ui.post(new Runnable() {
                        public void run() {
                            try { dlg.dismiss(); } catch (Throwable e) { }
                            a.refreshAccount();
                            a.toast("登录成功：" + meName);
                        }
                    });
                } catch (Throwable e) {
                    String msg = String.valueOf(e.getMessage());
                    if (msg == null || "null".equals(msg)) msg = e.getClass().getSimpleName();
                    fail(dlg, msg);
                }
            }
        }).start();
    }

    private java.util.Map<String, String> authHeader(String access) {
        java.util.Map<String, String> h = new java.util.HashMap<String, String>();
        h.put("Authorization", "Bearer " + access);
        return h;
    }

    /** 原生直连换 token（网页内换取失败时的兜底） */
    private void nativeExchange(final String token, final android.app.Dialog dlg) {
        finishWebLogin(token, dlg);
    }

    private void finishWebLogin(final String token, final android.app.Dialog dlg) {
        lastToken = token;
        // 网络请求必须在后台线程
        new Thread(new Runnable() {
            public void run() {
                authRefresh = token;
                authAccess = null;
                String acc = refreshAuth();
                if (acc == null) {
                    // 有的 token 本身就是 access token，直接试
                    authAccess = token;
                }
                JSONObject u = null;
                String err = null;
                try {
                    String me = a.apiJson("GET", "/user", null);
                    u = new JSONObject(me).optJSONObject("user");
                } catch (Throwable e) {
                    String msg = String.valueOf(e.getMessage());
                    err = (msg == null || "null".equals(msg)) ? e.getClass().getSimpleName() : msg;
                }
                String id = u == null ? "" : u.optString("id", "");
                if (id.length() == 0) {
                    authRefresh = null;
                    authAccess = null;
                    String info = "token " + token.length() + " 位，前缀 "
                            + token.substring(0, Math.min(10, token.length()))
                            + "\n" + jwtInfo(token);
                    fail(dlg, (err == null ? "没取到账号信息" : err) + "\n" + info);
                    return;
                }
                meId = id;
                meName = u.optString("name", "");
                meRole = u.optString("role", "");
                final String access = authAccess;
                a.prefs.edit()
                        .putString("auth_refresh", token)
                        .putString("auth_access", access)
                        .putString("me_id", meId)
                        .putString("me_name", meName)
                        .putString("me_role", meRole)
                        .apply();
                a.ui.post(new Runnable() {
                    public void run() {
                        try { dlg.dismiss(); } catch (Throwable e) { }
                        a.refreshAccount();
                        a.toast("登录成功：" + meName);
                    }
                });
            }
        }).start();
    }

    /** 解析 JWT 的 exp/iat，用来判断令牌是不是过期了 */
    private String jwtInfo(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return "不是 JWT 格式";
            String payload = parts[1];
            int pad = (4 - payload.length() % 4) % 4;
            for (int i = 0; i < pad; i++) payload += "=";
            byte[] raw = android.util.Base64.decode(payload, android.util.Base64.URL_SAFE);
            JSONObject j = new JSONObject(new String(raw, "UTF-8"));
            StringBuilder sb = new StringBuilder("JWT：");
            if (j.has("exp")) {
                long exp = j.optLong("exp", 0) * 1000L;
                long now = System.currentTimeMillis();
                sb.append("过期时间 ").append(new java.text.SimpleDateFormat("MM-dd HH:mm")
                        .format(new java.util.Date(exp)));
                sb.append(exp < now ? "（已过期）" : "（未过期）");
            } else {
                sb.append("无 exp 字段");
            }
            if (j.has("typ")) sb.append("，typ=").append(j.optString("typ"));
            return sb.toString();
        } catch (Throwable e) {
            return "JWT 解析失败";
        }
    }

    private void fail(final android.app.Dialog dlg, final String msg) {
        a.ui.post(new Runnable() {
            public void run() {
                try { dlg.dismiss(); } catch (Throwable e) { }
                new android.app.AlertDialog.Builder(a)
                        .setTitle("网页登录失败")
                        .setMessage(msg)
                        .setPositiveButton("知道了", null)
                        .show();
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
                                s2 = "被 Iwara 限制，改用下面的「网页登录」";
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
