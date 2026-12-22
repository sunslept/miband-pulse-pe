import { useCallback, useEffect, useState } from 'react';
import {
  checkForAppUpdate,
  dismissUpdateVersion,
  isUpdateDismissed,
  type UpdateCheckResult,
} from '../lib/appUpdate';
import { IS_DEMO_MODE } from '../lib/demoMode';
import { IS_MOBILE_BUILD } from '../lib/localAdapter';

export function useAppUpdate() {
  const [updateCheck, setUpdateCheck] = useState<UpdateCheckResult | null>(null);
  const [updateBannerDismissed, setUpdateBannerDismissed] = useState(false);

  // Quietly auto-check GitHub Releases on launch & foreground resume (cached 12h)
  useEffect(() => {
    // Android Privacy Edition never performs automatic GitHub release checks.
    if (IS_DEMO_MODE || IS_MOBILE_BUILD) return;
    let active = true;

    const runCheck = () => {
      void checkForAppUpdate()
        .then((res) => {
          if (!active) return;
          setUpdateCheck(res);
          setUpdateBannerDismissed(isUpdateDismissed(res.latest.version));
        })
        .catch(() => {
          // Offline or rate-limited: fail silently for background auto-checks
        });
    };

    const timer = window.setTimeout(runCheck, 1500);
    const onVisibility = () => {
      if (document.visibilityState === 'visible') {
        runCheck();
      }
    };
    document.addEventListener('visibilitychange', onVisibility);
    return () => {
      active = false;
      window.clearTimeout(timer);
      document.removeEventListener('visibilitychange', onVisibility);
    };
  }, []);

  const handleUpdateChecked = useCallback((next: UpdateCheckResult) => {
    setUpdateCheck(next);
    if (next.hasUpdate) {
      setUpdateBannerDismissed(false);
    }
  }, []);

  const handleDismissUpdateBanner = useCallback(() => {
    if (updateCheck) {
      dismissUpdateVersion(updateCheck.latest.version);
    }
    setUpdateBannerDismissed(true);
  }, [updateCheck]);

  return {
    updateCheck,
    updateBannerDismissed,
    handleUpdateChecked,
    handleDismissUpdateBanner,
  };
}
