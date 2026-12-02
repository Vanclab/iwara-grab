package com.eni.iwara;

import android.app.Notification;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

// 下载期间保住进程，切后台/息屏不被系统回收。
public class DlService extends Service {

    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            Notification n = MainActivity.buildDlNotification(this, "准备下载…", 0, true);
            if (n != null) startForeground(3, n);
        } catch (Throwable e) { }
        return START_STICKY;
    }

    public IBinder onBind(Intent intent) {
        return null;
    }
}
