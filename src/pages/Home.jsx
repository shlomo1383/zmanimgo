import React, { useState, useEffect, useCallback, useRef } from "react";
import { format } from "date-fns";
import { App } from "@capacitor/app";
import { LocalNotifications } from "@capacitor/local-notifications";
import { Preferences } from "@capacitor/preferences";
import ZmanimHeader from "@/components/zmanim/ZmanimHeader";
import ZmanimList, { ALL_ZMANIM_CONFIG } from "@/components/zmanim/ZmanimList";
const DatePickerModal = React.lazy(() => import("@/components/zmanim/DatePickerModal"));
import LocationInputModal from "@/components/zmanim/LocationInputModal";
import LoadingState from "@/components/zmanim/LoadingState";
import ErrorState from "@/components/zmanim/ErrorState";
const SettingsModal = React.lazy(() => import("@/components/settings/SettingsModal"));
import { fetchAllData, fetchZmanim, geocodeCity, reverseGeocode, getCurrentPosition } from "@/lib/zmanimService";
import { getCachedZmanim, setCachedZmanim } from "@/hooks/useOfflineCache";
import { useOfflineCache } from "@/hooks/useOfflineCache";
import { useSettings } from "@/hooks/useSettings";

const NEXT_ZMAN_NOTIF_ID = 9001;
const CHANNEL_RESET_FLAG = "zmanimgo_channel_reset_v1";

function getZmanLabel(key) {
  if (!ALL_ZMANIM_CONFIG) return key;
  const found = ALL_ZMANIM_CONFIG.find((z) => z.key === key);
  return found ? found.label : key;
}

function withTimeout(promise, ms) {
  return Promise.race([
    promise.then((v) => ({ value: v })),
    new Promise((res) => setTimeout(() => res({ timedOut: true }), ms)),
  ]);
}

function findSoonest(times, keys, now) {
  let soonestMs = null;
  let soonestLabel = null;
  for (const key of keys) {
    const val = times?.[key];
    if (!val) continue;
    const ms = new Date(val).getTime() - now.getTime();
    if (ms > 0 && (soonestMs === null || ms < soonestMs)) {
      soonestMs = ms;
      soonestLabel = key;
    }
  }
  return { soonestMs, soonestLabel };
}

