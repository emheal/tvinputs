package com.emheal.tvinputs;

import android.app.admin.DeviceAdminReceiver;

/**
 * Minimal device administrator so the picker's power button can call
 * {@link android.app.admin.DevicePolicyManager#lockNow()}, which on a TV
 * (no lock screen) simply puts the device to sleep.
 */
public class AdminReceiver extends DeviceAdminReceiver {
}
