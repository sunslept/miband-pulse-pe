/**
 * Android Privacy Edition replacement for the web analytics module.
 *
 * This module intentionally contains no analytics transport, event queue, install
 * identifier, or third-party endpoint. Vite aliases web/lib/analytics to this file
 * only in the Android build; normal web/server builds keep the upstream implementation.
 */

export type AnalyticsContext = {
  mode: 'mobile';
  platform: 'android';
  url: '';
};

export type InstallAgeBucket = '0d' | '1-7d' | '8-30d' | '31d+';
export type AnalyticsErrorCode = 'network' | 'timeout' | 'rate_limited' | 'auth' | 'other';
export type HeartbeatEvent = never;
export type MiLoginStep = 'password' | 'captcha' | 'otp';
export type TrackedFeatureFlag = 'weather_heat_adjust' | 'stress_source';

export interface HeartbeatSnapshot {
  miConnected: boolean;
  miRegion: string | null;
  deviceModel?: string | null;
  workouts7d: number;
  hasHrv: boolean;
  syncing?: boolean;
  readyForDaily?: boolean;
}

export interface AnalyticsApiSource {
  getMiStatus(): Promise<unknown>;
  getToday(): Promise<unknown>;
  getTrends(days?: number): Promise<unknown>;
}

export interface AdHocTrackOptions {
  force?: boolean;
}

export const UMAMI_ENDPOINT = '';
export const UMAMI_FALLBACK_ENDPOINT = '';
export const UMAMI_HOSTNAME = '';
export const UMAMI_WEBSITE_ID = '';

export function isAnalyticsBuildEnabled(): false {
  return false;
}

export function isAnalyticsEnabled(): false {
  return false;
}

export function setAnalyticsEnabled(_enabled: boolean): void {}

export function getLocalInstallIdentity(_nowMs?: number): { id: ''; firstSeenMs: 0 } {
  return { id: '', firstSeenMs: 0 };
}

export function installAgeBucket(_firstSeenMs: number, _nowMs: number): InstallAgeBucket {
  return '0d';
}

export function isAnalyticsVersionUpgrade(
  _previousVersion: string | null,
  _currentVersion: string,
): false {
  return false;
}

export function localPeriodKeys(_nowMs: number): { day: ''; month: '' } {
  return { day: '', month: '' };
}

export function normalizeAnalyticsVersion(raw: string): string {
  return raw.trim().replace(/^[vV]/, '').split('+')[0] || '0.0.0';
}

export function resolveAnalyticsContext(): AnalyticsContext {
  return { mode: 'mobile', platform: 'android', url: '' };
}

export function classifyErrorMessage(_message: unknown): AnalyticsErrorCode {
  return 'other';
}

export function sanitizeAnalyticsDeviceModel(_model: unknown): null {
  return null;
}

export function resetAnalyticsFallbackCacheForTests(): void {}

export function isDailySnapshotReady(_snapshot: HeartbeatSnapshot | null | undefined): false {
  return false;
}

export async function collectAnalyticsSnapshot(
  _api: AnalyticsApiSource,
  _options?: unknown,
): Promise<HeartbeatSnapshot> {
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

export async function trackHeartbeat(_options?: unknown): Promise<HeartbeatEvent[]> {
  return [];
}

export async function trackMiLoginResult(
  _result?: unknown,
  _options?: AdHocTrackOptions,
): Promise<false> {
  return false;
}

export async function trackFeatureFlagChanged(
  _feature: TrackedFeatureFlag,
  _value: string | boolean,
  _options?: AdHocTrackOptions,
): Promise<false> {
  return false;
}

export async function trackMiRegionChanged(
  _fromRegion: string | null | undefined,
  _toRegion: string,
  _options?: AdHocTrackOptions,
): Promise<false> {
  return false;
}

export async function trackSyncFailure(
  _syncStatus: unknown,
  _region?: string | null,
  _options?: AdHocTrackOptions & { nowMs?: number },
): Promise<false> {
  return false;
}