export default function Home() {
  const [selectedDate, setSelectedDate] = useState(new Date());
  const [hebrewDate, setHebrewDate] = useState(null);
  const [omerDay, setOmerDay] = useState(null);
  const [location, setLocation] = useState(null);
  const [zmanimData, setZmanimData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [loadingMessage, setLoadingMessage] = useState("Detecting your location...");
  const [error, setError] = useState(null);
  const [isRefreshing, setIsRefreshing] = useState(false);
  const [refreshError, setRefreshError] = useState(null);
  const [showDatePicker, setShowDatePicker] = useState(false);
  const [showLocationInput, setShowLocationInput] = useState(false);
  const [showSettings, setShowSettings] = useState(false);
  useEffect(() => {
    if (showSettings) {
      document.body.style.overflow = "hidden";
      document.body.style.position = "fixed";
      document.body.style.width = "100%";
    } else {
      document.body.style.overflow = "";
      document.body.style.position = "";
      document.body.style.width = "";
    }
  }, [showSettings]);
  const scrollRef = useRef(null);
  const skipNextAutoLoad = useRef(false);

  const { settings, updateSettings } = useSettings();
  const { downloading, downloadProgress, downloadOfflineDays } = useOfflineCache();
  const notifIntervalRef = useRef(null);
  const notifTodayCacheRef = useRef({ dateStr: null, times: null });
  const notifTomorrowCacheRef = useRef({ dateStr: null, times: null });
  const lastScheduledKeyRef = useRef(localStorage.getItem("zgo_last_notif_key"));
  console.log("ZGO_DEBUG_MOUNT: component mounted/rendered, initial lastKey=" + lastScheduledKeyRef.current);

  useEffect(() => {
    (async () => {
      detectLocation();
      LocalNotifications.requestPermissions().catch((e) => {
        console.error("PERMISSION_REQUEST_ERR: " + (e?.message || String(e)));
      });

      LocalNotifications.createChannel({
        id: "zmanim_default",
        name: "Zmanim Updates",
        description: "Next zman countdown notifications",
        importance: 4,
        visibility: 1,
      }).catch((e) => {
        console.error("CHANNEL_ERR: " + (e?.message || String(e)));
      });
    })();
  }, []);

  useEffect(() => {
    if (location) {
      if (skipNextAutoLoad.current) {
        skipNextAutoLoad.current = false;
        return;
      }
      loadData(location.lat, location.lng, selectedDate);
    }
  }, [location, selectedDate]);

  useEffect(() => {
    if (!location) return;
    Preferences.set({ key: "zgo_last_lat", value: String(location.lat) }).catch(() => {});
    Preferences.set({ key: "zgo_last_lng", value: String(location.lng) }).catch(() => {});
  }, [location?.lat, location?.lng]);

  useEffect(() => {
    if (notifIntervalRef.current) clearInterval(notifIntervalRef.current);

    if (!settings.nextZmanNotification || !location) {
      return;
    }

    const keys = settings.mainScreenZmanim || [];

    const writeNotification = async (prefix, soonestLabel, sourceTimes) => {
      return;
      const timeStr = new Date(sourceTimes[soonestLabel]).toLocaleTimeString([], {
        hour: "numeric",
        minute: "2-digit",
      });
      const scheduleKey = `${prefix}${soonestLabel}-${timeStr}`;

      console.log("ZGO_DEBUG: scheduleKey=" + scheduleKey + " lastKey=" + lastScheduledKeyRef.current);
      if (scheduleKey === lastScheduledKeyRef.current) {
        console.log("ZGO_DEBUG: skipped, unchanged");
        return;
      }
      lastScheduledKeyRef.current = scheduleKey;
      localStorage.setItem("zgo_last_notif_key", scheduleKey);

      try {
        await LocalNotifications.schedule({
          notifications: [
            {
              id: NEXT_ZMAN_NOTIF_ID,
              channelId: "zmanim_default",
              title: "Next Zman",
              body: `${prefix}${getZmanLabel(soonestLabel)} - ${timeStr}`,
              schedule: { at: new Date(Date.now() + 200) },
              ongoing: true,
              autoCancel: false,
              smallIcon: "ic_stat_clock",
              iconColor: "#1AABF0",
            },
          ],
        });
        console.log("ZGO_DEBUG: schedule() succeeded for " + scheduleKey);
      } catch (err) {
        console.error("SCHEDULE_ERR_MSG: " + (err?.message || String(err)));
      }
    };

    const tryInstantUpdate = async () => {
      console.log("ZGO_DEBUG: tryInstantUpdate called, keys.length=" + keys.length);
      const now = new Date();
      const todayStr = format(now, "yyyy-MM-dd");

      let todaysTimes = notifTodayCacheRef.current.dateStr === todayStr
        ? notifTodayCacheRef.current.times
        : null;

      if (!todaysTimes) {
        const cached = getCachedZmanim(location.lat, location.lng, now);
        if (cached?.times) {
          todaysTimes = cached.times;
          notifTodayCacheRef.current = { dateStr: todayStr, times: todaysTimes };
        }
      }

      if (!todaysTimes) return false;

      const { soonestMs, soonestLabel } = findSoonest(todaysTimes, keys, now);
      if (soonestMs && soonestLabel) {
        await writeNotification("", soonestLabel, todaysTimes);
        return true;
      }
      return false;
    };

    const updateNotificationFromNetwork = async () => {
      const now = new Date();
      if (!keys.length) return;

      const todayStr = format(now, "yyyy-MM-dd");

      let todaysTimes = null;
      if (notifTodayCacheRef.current.dateStr === todayStr) {
        todaysTimes = notifTodayCacheRef.current.times;
      } else {
        try {
          const data = await fetchZmanim(location.lat, location.lng, now);
          todaysTimes = data?.times || null;
          notifTodayCacheRef.current = { dateStr: todayStr, times: todaysTimes };
        } catch (e) {
          console.error("FETCH_TODAY_ERR: " + (e?.message || String(e)));
          return;
        }
      }

      if (!todaysTimes) return;

      let { soonestMs, soonestLabel } = findSoonest(todaysTimes, keys, now);
      let prefix = "";
      let sourceTimes = todaysTimes;

      if (!soonestLabel) {
        const tomorrow = new Date(now);
        tomorrow.setDate(tomorrow.getDate() + 1);
        const tomorrowStr = format(tomorrow, "yyyy-MM-dd");

        let tomorrowTimes = null;
        if (notifTomorrowCacheRef.current.dateStr === tomorrowStr) {
          tomorrowTimes = notifTomorrowCacheRef.current.times;
        } else {
          try {
            const data = await fetchZmanim(location.lat, location.lng, tomorrow);
            tomorrowTimes = data?.times || null;
            notifTomorrowCacheRef.current = { dateStr: tomorrowStr, times: tomorrowTimes };
          } catch (e) {
            console.error("FETCH_TOMORROW_ERR: " + (e?.message || String(e)));
            return;
          }
        }

        if (tomorrowTimes) {
          const result = findSoonest(tomorrowTimes, keys, now);
          if (result.soonestLabel) {
            soonestMs = result.soonestMs;
            soonestLabel = result.soonestLabel;
            prefix = "Tomorrow: ";
            sourceTimes = tomorrowTimes;
          }
        }
      }

      if (!soonestMs || !soonestLabel) return;
      await writeNotification(prefix, soonestLabel, sourceTimes);
    };

    (async () => {
      lastScheduledKeyRef.current = null;
      await tryInstantUpdate();
      await updateNotificationFromNetwork();
    })();

    notifIntervalRef.current = setInterval(updateNotificationFromNetwork, 30000);
    return () => clearInterval(notifIntervalRef.current);
  }, [settings.nextZmanNotification, settings.mainScreenZmanim, location?.lat, location?.lng, selectedDate]);

  useEffect(() => {
    const onKey = (e) => {
      const key = e.key;
      const isSoftRight =
        key === "ContextMenu" || key === "F2" || key === "SoftRight" ||
        e.keyCode === 165 || e.keyCode === 193;
      if (isSoftRight) {
        e.preventDefault();
        setShowSettings(true);
      }
    };
    window.addEventListener("keydown", onKey, true);
    return () => window.removeEventListener("keydown", onKey, true);
  }, []);

  useEffect(() => {
    const listenerPromise = App.addListener("backButton", () => {
      if (showSettings) { setShowSettings(false); return; }
      if (showDatePicker) { setShowDatePicker(false); return; }
      if (showLocationInput) { setShowLocationInput(false); return; }
      App.minimizeApp();
    });
    return () => { listenerPromise.then((l) => l.remove()); };
  }, [showSettings, showDatePicker, showLocationInput]);

  const detectLocation = useCallback(async () => {
    const minLoadStart = Date.now();
    setLoading(true);
    setError(null);
    setLoadingMessage("Detecting your location...");

    let loc = null;
    try {
      const pos = await Promise.race([
        getCurrentPosition(),
        new Promise((_, reject) => setTimeout(() => reject(new Error("timeout")), 8000))
      ]);
      const name = await reverseGeocode(pos.lat, pos.lng);
      loc = { lat: pos.lat, lng: pos.lng, name };
      localStorage.setItem("zmanimgo_location", JSON.stringify(loc));
    } catch {
      const cached = localStorage.getItem("zmanimgo_location");
      if (cached) {
        try { loc = JSON.parse(cached); } catch {}
      }
      if (!loc) {
        loc = { lat: 40.7128, lng: -74.006, name: "New York, NY (default)" };
      }
    }

    const elapsed = Date.now() - minLoadStart;
    if (elapsed < 600) await new Promise(r => setTimeout(r, 600 - elapsed));

    setLocation(loc);
    setLoading(false);
  }, []);

  const loadData = useCallback(async (lat, lng, date, forceRefresh = false) => {
    setError(null);
    const minLoadStart = Date.now();

    // Cache is only used as an instant placeholder so the screen isn't
    // blank while we load. We ALWAYS still try the network below - the
    // cache is never a substitute for a real check, so stale/empty
    // cache entries can't get the app permanently stuck.
    const cached = !forceRefresh ? getCachedZmanim(lat, lng, date) : null;
    const hasCachedTimes = !!(cached && cached.times);

    if (hasCachedTimes) {
      setZmanimData(cached.times);
      setHebrewDate(cached.hebrewDate?.hebrew || cached.hebrewDate || null);
      setOmerDay(cached.hebrewDate?.omer || null);
      setLoading(false);
    }

    const isBackgroundRefresh = hasCachedTimes || (forceRefresh && zmanimData);
    if (!isBackgroundRefresh) {
      setLoading(true);
      setLoadingMessage("Fetching zmanim...");
    }

    try {
      const data = await fetchAllData(lat, lng, date);
      if (data.times) {
        setZmanimData(data.times);
        setHebrewDate(data.hebrewDateRaw);
        setOmerDay(data.omerDay);
        // Only cache real, non-empty results - never cache a "no data"
        // response, or the app gets stuck showing nothing forever.
        setCachedZmanim(lat, lng, date, {
          times: data.times,
          hebrewDate: { hebrew: data.hebrewDateRaw, omer: data.omerDay },
        });
        setRefreshError(null);
      } else if (!hasCachedTimes) {
        setError("No zmanim data available for this location and date.");
      }
      setLoading(false);
    } catch (err) {
      console.error("LOADDATA_ERR: " + (err?.message || String(err)));
      if (!hasCachedTimes) {
        setError(err.message);
        const elapsed = Date.now() - minLoadStart;
        const remaining = 600 - elapsed;
        if (remaining > 0) await new Promise(r => setTimeout(r, remaining));
      } else {
        setRefreshError(err.message);
      }
      setLoading(false);
    }
  }, [zmanimData]);

  const handleRefreshLocation = useCallback(async () => {
    setIsRefreshing(true);
    setRefreshError(null);
    const today = new Date();
    setSelectedDate(today);

    let cachedLocParsed = null;
    const cachedLocRaw = localStorage.getItem("zmanimgo_location");
    if (cachedLocRaw) {
      try {
        cachedLocParsed = JSON.parse(cachedLocRaw);
      } catch {}
    }

    if (cachedLocParsed) {
      const cachedData = getCachedZmanim(cachedLocParsed.lat, cachedLocParsed.lng, today);
      if (cachedData) {
        setZmanimData(cachedData.times);
        setHebrewDate(cachedData.hebrewDate?.hebrew || cachedData.hebrewDate || null);
        setOmerDay(cachedData.hebrewDate?.omer || null);
        setLoading(false);
      }
    }

    try {
      const result = await withTimeout(getCurrentPosition(false), 5000);

      if (!result.timedOut) {
        const pos = result.value;
        const name = await reverseGeocode(pos.lat, pos.lng);
        const loc = { lat: pos.lat, lng: pos.lng, name };
        localStorage.setItem("zmanimgo_location", JSON.stringify(loc));
        skipNextAutoLoad.current = true;
        setLocation(loc);
        await loadData(loc.lat, loc.lng, today, true);
      } else {
        console.warn("GPS timed out during reload, using cached location");
        const fallbackLoc = cachedLocParsed || location;
        if (fallbackLoc) {
          skipNextAutoLoad.current = true;
          setLocation(fallbackLoc);
          await loadData(fallbackLoc.lat, fallbackLoc.lng, today, true);
        }
      }
    } catch (err) {
      console.error("RELOAD_GPS_ERR: " + (err?.message || String(err)));
      const fallbackLoc = cachedLocParsed || location;
      if (fallbackLoc) {
        skipNextAutoLoad.current = true;
        setLocation(fallbackLoc);
        await loadData(fallbackLoc.lat, fallbackLoc.lng, today, true);
      } else {
        setRefreshError(err.message);
        alert(`Could not get your location: ${err.message}`);
      }
    }

    setIsRefreshing(false);
  }, [location, loadData]);

  const handleCitySearch = useCallback(async (query) => {
    setLoading(true);
    setError(null);
    setLoadingMessage("Searching location...");
    try {
      const result = await geocodeCity(query);
      const loc = { lat: result.lat, lng: result.lng, name: result.name };
      localStorage.setItem("zmanimgo_location", JSON.stringify(loc));
      setLocation(loc);
    } catch (err) {
      setError(err.message);
      setLoading(false);
    }
  }, []);

  const handleDateChange = useCallback((newDate) => {
    setSelectedDate(newDate);
    scrollRef.current?.scrollTo({ top: 0, behavior: "smooth" });
  }, []);

  return (
    <div className="min-h-screen bg-background flex flex-col w-full">
      <ZmanimHeader
        locationName={location?.name}
        selectedDate={selectedDate}
        hebrewDate={hebrewDate}
        onRefreshLocation={handleRefreshLocation}
        onOpenDatePicker={() => setShowDatePicker(true)}
        onOpenLocationInput={() => setShowLocationInput(true)}
        onOpenSettings={() => setShowSettings(true)}
        isRefreshing={isRefreshing}
      />
      <main
        ref={scrollRef}
        className="flex-1 overflow-y-auto zmanim-scroll-container"
        style={{ WebkitOverflowScrolling: "touch", overscrollBehavior: "contain" }}
      >
        {(loading && !zmanimData) ? (
          <LoadingState message={loadingMessage} />
        ) : error ? (
          <ErrorState message={error} onRetry={detectLocation} />
        ) : (
          <ZmanimList
            times={zmanimData}
            selectedDate={selectedDate}
            mainScreenKeys={settings.mainScreenZmanim}
            omerDay={omerDay}
          />
        )}
      </main>
      <React.Suspense fallback={null}>
      <DatePickerModal
        open={showDatePicker}
        onClose={() => setShowDatePicker(false)}
        selectedDate={selectedDate}
        onDateChange={handleDateChange}
      />
      <LocationInputModal
        open={showLocationInput}
        onClose={() => setShowLocationInput(false)}
        onSubmit={handleCitySearch}
        onUseGPS={handleRefreshLocation}
      />
      <SettingsModal
        open={showSettings}
        onClose={() => setShowSettings(false)}
        settings={settings}
        onUpdate={updateSettings}
        onDownloadOffline={downloadOfflineDays}
        downloading={downloading}
        downloadProgress={downloadProgress}
        location={location}
      />
      </React.Suspense>
    </div>
  );
}

