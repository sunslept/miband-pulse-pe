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

    @PluginMethod
    public void getSignedInMiAccount(PluginCall call) {
        try {
            AccountManager manager = AccountManager.get(getContext());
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
            // No system Mi account found: resolve with no userId so callers can skip auto-fill.
            call.resolve(new JSObject());
        } catch (Exception ex) {
            call.reject("MiAccount lookup failed: " + ex.getClass().getSimpleName(), ex);
        }
    }
}