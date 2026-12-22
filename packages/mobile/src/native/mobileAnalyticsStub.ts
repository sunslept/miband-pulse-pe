/**
 * Android Privacy Edition analytics adapter.
 *
 * All product analytics are intentionally disabled in the Android bundle.
 * This module preserves the import surface used by shared UI components while
 * ensuring no Umami/Cloudflare telemetry transport is included or invoked.
 */

export const UMAMI_ENDPOINT = '';
export const UMAMI_HOSTNAME = '';
export const UMAMI_WEBSITE_ID = '';

export function collectAnalyticsSnapshot(..._args: unknown[]): null {
  return null;
}

export function isDailySnapshotReady(..._args: unknown[]): boolean {
  return false;
}

export function sanitizeAnalyticsDeviceModel(_value: unknown): null {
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
