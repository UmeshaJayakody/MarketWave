/** "Chrome on Windows", "Safari on iPhone"... for the active-sessions list. Deliberately small, not a full UA parser. */
export function describeUserAgent(userAgent: string | null | undefined): string {
  if (!userAgent) return "Unknown device";
  const browser =
    /Edg\//.test(userAgent) ? "Edge"
      : /OPR\/|Opera/.test(userAgent) ? "Opera"
        : /Firefox\//.test(userAgent) ? "Firefox"
          : /Chrome\//.test(userAgent) ? "Chrome"
            : /Safari\//.test(userAgent) ? "Safari"
              : null;
  const os =
    /iPhone/.test(userAgent) ? "iPhone"
      : /iPad/.test(userAgent) ? "iPad"
        : /Android/.test(userAgent) ? "Android"
          : /Windows/.test(userAgent) ? "Windows"
            : /Mac OS X/.test(userAgent) ? "macOS"
              : /Linux/.test(userAgent) ? "Linux"
                : null;
  if (browser && os) return `${browser} on ${os}`;
  return browser ?? os ?? "Unknown device";
}
