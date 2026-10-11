import { useState, useCallback } from "react";
import { format, addDays, subDays } from "date-fns";
import { fetchZmanim, fetchHebrewDate } from "@/lib/zmanimService";

const CACHE_KEY = "zmanim_offline_cache";

function getCache() {
  try {
    return JSON.parse(localStorage.getItem(CACHE_KEY) || "{}");
  } catch {
    return {};
  }
}

function setCache(data) {
  localStorage.setItem(CACHE_KEY, JSON.stringify(data));
}

export function cacheKey(lat, lng, date) {
  return `${lat.toFixed(4)}_${lng.toFixed(4)}_${format(date, "yyyy-MM-dd")}`;
}

export function getCachedZmanim(lat, lng, date) {
  const cache = getCache();
  return cache[cacheKey(lat, lng, date)] || null;
}

export function setCachedZmanim(lat, lng, date, data) {
  const cache = getCache();
  cache[cacheKey(lat, lng, date)] = data;
  setCache(cache);
}

export function useOfflineCache() {
  const [downloading, setDownloading] = useState(false);
  const [downloadProgress, setDownloadProgress] = useState(0);

  const downloadOfflineDays = useCallback(async (lat, lng, days = 7) => {
    setDownloading(true);
    setDownloadProgress(0);
    const today = new Date();
    const dates = [];
    for (let i = -days; i <= days; i++) {
      dates.push(addDays(today, i));
    }
    for (let i = 0; i < dates.length; i++) {
      const d = dates[i];
      const key = cacheKey(lat, lng, d);
      const cache = getCache();
      if (!cache[key]) {
        try {
          const [zmanimData, hebrewDate] = await Promise.all([
            fetchZmanim(lat, lng, d),
            fetchHebrewDate(d),
          ]);
          // Only cache real, non-empty results - never cache a "no data"
          // response, or offline days silently end up permanently blank.
          if (zmanimData?.times) {
            const updated = getCache();
            updated[key] = { times: zmanimData.times, hebrewDate };
            setCache(updated);
          }
        } catch {}
      }
      setDownloadProgress(Math.round(((i + 1) / dates.length) * 100));
    }
    setDownloading(false);
  }, []);

  return { downloading, downloadProgress, downloadOfflineDays };
}
