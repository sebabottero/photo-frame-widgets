package com.botter.frame;

import android.content.Intent;
import android.service.notification.NotificationListenerService;

// The system binds this at boot (no broadcast involved), so it works even when
// BOOT_COMPLETED is dropped with "process is bad". It only starts the clock.
public class KeepAlive extends NotificationListenerService {
    @Override
    public void onListenerConnected() {
        startService(new Intent(this, ClockService.class));
    }
}
