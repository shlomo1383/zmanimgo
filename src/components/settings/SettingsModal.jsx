import React, { useState } from "react";
import { Switch } from "@/components/ui/switch";
import { X, Download, Bell, ChevronRight, ListChecks } from "lucide-react";
import { LocalNotifications } from "@capacitor/local-notifications";
import { registerPlugin } from "@capacitor/core";
import { ALL_ZMANIM_CONFIG } from "@/lib/zmanimConfig";

const ZmanimService = registerPlugin("ZmanimService");

async function requestNotificationPermission() {
  try {
    const current = await LocalNotifications.checkPermissions();
    if (current.display === "granted") return true;
    const result = await LocalNotifications.requestPermissions();
    return result.display === "granted";
  } catch {
    return false;
  }
}

function SettingsRow({ label, sublabel, checked, onToggle }) {
  const handleKey = (e) => {
    if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      onToggle(!checked);
    }
  };
  return (
    <div
      tabIndex={0}
      role="switch"
      aria-checked={checked}
      className={`settings-row flex items-center justify-between px-3 py-2 rounded border cursor-pointer ${checked ? "bg-primary/10 border-primary/30" : "bg-card border-border"}`}
      style={{ minHeight: 48, outline: "none" }}
      onClick={() => onToggle(!checked)}
      onKeyDown={handleKey}
    >
      <div className="min-w-0 pr-2">
        <p className={`font-medium ${checked ? "text-primary" : "text-foreground"}`} style={{ fontSize: 13 }}>{label}</p>
        {sublabel && <p className="text-muted-foreground" style={{ fontSize: 11 }}>{sublabel}</p>}
      </div>
      <Switch checked={checked} tabIndex={-1} className="pointer-events-none" />
    </div>
  );
}

