package com.zeustata.cuadernopolicial.data;

import android.content.Context;
import android.content.SharedPreferences;

public class AppPreferences {
    private static final String PREFS_NAME = "cuaderno_policial_prefs";
    private static final String KEY_BIOMETRIC = "biometric_lock_enabled";
    private static final String KEY_FLAG_SECURE = "flag_secure_enabled";
    private static final String KEY_LAST_CHANGELOG = "last_changelog_version";

    private final SharedPreferences prefs;

    public AppPreferences(Context context) {
        this.prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public boolean isBiometricLockEnabled() {
        return prefs.getBoolean(KEY_BIOMETRIC, false);
    }

    public void setBiometricLockEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_BIOMETRIC, enabled).apply();
    }

    public boolean isFlagSecureEnabled() {
        return prefs.getBoolean(KEY_FLAG_SECURE, false);
    }

    public void setFlagSecureEnabled(boolean enabled) {
        prefs.edit().putBoolean(KEY_FLAG_SECURE, enabled).apply();
    }

    public String getLastSeenChangelogVersion() {
        return prefs.getString(KEY_LAST_CHANGELOG, "");
    }

    public void setLastSeenChangelogVersion(String version) {
        prefs.edit().putString(KEY_LAST_CHANGELOG, version).apply();
    }
}
