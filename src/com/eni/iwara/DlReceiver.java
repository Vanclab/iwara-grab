package com.eni.iwara;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

// 通知栏按钮的接收方。
public class DlReceiver extends BroadcastReceiver {

    public void onReceive(Context ctx, Intent intent) {
        MainActivity m = MainActivity.INSTANCE;
        if (m == null) return;
        String a = intent.getAction();
        if ("com.eni.iwara.PAUSE_ALL".equals(a)) m.pauseAll();
        else if ("com.eni.iwara.RESUME_ALL".equals(a)) m.resumeAll();
        else if ("com.eni.iwara.CANCEL_ALL".equals(a)) m.cancelAll();
    }
}