export default function SettingsModal({ open, onClose, settings, onUpdate, onDownloadOffline, downloading, downloadProgress, location }) {
  const [zmanimFolderOpen, setZmanimFolderOpen] = useState(false);

  if (!open) return null;

  const toggleZman = (key) => {
    const current = settings.mainScreenZmanim;
    const updated = current.includes(key)
      ? current.filter((k) => k !== key)
      : [...current, key];
    onUpdate({ mainScreenZmanim: updated });
  };

  const handleNextZmanToggle = async (v) => {
    if (v) {
      const granted = await requestNotificationPermission();
      if (!granted) {
        alert("Please allow notifications for this app when prompted, or enable them in Android Settings > Apps > ZmanimGo > Notifications.");
        return;
      }
    }
    await onUpdate({ nextZmanNotification: v });
    try {
      if (v) {
        await ZmanimService.refreshNow();
      } else {
        await ZmanimService.cancelNow();
      }
    } catch (e) {
      console.error("ZmanimService toggle call failed: " + (e?.message || String(e)));
    }
  };

  const handleShabbosToggle = async (v) => {
    if (v) {
      const granted = await requestNotificationPermission();
      if (!granted) {
        alert("Please allow notifications for this app when prompted, or enable them in Android Settings > Apps > ZmanimGo > Notifications.");
        return;
      }
    }
    onUpdate({ shabbatReminderMinutes: v ? 18 : 0 });
  };

  const handleFolderKey = (e) => {
    if (e.key === "Enter" || e.key === " ") {
      e.preventDefault();
      setZmanimFolderOpen(v => !v);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-background flex flex-col" style={{ overscrollBehavior: "contain" }}>
      <div className="sticky top-0 z-10 text-white flex items-center justify-between px-3 py-1 shrink-0" style={{ background: "linear-gradient(160deg, #1a2e5a 0%, #22386e 100%)" }}>
        <h2 className="font-bold tracking-wide" style={{ fontSize: 15 }}>Settings</h2>
        <button
          tabIndex={0}
          onClick={onClose}
          className="header-btn flex items-center justify-center rounded bg-white/10"
          style={{ minWidth: 40, minHeight: 40 }}
          aria-label="Close settings"
        >
          <X style={{ width: 18, height: 18 }} />
        </button>
      </div>

      <div
        className="flex-1 overflow-y-auto px-3 py-3 space-y-4 pb-8"
        onTouchMove={e => e.stopPropagation()}
        style={{ WebkitOverflowScrolling: "touch", scrollBehavior: "smooth", overscrollBehavior: "contain" }}
      >
        <section>
          <div
            tabIndex={0}
            role="button"
            aria-expanded={zmanimFolderOpen}
            className="settings-row flex items-center justify-between px-3 py-2 rounded border bg-card border-border cursor-pointer"
            style={{ minHeight: 48, outline: "none" }}
            onClick={() => setZmanimFolderOpen(v => !v)}
            onKeyDown={handleFolderKey}
          >
            <div className="flex items-center min-w-0">
              <ListChecks style={{ width: 16, height: 16, marginRight: 8, flexShrink: 0 }} />
              <div className="min-w-0">
                <p className="font-bold text-foreground" style={{ fontSize: 14 }}>Displayed Zmanim</p>
                <p className="text-muted-foreground" style={{ fontSize: 11 }}>{settings.mainScreenZmanim.length} selected</p>
              </div>
            </div>
            <ChevronRight
              style={{
                width: 18,
                height: 18,
                flexShrink: 0,
                transition: "transform 0.15s ease-out",
                transform: zmanimFolderOpen ? "rotate(90deg)" : "rotate(0deg)",
              }}
            />
          </div>

          {zmanimFolderOpen && (
            <div className="space-y-1 mt-2 pl-1">
              {ALL_ZMANIM_CONFIG.map((z) => (
                <SettingsRow
                  key={z.key}
                  label={z.settingsLabel}
                  checked={settings.mainScreenZmanim.includes(z.key)}
                  onToggle={() => toggleZman(z.key)}
                />
              ))}
            </div>
          )}
        </section>

        <section>
          <p className="font-bold text-foreground mb-1 flex items-center" style={{ fontSize: 14 }}>
            <Bell style={{ width: 14, height: 14, marginRight: 6 }} /> Notifications
          </p>
          <p className="text-muted-foreground mb-2" style={{ fontSize: 12 }}>
            Uses your phone's notification system.
          </p>
          <div className="space-y-1">
            <SettingsRow
              label="Next Zman in Status Bar"
              sublabel="Shows upcoming zman countdown"
              checked={settings.nextZmanNotification}
              onToggle={handleNextZmanToggle}
            />
            <SettingsRow
              label="Shabbos Reminder"
              sublabel="18 min before candle lighting"
              checked={settings.shabbatReminderMinutes === 18}
              onToggle={handleShabbosToggle}
            />
          </div>
        </section>

        <section>
          <p className="font-bold text-foreground mb-1 flex items-center" style={{ fontSize: 14 }}>
            <Download style={{ width: 14, height: 14, marginRight: 6 }} /> Offline Use
          </p>
          <p className="text-muted-foreground mb-2" style={{ fontSize: 12 }}>
            Download 7 days of zmanim for offline access.
          </p>
          {downloading ? (
            <div className="space-y-1 px-1">
              <div className="w-full bg-secondary rounded-full overflow-hidden" style={{ height: 8 }}>
                <div className="bg-primary rounded-full h-full transition-all" style={{ width: `${downloadProgress}%` }} />
              </div>
              <p className="text-center text-muted-foreground" style={{ fontSize: 13 }}>{downloadProgress}% downloaded</p>
            </div>
          ) : (
            <button
              tabIndex={0}
              className="download-btn-white w-full flex items-center justify-center rounded font-semibold"
              style={{ minHeight: 44, fontSize: 14 }}
              onClick={() => location && onDownloadOffline(location.lat, location.lng, 7)}
              disabled={!location}
            >
              <Download style={{ width: 16, height: 16, marginRight: 8 }} />
              Download 7 Days
            </button>
          )}
        </section>
      </div>
    </div>
  );
}
