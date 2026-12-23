package dev.cmwang.mibandpulse;

import android.accounts.Account;
import android.accounts.AccountManager;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * Reads the Mi account already signed in on the device (MIUI / HyperOS system account,
 * shared by Mi Fitness and other Xiaomi apps) so the login screen can auto-fill the
 * account id without retyping it.
 *
 * Only the account id (email / phone) is exposed here; the password stays in the
 * user's hands and is entered once in the app.
 */
@CapacitorPlugin(name = "MiAccount")
public class MiAccountPlugin extends Plugin {

    private static final String[] CANDIDATE_ACCOUNT_TYPES = {
        "com.xiaomi.account",
        "com.miui.account",
        "miaccount",
    };

    /**
     * MIUI / HyperOS versions disagree on the exact AccountManager type string for the
     * system Mi account ("com.xiaomi.account", "miaccount", "com.mi.account", ...), so
     * match loosely instead of relying on one exact name.
     */
    private static boolean looksLikeMiAccountType(String type) {
        if (type == null) {
            return false;
        }
        String t = type.toLowerCase();
        return t.contains("xiaomi") || t.contains("miaccount") || t.contains("mi.account");
    }

    @PluginMethod
    public void getSignedInMiAccount(PluginCall call) {
        try {
            AccountManager manager = AccountManager.get(getContext());

            // 1) Exact known type names first.
            for (String type : CANDIDATE_ACCOUNT_TYPES) {
                Account[] accounts = manager.getAccountsByType(type);
                if (accounts == null) {
                    continue;
                }
                for (Account account : accounts) {
                    if (account == null || account.name == null) {
                        continue;
                    }
                    String name = account.name.trim();
                    if (name.isEmpty()) {
                        continue;
                    }
                    JSObject result = new JSObject();
                    result.put("userId", name);
                    result.put("accountType", type);
                    call.resolve(result);
                    return;
                }
            }

            // 2) Fuzzy scan across every account on the device; prefer an email-shaped
            // name, otherwise use the first Mi-looking account as a fallback.
            Account[] all = manager.getAccounts();
            if (all != null) {
                String fallbackName = null;
                String fallbackType = null;
                for (Account account : all) {
                    if (account == null || account.name == null) {
                        continue;
                    }
                    String name = account.name.trim();
                    if (name.isEmpty() || !looksLikeMiAccountType(account.type)) {
                        continue;
                    }
                    if (name.contains("@")) {
                        JSObject result = new JSObject();
                        result.put("userId", name);
                        result.put("accountType", account.type);
                        call.resolve(result);
                        return;
                    }
                    if (fallbackName == null) {
                        fallbackName = name;
                        fallbackType = account.type;
                    }
                }
                if (fallbackName != null) {
                    JSObject result = new JSObject();
                    result.put("userId", fallbackName);
                    result.put("accountType", fallbackType);
                    call.resolve(result);
                    return;
                }
            }

            // No system Mi account found: resolve with no userId so callers can skip auto-fill.
            call.resolve(new JSObject());
        } catch (Exception ex) {
            call.reject("MiAccount lookup failed: " + ex.getClass().getSimpleName(), ex);
        }
    }
}