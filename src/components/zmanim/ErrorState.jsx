import React from "react";
import { AlertCircle, RefreshCw } from "lucide-react";

export default function ErrorState({ message, onRetry }) {
  return (
    <div className="flex flex-col items-center justify-center py-12 px-4 text-center">
      <div className="rounded-full bg-destructive/10 flex items-center justify-center mb-4" style={{ width: 56, height: 56 }}>
        <AlertCircle style={{ width: 28, height: 28 }} className="text-destructive" />
      </div>
      <p className="font-semibold text-foreground mb-2" style={{ fontSize: 17 }}>
        Unable to load Zmanim
      </p>
      <p className="text-muted-foreground mb-5" style={{ fontSize: 15 }}>
        {message || "Check your connection and try again."}
      </p>
      {onRetry && (
        <button
          tabIndex={0}
          onClick={onRetry}
          className="flex items-center gap-2 bg-primary text-primary-foreground rounded-lg font-semibold px-6"
          style={{ minHeight: 52, fontSize: 16 }}
        >
          <RefreshCw style={{ width: 18, height: 18 }} />
          Try Again
        </button>
      )}
    </div>
  );
}