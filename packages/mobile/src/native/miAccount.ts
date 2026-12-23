import { registerPlugin } from '@capacitor/core';

interface MiAccountPlugin {
  getSignedInMiAccount(): Promise<{ userId?: string; accountType?: string }>;
}

const MiAccount = registerPlugin<MiAccountPlugin>('MiAccount');

/**
 * Returns the Mi account already signed in on this phone (MIUI / HyperOS system
 * account shared by Mi Fitness and other Xiaomi apps), or null when no account
 * exists or the plugin is unavailable (e.g. web preview, iOS without support).
 */
export async function getSignedInMiAccount(): Promise<string | null> {
  try {
    const res = await MiAccount.getSignedInMiAccount();
    const userId = typeof res?.userId === 'string' ? res.userId.trim() : '';
    return userId.length > 0 ? userId : null;
  } catch {
    return null;
  }
}