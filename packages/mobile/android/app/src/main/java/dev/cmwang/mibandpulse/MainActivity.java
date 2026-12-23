package dev.cmwang.mibandpulse;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(MiHttpPlugin.class);
        registerPlugin(MiSecureStoragePlugin.class);
        registerPlugin(MiDatabaseBackupPlugin.class);
        registerPlugin(MiAccountPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
