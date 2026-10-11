import { useState, useEffect } from "react";
import { Preferences } from "@capacitor/preferences";

const DEFAULT_SETTINGS = {
  mainScreenZmanim: [
    "alosBaalHatanya",
    "sunrise",
    "sofZmanShmaBaalHatanya",
    "sofZmanTfilaBaalHatanya",
    "chatzot",
    "minchaGedolaBaalHatanya",
    "minchaKetanaBaalHatanya",
    "plagHaminchaBaalHatanya",
    "sunset",
    "tzeit85deg",
  ],
  nextZmanNotification: false,
  shabbatReminderMinutes: 0,
  offlineDays: 0,
};

const STORAGE_KEY = "zmanim_settings";
const DEFAULTS_VERSION_KEY = "zmanim_defaults_version";
const CURRENT_DEFAULTS_VERSION = "4";

export function useSettings() {
  const [settings, setSettings] = useState(() => {
    try {
      // If we've shipped a new default zmanim list since the user last
      // opened the app, apply it once even if they have older saved
      // settings, so the main screen actually matches the new Chabad-style
      // defaults instead of being stuck on whatever shipped previously.
      const seenVersion = localStorage.getItem(DEFAULTS_VERSION_KEY);
      const stored = localStorage.getItem(STORAGE_KEY);

      if (seenVersion !== CURRENT_DEFAULTS_VERSION) {
        localStorage.setItem(DEFAULTS_VERSION_KEY, CURRENT_DEFAULTS_VERSION);
        if (stored) {
          const parsed = JSON.parse(stored);
          return { ...DEFAULT_SETTINGS, ...parsed, mainScreenZmanim: DEFAULT_SETTINGS.mainScreenZmanim };
        }
        return DEFAULT_SETTINGS;
      }

      if (stored) return { ...DEFAULT_SETTINGS, ...JSON.parse(stored) };
    } catch {}
    return DEFAULT_SETTINGS;
  });

  useEffect(() => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(settings));
    // Mirror into native storage so the background notification service
    // (pure Java, runs without the WebView) can read the current
    // nextZmanNotification flag and other settings on its own.
    Preferences.set({ key: STORAGE_KEY, value: JSON.stringify(settings) }).catch(() => {});
  }, [settings]);

  const updateSettings = (updates) => {
    setSettings((prev) => ({ ...prev, ...updates }));
  };

  return { settings, updateSettings, DEFAULT_SETTINGS };
}




