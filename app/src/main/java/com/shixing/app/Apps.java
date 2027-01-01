package com.shixing.app;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.provider.Settings;
import android.telecom.TelecomManager;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

final class Apps {
    static Set<String> protectedPackages(Context c) {
        Set<String> safe = new HashSet<>(Arrays.asList(c.getPackageName(),
                "com.shixing.app", "android", "com.android.settings", "com.android.systemui",
                "com.android.phone", "com.android.incallui", "com.android.emergency",
                "com.android.permissioncontroller", "com.google.android.permissioncontroller"));
        PackageManager pm = c.getPackageManager();
        Intent home = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        for (ResolveInfo info : pm.queryIntentActivities(home, 0)) {
            safe.add(info.activityInfo.packageName);
        }
        ResolveInfo settings = pm.resolveActivity(new Intent(Settings.ACTION_SETTINGS),
                PackageManager.MATCH_DEFAULT_ONLY);
        if (settings != null) safe.add(settings.activityInfo.packageName);
        TelecomManager telecom = c.getSystemService(TelecomManager.class);
        if (telecom != null) safe.add(telecom.getDefaultDialerPackage());
        return safe;
    }

    static String label(Context c, String id) {
        PackageManager pm = c.getPackageManager();
        try {
            return pm.getApplicationLabel(pm.getApplicationInfo(id, 0)).toString().trim();
        } catch (PackageManager.NameNotFoundException ignored) {
            return id;
        }
    }

    private Apps() {}
}
