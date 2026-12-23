/** Remove anonymous install/heartbeat identifiers left by pre-Privacy builds. */
const LEGACY_ANALYTICS_STORAGE_KEYS = [
  'miband_pulse_analytics_opt_out_v1',
  'miband_pulse_analytics_last_ping_v1',
  'miband_pulse_install_id_v1',
  'miband_pulse_install_first_seen_v1',
  'miband_pulse_analytics_install_v1',
  'miband_pulse_analytics_daily_v1',
  'miband_pulse_analytics_monthly_v1',
  'miband_pulse_analytics_version_v1',
  'miband_pulse_analytics_instance_v1',
  'miband_pulse_analytics_server_day_v1',
  'miband_pulse_analytics_server_month_v1',
  'miband_pulse_analytics_server_version_v1',
  'miband_pulse_analytics_sync_error_v1',
] as const;

try {
  if (typeof localStorage !== 'undefined') {
    for (const key of LEGACY_ANALYTICS_STORAGE_KEYS) localStorage.removeItem(key);
  }
} catch {
  // Storage may be unavailable in restricted WebView contexts; telemetry remains disabled.
}

/**
 * Android Privacy Edition analytics adapter.
 *
 * All product analytics are intentionally disabled in the Android bundle.
 * This module preserves the shared UI import surface while ensuring no
 * Umami/Cloudflare telemetry transport is included or invoked.
 */

export interface AnalyticsApiSource {
  getMiStatus(): Promise<unknown>;
  getToday(): Promise<unknown>;
  getTrends(days?: number): Promise<unknown>;
  getSettings?(): Promise<{ profile: unknown }>;
}

export interface HeartbeatSnapshot {
  miConnected: boolean;
  miRegion: string | null;
  deviceModel?: string | null;
  workouts7d: number;
  hasHrv: boolean;
  syncing?: boolean;
  readyForDaily?: boolean;
}

export const UMAMI_ENDPOINT = '';
export const UMAMI_HOSTNAME = '';
export const UMAMI_WEBSITE_ID = '';

export async function collectAnalyticsSnapshot(..._args: unknown[]): Promise<HeartbeatSnapshot> {
  return {
    miConnected: false,
    miRegion: null,
    deviceModel: null,
    workouts7d: 0,
    hasHrv: false,
    syncing: false,
    readyForDaily: false,
  };
}

export function isDailySnapshotReady(_snapshot: HeartbeatSnapshot | null | undefined): boolean {
  return false;
}

export function sanitizeAnalyticsDeviceModel(
  _raw: string | null | undefined,
): string | null {
  return null;
}

export function isAnalyticsBuildEnabled(): boolean {
  return false;
}

export function isAnalyticsEnabled(): boolean {
  return false;
}

export function setAnalyticsEnabled(_enabled: boolean): void {
  // Analytics preferences do not apply to this privacy-focused Android build.
}

export function trackHeartbeat(..._args: unknown[]): Promise<unknown[]> {
  return Promise.resolve([]);
}

export function trackSyncFailure(..._args: unknown[]): Promise<boolean> {
  return Promise.resolve(false);
}

export function trackFeatureFlagChanged(..._args: unknown[]): Promise<boolean> {
  return Promise.resolve(false);
}

export function trackMiLoginResult(..._args: unknown[]): Promise<boolean> {
  return Promise.resolve(false);
}

export function trackMiRegionChanged(..._args: unknown[]): Promise<boolean> {
  return Promise.resolve(false);
}
